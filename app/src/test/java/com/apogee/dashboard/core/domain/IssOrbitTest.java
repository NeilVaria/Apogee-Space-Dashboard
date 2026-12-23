package com.apogee.dashboard.core.domain;

import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.*;
import com.apogee.dashboard.data.OrbitWorker;
import sgp4.TLE;
import org.junit.Test;

public class IssOrbitTest {
    @Test public void concurrentPropagationAndCancellation() throws Exception {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Double>> values = new ArrayList<>();
            for (int i=0;i<256;i++) {
                long time = NOW+i*60000L;
                values.add(pool.submit(() -> orbit.position(time).longitude));
            }
            IssOrbit reference = new IssOrbit(A,B,NOW);
            for (int i=0;i<values.size();i++)
                assertEquals(reference.position(NOW+i*60000L).longitude,values.get(i).get(),1e-10);
        } finally {
            pool.shutdownNow();
        }
        Thread.currentThread().interrupt();
        try {
            assertThrows(CancellationException.class, () -> orbit.geometric(IssOrbit.Observer.WICKFORD,NOW));
        } finally {
            Thread.interrupted();
        }
        assertThrows(IllegalStateException.class, () -> orbit.bearing(IssOrbit.Observer.WICKFORD,Long.MAX_VALUE));
        assertFalse(IssOrbit.clockSafe(Long.MIN_VALUE,0));
        assertThrows(IllegalArgumentException.class, () -> new IssOrbit(A.replace("24001","24368")
                .substring(0,68)+"6",B,NOW));
    }

    @Test public void sessionDiscardsOldCallbacksAndReusesBoundedPredictions() throws Exception {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        BlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();
        List<OrbitWorker.Frame> frames = new ArrayList<>();
        OrbitWorker.Listener listener = new OrbitWorker.Listener() {
            public void ready(OrbitWorker.Frame frame) { frames.add(frame); }
            public void unavailable() { frames.add(null); }
        };
        IssOrbit.Observer site = IssOrbit.Observer.WICKFORD;
        try (OrbitWorker worker = new OrbitWorker(queue::add)) {
            worker.submit(orbit,site,NOW,NOW,listener);
            Runnable old = queue.poll(5,TimeUnit.SECONDS);
            for (int i=0;i<2;i++) {
                worker.submit(orbit,site,NOW+i*5000,NOW,listener);
                queue.poll(5,TimeUnit.SECONDS).run();
            }
            old.run();
            assertEquals(2,frames.size());
            OrbitWorker.Frame frame = frames.get(0);
            assertEquals(96,frame.track.size());
            assertEquals(4,frame.predictions.size());
            assertSame(frame.predictions,frames.get(1).predictions);
            assertEquals(NOW+5000,frames.get(1).track.get(0).calculatedAt);
            assertThrows(UnsupportedOperationException.class,frame.track::clear);
            assertThrows(UnsupportedOperationException.class,frame.predictions::clear);
            worker.submit(orbit,site,NOW,NOW+60001,listener);
            queue.poll(5,TimeUnit.SECONDS).run();
            assertNull(frames.get(2));
            worker.submit(orbit,site,NOW,NOW,listener);
            Runnable late = queue.poll(5,TimeUnit.SECONDS);
            worker.cancel();
            late.run();
            assertEquals(3,frames.size());
        }
    }

    // Synthetic ISS-shaped orbit for local geometry only.
    private static final String A = "1 25544U 98067A   24001.00000000  .00010000  00000-0  18000-3 0  9990";
    private static final String B = "2 25544  51.6400 120.0000 0005000  40.0000 100.0000 15.50000000123457";
    private static final long NOW = 1704067200000L;

    @Test public void valladoCaseFiveAndTimezoneIsolation() {
        TimeZone zone = TimeZone.getDefault();
        TLE tle = new TLE("1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753",
                "2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667");
        assertEquals(zone,TimeZone.getDefault());
        assertArrayEquals(new double[]{7022.46529266,-1400.08296755,0.03995155},tle.getRV(0.0)[0],1e-5);
        double[][] rv = tle.getRV(360.0);
        assertArrayEquals(new double[]{-7154.03120202,-3783.17682504,-3536.19412294},rv[0],1e-5);
        assertArrayEquals(new double[]{4.741887409,-4.151817765,-2.093935425},rv[1],1e-7);
    }

    @Test public void syntheticPassesAndGroundTrack() {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        assertEquals(NOW,orbit.epoch);
        IssOrbit.Point last = orbit.position(NOW);
        boolean split = false;
        for (int i=1;i<=105;i++) {
            IssOrbit.Point p = orbit.position(NOW+i*60000L);
            assertTrue(p.altitudeKm>350 && p.altitudeKm<500);
            split |= !last.connects(p);
            last = p;
        }
        assertTrue(split);
        List<IssOrbit.Pass> passes = orbit.geometric(IssOrbit.Observer.WICKFORD,NOW);
        assertFalse(passes.isEmpty());
        long after = NOW;
        for (IssOrbit.Pass pass : passes) {
            assertTrue(pass.rise>after && pass.set>pass.rise && pass.peakDegrees>0);
            after = pass.set;
        }
        assertTrue(orbit.geometric(IssOrbit.Observer.WICKFORD,NOW+604800001).isEmpty());
        assertFalse(new IssOrbit(A,B,NOW+60001).usable(NOW));
    }

    @Test(expected=IllegalArgumentException.class) public void corruptChecksum() {
        new IssOrbit(A,B.replace("120.","121."),NOW);
    }

    @Test public void ommMatchesSyntheticTle() throws Exception {
        org.json.JSONObject record = new org.json.JSONObject()
                .put("NORAD_CAT_ID",25544).put("EPOCH","2024-01-01T00:00:00.000000")
                .put("MEAN_MOTION",15.5).put("INCLINATION",51.64).put("ECCENTRICITY",0.0005)
                .put("RA_OF_ASC_NODE",120).put("ARG_OF_PERICENTER",40).put("MEAN_ANOMALY",100)
                .put("BSTAR",0.00018);
        IssOrbit omm = IssOrbit.fromJson("["+record+"]",NOW);
        IssOrbit tle = new IssOrbit(A,B,NOW);
        for (long time=NOW;time<NOW+86400000;time+=3600000) {
            assertEquals(tle.position(time).latitude,omm.position(time).latitude,1e-6);
            assertEquals(tle.position(time).longitude,omm.position(time).longitude,1e-6);
        }
        for (String key : new String[]{"NORAD_CAT_ID","MEAN_MOTION","REF_FRAME","EPOCH"}) {
            org.json.JSONObject bad = new org.json.JSONObject(record.toString()).put(key,0);
            try {
                IssOrbit.fromJson("["+bad+"]",NOW);
                fail(key);
            } catch (IllegalArgumentException expected) { /* fail closed */ }
        }
    }

    // Skyfield 1.53, sgp4 2.25, builtin timescale, WGS84 sea level, no refraction.
    // Synthetic A/B above, UTC seconds after epoch, independent 0.25 s samples.
    @Test public void wickfordReferencePasses() {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        List<IssOrbit.Pass> passes = orbit.geometric(IssOrbit.Observer.WICKFORD,NOW);
        double[][] expected = {{9640,9964,2.870709},{15244,15846.25,22.049908},
                {21003,21653,69.215988},{26805.75,27458.75,89.140536},
                {32609.25,33250.25,43.669349},{38429.75,38962,11.532006}};
        for (int i=0;i<expected.length;i++) {
            IssOrbit.Pass p = passes.get(i);
            assertEquals(expected[i][0],(p.rise-NOW)/1000.0,1);
            assertEquals(expected[i][1],(p.set-NOW)/1000.0,1);
            assertEquals(expected[i][2],p.peakDegrees,0.05);
            assertTrue(p.rise<p.peak && p.peak<p.set);
        }
        assertTrue(passes.get(6).rise>=NOW+86400000L);
    }

    @Test public void betweenSamplesAndNearMiss() {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        // Independent 10 ms grid. The 13 second pass falls between 9840 and 9870.
        IssOrbit.Observer grazing = new IssOrbit.Observer(55.97,0.52);
        IssOrbit.Pass p = orbit.geometric(grazing,NOW).get(0);
        assertEquals(9852.13,(p.rise-NOW)/1000.0,1);
        assertEquals(9865.50,(p.set-NOW)/1000.0,1);
        assertEquals(0.004234,p.peakDegrees,0.001);
        assertFalse(orbit.viewingCandidate(grazing,p,NOW));
        assertTrue(orbit.geometric(new IssOrbit.Observer(55.98,0.52),NOW).get(0).rise>NOW+10000000);
    }

    @Test public void skyfieldDe421IlluminationAndTwilight() {
        IssOrbit orbit = new IssOrbit(A,B,NOW);
        IssOrbit.Observer site = IssOrbit.Observer.WICKFORD;
        long[] seconds = {9800,15540,21330,27130,32930,38700};
        double[] altitude = {-47.814,-33.577,-18.711,-4.915,6.358,13.512};
        for (int i=0;i<seconds.length;i++) {
            long time = NOW+seconds[i]*1000;
            assertEquals(altitude[i],IssOrbit.solarElevation(site,time),0.05);
            assertEquals(i>=2,orbit.fullySunlit(time));
        }
        List<IssOrbit.Pass> list = orbit.geometric(site,NOW);
        assertFalse(orbit.viewingCandidate(site,list.get(1),NOW));
        assertTrue(orbit.viewingCandidate(site,list.get(2),NOW));
        assertFalse(orbit.viewingCandidate(site,list.get(3),NOW));
        assertFalse(orbit.viewingCandidate(site,list.get(2),NOW+604800001));
    }

    @Test public void valladoDeepSpaceNegativeTime() {
        TLE tle = new TLE("1 04632U 70093B   04031.91070959 -.00000084  00000-0  10000-3 0  9955",
                "2 04632  11.4628 273.1101 1450506 207.6000 143.9350  1.20231981 44145");
        double[][] rv = tle.getRV(-5184.0);
        assertEquals(0,tle.getSgp4Error());
        assertArrayEquals(new double[]{-29020.02587128,13819.84419063,-5713.33679183},rv[0],1e-5);
        assertArrayEquals(new double[]{-1.768068390,-3.235371192,-0.395206135},rv[1],1e-7);
    }

    @Test public void rollbackWithinValidElementPeriod() {
        assertTrue(IssOrbit.clockSafe(NOW,NOW+60000));
        assertFalse(IssOrbit.clockSafe(NOW,NOW+60001));
    }

    @Test public void observerHorizon() {
        IssOrbit.Observer origin = new IssOrbit.Observer(0,0);
        assertEquals(90,origin.elevation(new double[]{6800,0,0}),0.001);
        assertEquals(0,origin.elevation(new double[]{6378.137,1000,0}),0.001);
    }
}
