package com.apogee.dashboard.core.domain;

import java.util.ArrayList;
import java.util.List;
import sgp4.SGP4;
import sgp4.TLE;
import static java.lang.Math.*;

/** Thread-safe SGP4 model. UTC approximates UT1, polar motion neglected. */
public final class IssOrbit {
    private static final long WEEK = 604800000L;
    private static final double A = 6378.137, E2 = 0.00669437999014;
    private final TLE tle;
    public final long epoch, fetched;

    public IssOrbit(String first, String second, long fetched) {
        check(first, "1 25544U ");
        check(second, "2 25544 ");
        if (!first.substring(18,32).matches("[0-9]{5}[.][0-9]{8}")
                || !second.substring(8,63).matches("[0-9. ]+")) throw new IllegalArgumentException();
        int year = Integer.parseInt(first.substring(18,20));
        int day = Integer.parseInt(first.substring(20,23));
        if (day<1 || day>(year%4==0 ? 366 : 365)
                || !second.substring(8,63).matches(
                    " *[0-9]{1,3}[.][0-9]{4} +[0-9]{1,3}[.][0-9]{4} [0-9]{7}"
                    + " +[0-9]{1,3}[.][0-9]{4} +[0-9]{1,3}[.][0-9]{4} [0-9]{2}[.][0-9]{8}"))
            throw new IllegalArgumentException();
        tle = new TLE(first, second);
        if (tle.getParseErrors() != null || !(tle.getN()>14 && tle.getN()<17
                && tle.getIncDeg()>50 && tle.getIncDeg()<53 && tle.getEcc()<0.02
                && tle.getRaanDeg()<360 && tle.getArgpDeg()<360 && tle.getMaDeg()<360
                && abs(tle.getBstar())<0.1)) throw new IllegalArgumentException();
        epoch = tle.getEpoch().getTime();
        this.fetched = fetched;
    }

    public static IssOrbit fromJson(String body,long fetched) throws org.json.JSONException {
        org.json.JSONArray array = new org.json.JSONArray(body);
        if (array.length()!=1) throw new IllegalArgumentException();
        return new IssOrbit(new Elements(array.getJSONObject(0)),fetched);
    }

    private IssOrbit(TLE elements,long time) {
        tle = elements;
        fetched = time;
        epoch = elements.getEpoch().getTime();
        if (usable(time)) position(time);
    }

    /** CelesTrak GP omits redundant Earth, TEME, UTC and SGP4 defaults. */
    private static final class Elements extends TLE {
        Elements(org.json.JSONObject row) throws org.json.JSONException {
            if (!"25544".equals(row.optString("NORAD_CAT_ID",""))
                    || !"TEME".equals(row.optString("REF_FRAME","TEME"))
                    || !"UTC".equals(row.optString("TIME_SYSTEM","UTC"))
                    || !"EARTH".equals(row.optString("CENTER_NAME","EARTH"))
                    || !"SGP4".equals(row.optString("MEAN_ELEMENT_THEORY","SGP4")))
                throw new IllegalArgumentException();
            String stamp = row.optString("EPOCH","");
            Long ms = Iso8601Parser.parseUtcMillis(stamp.endsWith("Z") ? stamp : stamp+"Z");
            if (ms==null || ms<900000000000L) throw new IllegalArgumentException();
            epoch = new java.util.Date(ms);
            rec = new sgp4.ElsetRec();
            rec.jdsatepoch = 2440587.5 + ms/86400000L;
            rec.jdsatepochF = (ms%86400000L)/86400000.0;
            objectID = "25544";
            n = row.getDouble("MEAN_MOTION");
            incDeg = row.getDouble("INCLINATION");
            ecc = row.getDouble("ECCENTRICITY");
            raanDeg = row.getDouble("RA_OF_ASC_NODE");
            argpDeg = row.getDouble("ARG_OF_PERICENTER");
            maDeg = row.getDouble("MEAN_ANOMALY");
            bstar = row.getDouble("BSTAR");
            if (!(n>14 && n<17 && incDeg>50 && incDeg<53 && ecc>=0 && ecc<0.02
                    && raanDeg>=0 && raanDeg<360 && argpDeg>=0 && argpDeg<360
                    && maDeg>=0 && maDeg<360 && abs(bstar)<0.1)) throw new IllegalArgumentException();
            setValsToRec();
        }
    }

