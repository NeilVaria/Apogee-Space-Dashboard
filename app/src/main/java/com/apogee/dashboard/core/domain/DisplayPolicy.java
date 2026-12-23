package com.apogee.dashboard.core.domain;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.TimeZone;

/** Local presentation only. The unfiltered feed remains authoritative for detail and refresh. */
public final class DisplayPolicy {
    private long due = -1;

    public boolean advance(long elapsed, int seconds, boolean ambient) {
        if (!ambient || seconds <= 0) {
            due = -1;
            return false;
        }
        if (due >= 0 && elapsed < due) return false;
        boolean rotate = due >= 0;
        due = elapsed + seconds * 1000L;
        return rotate;
    }

    public static boolean nightAt(long utc, int start, int end) {
        Calendar local = Calendar.getInstance(TimeZone.getTimeZone("Europe/London"));
        local.setTimeInMillis(utc);
        int hour = local.get(Calendar.HOUR_OF_DAY);
        return start > end ? hour >= start || hour < end : hour >= start && hour < end;
    }

    /** Absolute London end boundary gives each night its own override, even across sleep or recreation. */
    public static long nightEnd(long utc, int start, int end) {
        if (!nightAt(utc,start,end)) return 0;
        Calendar local = Calendar.getInstance(TimeZone.getTimeZone("Europe/London"));
        local.setTimeInMillis(utc);
        if (local.get(Calendar.HOUR_OF_DAY)>=end) local.add(Calendar.DAY_OF_MONTH,1);
        local.set(Calendar.HOUR_OF_DAY,end);
        local.set(Calendar.MINUTE,0);
        local.set(Calendar.SECOND,0);
        local.set(Calendar.MILLISECOND,0);
        return local.getTimeInMillis();
    }

    public static boolean dim(long boundary, long override) {
        return boundary!=0 && boundary!=override;
    }

    public static RepositoryState spaceX(RepositoryState raw) {
        return filter(raw, "SpaceX", "", "");
    }

    public static RepositoryState filter(RepositoryState raw, String provider, String rocket, String country) {
        LaunchSnapshot s = raw.getSnapshot();
        if (s == null || s.isLoading()) return raw;
        ArrayList<Launch> launches = new ArrayList<>();
        boolean keepNotice = false;
        for (Launch l : s.getLaunches()) {
            if ((provider.isEmpty() || provider.equalsIgnoreCase(l.getProvider()))
                    && (rocket.isEmpty() || rocket.equalsIgnoreCase(l.getRocket()))
                    && (country.isEmpty() || country.equals(Schedule.country(l.getLocation())))) {
                launches.add(l);
                if (l.getId().equals(s.getNoticeLaunchId())) keepNotice = true;
            }
        }
        LaunchSnapshot local = new LaunchSnapshot(s.getSchemaVersion(), s.getFetchedAtUtc(),
                s.getSource(), s.isPartial(), s.isSynthetic(), false,
                keepNotice ? s.getNoticeBanner() : null, keepNotice ? s.getNoticeLaunchId() : null, launches);
        return new RepositoryState(local, raw.hasCache(), raw.isInitialLoadComplete(), raw.isRefreshing(),
                raw.isOffline(), raw.isRateLimited(), raw.getErrorMessage(), raw.getNextEligibleRefreshUtc());
    }
}
