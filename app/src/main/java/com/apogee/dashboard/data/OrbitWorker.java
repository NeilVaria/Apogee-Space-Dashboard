package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.IssOrbit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;

/** One per tracking session. Call submit, cancel and close on the callback thread. */
public final class OrbitWorker implements AutoCloseable {
    public interface Listener {
        void ready(Frame frame);
        void unavailable();
    }

    public static final class Prediction {
        public final IssOrbit.Pass pass;
        public final double riseBearing, setBearing;
        public final boolean possibleAtPeak;

        private Prediction(IssOrbit orbit, IssOrbit.Observer site, IssOrbit.Pass pass, long now) {
            this.pass = pass;
            riseBearing = orbit.bearing(site,pass.rise);
            setBearing = orbit.bearing(site,pass.set);
            possibleAtPeak = orbit.viewingCandidate(site,pass,now);
        }
    }

    public static final class Frame {
        public final long epoch, fetched;
        public final List<IssOrbit.Point> track;
        public final List<Prediction> predictions;

        private Frame(IssOrbit orbit, List<IssOrbit.Point> points, List<Prediction> passes) {
            epoch = orbit.epoch;
            fetched = orbit.fetched;
            track = Collections.unmodifiableList(points);
            predictions = passes;
        }
    }

    private final ThreadPoolExecutor cpu = new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1), task -> new Thread(task,"apogee-orbit"));
    private final Executor callbacks;
    private Future<?> pending;
    private volatile long generation;
    // Access only from the single CPU worker.
    private IssOrbit cachedOrbit;
    private IssOrbit.Observer cachedSite;
    private long predictedAt;
    private List<Prediction> cached;

    public OrbitWorker(Executor callbacks) {
        this.callbacks = callbacks;
    }

    public void submit(IssOrbit orbit, IssOrbit.Observer site, long now, long highWater, Listener listener) {
        cancel();
        long token = generation;
        pending = cpu.submit(() -> {
            Frame result;
            try {
                if (!IssOrbit.clockSafe(now,highWater) || !orbit.usable(now))
                    throw new IllegalStateException();
                result = calculate(orbit,site,now);
            } catch (CancellationException cancelled) {
                return;
            } catch (RuntimeException invalid) {
                result = null;
            }
            Frame frame = result;
            if (token==generation) callbacks.execute(() -> {
                if (token!=generation) return;
                if (frame==null) listener.unavailable();
                else listener.ready(frame);
            });
        });
    }

    private Frame calculate(IssOrbit orbit, IssOrbit.Observer site, long now) {
        List<IssOrbit.Point> points = new ArrayList<>(96);
        for (int i=0; i<96 && orbit.usable(now+i*60000L); i++)
            points.add(orbit.position(now+i*60000L));
        if (orbit!=cachedOrbit || site!=cachedSite || now<predictedAt || now-predictedAt>=60000
                || (!cached.isEmpty() && now>=cached.get(0).pass.rise)) {
            List<Prediction> passes = new ArrayList<>();
            for (IssOrbit.Pass pass : orbit.geometric(site,now,4))
                passes.add(new Prediction(orbit,site,pass,now));
            cached = Collections.unmodifiableList(passes);
            cachedOrbit = orbit;
            cachedSite = site;
            predictedAt = now;
        }
        return new Frame(orbit,points,cached);
    }

    public void cancel() {
        generation++;
        if (pending!=null) pending.cancel(true);
        cpu.getQueue().clear();
        pending = null;
    }

    @Override public void close() {
        cancel();
        cpu.shutdownNow();
    }
}