    public double bearing(Observer site, long time) {
        double[] p = fixed(time);
        double x = p[0]*cos(site.lon)+p[1]*sin(site.lon)-site.horizontal;
        double east = p[1]*cos(site.lon)-p[0]*sin(site.lon);
        double north = (p[2]-site.vertical)*cos(site.lat)-x*sin(site.lat);
        return (toDegrees(atan2(east,north))+360)%360;
    }

    private static void check(String line, String prefix) {
        if (line == null || line.length()!=69 || !line.startsWith(prefix)) throw new IllegalArgumentException();
        int sum = 0;
        for (int i=0; i<68; i++) {
            char c = line.charAt(i);
            if (c == '-') sum++;
            if (c >= '0' && c <= '9') sum += c-'0';
        }
        if (line.charAt(68) != '0'+sum%10) throw new IllegalArgumentException();
    }

    public static boolean clockSafe(long now,long highWater) {
        return now>=0 && highWater>=0 && highWater-60000<=now;
    }

    public boolean usable(long now) {
        return now >= epoch-60000 && now <= epoch+WEEK && fetched >= now-WEEK && fetched <= now+60000;
    }

    public static final class Observer {
        public static final Observer WICKFORD = new Observer(51.61,0.52);
        private final double lon, lat, horizontal, vertical;

        public Observer(double latitude, double longitude) {
            if (!(abs(latitude)<=90 && abs(longitude)<=180)) throw new IllegalArgumentException();
            lon = toRadians(longitude);
            lat = toRadians(latitude);
            double n = A/sqrt(1-E2*sin(lat)*sin(lat));
            horizontal = n*cos(lat);
            vertical = n*(1-E2)*sin(lat);
        }

        double elevation(double[] xyz) {
            double x = xyz[0]*cos(lon)+xyz[1]*sin(lon)-horizontal;
            double east = xyz[1]*cos(lon)-xyz[0]*sin(lon);
            double z = xyz[2]-vertical;
            return toDegrees(atan2(x*cos(lat)+z*sin(lat),hypot(east,z*cos(lat)-x*sin(lat))));
        }
    }

    private double[] fixed(long time) {
        if (time<epoch-60000 || time>epoch+WEEK) throw new IllegalStateException();
        double[] p;
        // The vendor mutates ElsetRec and the error flag together. Each RV array is fresh.
        synchronized (tle) {
            if (Thread.currentThread().isInterrupted())
                throw new java.util.concurrent.CancellationException();
            p = tle.getRV((time-epoch)/60000.0)[0];
            if (tle.getSgp4Error()!=0) throw new IllegalStateException();
        }
        double radius = hypot(hypot(p[0],p[1]),p[2]);
        if (!(radius>6500 && radius<7100)) throw new IllegalStateException();
        double angle = SGP4.gstime(time/86400000.0+2440587.5);
        return new double[]{p[0]*cos(angle)+p[1]*sin(angle),p[1]*cos(angle)-p[0]*sin(angle),p[2]};
    }

    public static final class Point {
        public final long calculatedAt;
        public final double latitude, longitude, altitudeKm;

        Point(long time, double[] xyz) {
            calculatedAt = time;
            longitude = toDegrees(atan2(xyz[1],xyz[0]));
            double r = hypot(xyz[0],xyz[1]);
            double lat = atan2(xyz[2],r);
            double n = A;
            for (int i=0;i<5;i++) {
                n = A/sqrt(1-E2*sin(lat)*sin(lat));
                lat = atan2(xyz[2]+n*E2*sin(lat),r);
            }
            latitude = toDegrees(lat);
            altitudeKm = r/cos(lat)-n;
        }

        public boolean connects(Point other) {
            return abs(longitude-other.longitude)<=180;
        }
    }

