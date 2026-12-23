package com.apogee.dashboard.core.domain;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Rolling windows over the cached selection, with date-only buckets kept in UTC. */
public final class Schedule {
    private Schedule() {}

    public static String country(String location) {
        if (location == null || !location.contains(",")) return "";
        String suffix = location.substring(location.lastIndexOf(',') + 1).trim();
        String name = Countries.names.get(suffix);
        return name==null ? "" : name;
    }

    private static final class Countries {
        private static final java.util.Map<String,String> names = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        static {
            for (String code : Locale.getISOCountries()) {
                Locale region = new Locale("",code);
                String label = region.getDisplayCountry(Locale.ENGLISH);
                names.put(label,label);
                try {
                    names.put(region.getISO3Country(),label);
                } catch (java.util.MissingResourceException unavailable) {
                    // Some platform locale tables only supply a display name.
                }
            }
        }
    }

    public static java.util.List<String> choices(LaunchSnapshot raw,String key) {
        java.util.TreeSet<String> choices = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (raw!=null) for (Launch l : raw.getLaunches()) {
            String choice = key.equals("provider") ? l.getProvider() : key.equals("rocket")
                    ? l.getRocket() : country(l.getLocation());
            if (choice!=null && !choice.trim().isEmpty()) choices.add(choice);
        }
        java.util.List<String> rows = new java.util.ArrayList<>(choices);
        rows.add(0,"All");
        return rows;
    }

    public static String overview(LaunchSnapshot snapshot, long now) {
        Calendar local = Calendar.getInstance(TimeZone.getTimeZone("Europe/London"));
        local.setTimeInMillis(now);
        Calendar bucket = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        bucket.clear();
        bucket.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        long today = bucket.getTimeInMillis();
        int exact7 = 0, approximate7 = 0, exact30 = 0, approximate30 = 0, uncertain = 0;
        for (Launch l : snapshot.getLaunches()) {
            if (l.getStatus().isTerminal()) continue;
            LaunchPrecision precision = l.getPrecision();
            if (l.getNetUtc() == null || precision == LaunchPrecision.UNKNOWN
                    || precision == LaunchPrecision.MONTH || precision == LaunchPrecision.YEAR) {
                uncertain++;
                continue;
            }
            long delta = l.getNetUtc() - (precision == LaunchPrecision.DAY ? today : now);
            if (delta < 0 || delta >= 30L * 86400000) continue;
            boolean week = delta < 7L * 86400000;
            if (precision == LaunchPrecision.EXACT) {
                exact30++;
                if (week) exact7++;
            } else {
                approximate30++;
                if (week) approximate7++;
            }
        }
        return "Cached matches only · exact / approximate\n7 days  " + exact7 + " / " + approximate7
                + "     30 days  " + exact30 + " / " + approximate30 + "     Unplaced  " + uncertain;
    }
}