    public Point position(long now) {
        if (!usable(now)) throw new IllegalStateException();
        return new Point(now,fixed(now));
    }

    public static final class Pass {
        public final long rise, peak, set;
        public final double peakDegrees;
        Pass(long rise, long peak, long set, double elevation) {
            this.rise = rise;
            this.peak = peak;
            this.set = set;
            peakDegrees = elevation;
        }
    }

    private long crossing(Observer site,long start,long end,boolean rising) {
        while (end-start>100) {
            long mid = (start+end)/2;
            if ((site.elevation(fixed(mid))>=0)==rising) end = mid;
            else start = mid;
        }
        return end;
    }

    private long maximum(Observer site,long left,long right) {
        while (right-left>100) {
            long d = (right-left)/3;
            if (site.elevation(fixed(left+d)) < site.elevation(fixed(right-d))) left += d;
            else right -= d;
        }
        return (left+right)/2;
    }

    /** Refine local maxima even when all three samples are below the geometric horizon. */
    public List<Pass> geometric(Observer site,long now) {
        return geometric(site,now,12);
    }

    public List<Pass> geometric(Observer site,long now,int count) {
        if (count<1 || count>12) throw new IllegalArgumentException();
        List<Pass> passes = new ArrayList<>();
        if (!usable(now)) return java.util.Collections.unmodifiableList(passes);
        long limit = epoch+WEEK;
        double previous = Double.NEGATIVE_INFINITY;
        double middle = site.elevation(fixed(now));
        for (long t=now; t<limit && passes.size()<count; t+=30000) {
            long next = min(t+30000,limit);
            double after = site.elevation(fixed(next));
            if (middle>=previous && (middle>after || next==limit) && max(middle,after)>-1) {
                long peak = maximum(site,max(now,t-30000),next);
                double high = site.elevation(fixed(peak));
                if (high>0) {
                    long left = max(now,peak-900000), right = min(limit,peak+900000);
                    if (site.elevation(fixed(left))<0 && site.elevation(fixed(right))<0) {
                        passes.add(new Pass(crossing(site,left,peak,true),peak,
                                crossing(site,peak,right,false),high));
                    }
                }
            }
            previous = middle;
            middle = after;
        }
        return java.util.Collections.unmodifiableList(passes);
    }

    /** USNO approximate Sun, rotated to Earth-fixed coordinates. Angle in degrees.
     * https://aa.usno.navy.mil/faq/sun_approx */
    private static double[] sun(long time) {
        double d = time/86400000.0-10957.5;
        double g = toRadians(357.529+0.98560028*d);
        double lambda = toRadians(280.459+0.98564736*d+1.915*sin(g)+0.020*sin(2*g));
        double tilt = toRadians(23.439-0.00000036*d);
        double x = cos(lambda), y = cos(tilt)*sin(lambda);
        double theta = SGP4.gstime(2451545.0+d);
        return new double[]{x*cos(theta)+y*sin(theta),y*cos(theta)-x*sin(theta),sin(tilt)*sin(lambda)};
    }

    private static double unit(double value) {
        return max(-1.0,min(1.0,value));
    }

    static double solarElevation(Observer site,long time) {
        double[] s = sun(time);
        return toDegrees(asin(unit((s[0]*cos(site.lon)+s[1]*sin(site.lon))*cos(site.lat)+s[2]*sin(site.lat))));
    }

    boolean fullySunlit(long time) {
        double[] p = fixed(time), s = sun(time);
        double distance = hypot(hypot(p[0],p[1]),p[2]);
        double separation = acos(unit(-(p[0]*s[0]+p[1]*s[1]+p[2]*s[2])/distance));
        // Equatorial Earth radius, solar half-angle rounded up and a small limb margin.
        return separation>asin(A/distance)+toRadians(0.35);
    }

    public boolean viewingCandidate(Observer site,Pass pass,long now) {
        return usable(now) && pass.rise>=now && pass.set<=epoch+WEEK && pass.peakDegrees>=10
                && solarElevation(site,pass.peak)<=-6 && fullySunlit(pass.peak);
    }
}
