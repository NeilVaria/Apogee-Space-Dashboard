package com.apogee.dashboard.core.domain;

import java.util.*;

/** Inputs are normalized source facts, independent of any unverified detail endpoint. */
public final class MissionFacts {
    private MissionFacts() {}

    public static final class Evidence {
        public final String id, source;
        public final long fetched;
        public final Long updated;

        public Evidence(String id, String source, long fetched, Long updated) {
            this.id = required(id);
            this.source = required(source);
            this.fetched = fetched;
            this.updated = updated;
        }

        public String credit() {
            return source + " · checked " + TimeFormatter.formatUtcDateTime(fetched)
                    + " · updated " + (updated == null ? "unknown" : TimeFormatter.formatUtcDateTime(updated));
        }
    }

    public enum Recovery { UNKNOWN, SUCCESS, FAILURE, NO_ATTEMPT }
    public enum Phase { PLANNED, COMPLETED, UNKNOWN }

    public static final class Payload {
        public final Evidence record;
        public final String launchId, name, orbit;
        public final Double kilograms;

        public Payload(Evidence record, String name, String orbit, Double kilograms) {
            this(record,null,name,orbit,kilograms);
        }

        public Payload(Evidence record,String launchId,String name,String orbit,Double kilograms) {
            this.launchId = launchId==null ? null : required(launchId);
            this.record = Objects.requireNonNull(record);
            this.name = label(name);
            this.orbit = label(orbit);
            this.kilograms = positive(kilograms);
        }
    }

    public static List<Payload> payloadsFor(String launchId,List<Payload> rows) {
        String id = required(launchId);
        List<Payload> linked = new ArrayList<>();
        for (Payload p : rows) if (id.equals(p.launchId)) linked.add(p);
        return linked;
    }

    /** These inputs describe recovery only. The parent launch outcome is deliberately absent. */
    public static Recovery recovery(Boolean attempted,Boolean successful) {
        if (Boolean.FALSE.equals(attempted))
            return Boolean.TRUE.equals(successful) ? Recovery.UNKNOWN : Recovery.NO_ATTEMPT;
        if (!Boolean.TRUE.equals(attempted) || successful==null) return Recovery.UNKNOWN;
        return successful ? Recovery.SUCCESS : Recovery.FAILURE;
    }

    public static Double kilograms(Double value,String unit) {
        if (positive(value)==null) return null;
        if ("kg".equals(unit)) return value;
        if ("t".equals(unit)) return positive(value*1000);
        return null;
    }

    public static Double metres(Double value,String unit) {
        return "m".equals(unit) ? positive(value) : null;
    }

    public static final class Stage {
        public final Evidence booster;
        public final String launchId, plan, serial, status;
        public final Boolean reused;
        public final Recovery outcome;
        public final Integer documentedFlights;

        public Stage(Evidence booster, String launchId, String plan, Recovery outcome, Integer flights) {
            this(booster,launchId,plan,outcome,flights,null,null,null);
        }

        public Stage(Evidence booster,String launchId,String plan,Recovery outcome,Integer flights,
                     String serial,String status,Boolean reused) {
            this.serial = label(serial);
            this.status = label(status);
            this.reused = reused;
            this.booster = Objects.requireNonNull(booster);
            this.launchId = required(launchId);
            this.plan = label(plan);
            this.outcome = outcome == null ? Recovery.UNKNOWN : outcome;
            documentedFlights = flights != null && flights >= 0 ? flights : null;
        }
    }

    public static final class Event {
        public final Evidence record;
        public final String text;
        public final Phase phase;
        public final Long time;
        public final LaunchPrecision precision;

        public Event(Evidence record, String text, Phase phase, Long time, LaunchPrecision precision) {
            this.record = Objects.requireNonNull(record);
            this.text = required(text);
            this.phase = phase == null ? Phase.UNKNOWN : phase;
            this.time = time;
            this.precision = time == null || precision == null ? LaunchPrecision.UNKNOWN : precision;
        }
    }

    /** Collapse repeated provider records before applying the presentation limit.
     * IDs must be namespaced by provider and entity kind before combining feeds.
     */
    public static List<Event> milestones(List<Event> input,long asOf) {
        Map<String,Event> latest = new TreeMap<>();
        for (Event next : input) {
            Evidence e = next.record;
            if (e.fetched>asOf || (e.updated!=null && e.updated>asOf)) continue;
            Event previous = latest.get(e.id);
            if (previous==null || newer(e,previous.record)) latest.put(e.id,next);
        }
        return timeline(new ArrayList<>(latest.values()));
    }

    private static boolean newer(Evidence next,Evidence old) {
        if (!Objects.equals(next.updated,old.updated)) {
            if (next.updated==null) return false;
            return old.updated==null || next.updated>old.updated;
        }
        return next.fetched>old.fetched;
    }

    /** Preserve undated events separately at the end. Never sort by the device fetch time. */
    public static List<Event> timeline(List<Event> input) {
        List<Event> dated = new ArrayList<>(), unknown = new ArrayList<>();
        for (Event e : input) {
            if (e.time == null || e.precision == LaunchPrecision.UNKNOWN) unknown.add(e);
            else dated.add(e);
        }
        Collections.sort(dated, (a,b) -> a.time.compareTo(b.time));
        List<Event> result = new ArrayList<>(dated.subList(Math.max(0, dated.size()-50), dated.size()));
        result.addAll(unknown.subList(0, Math.min(50-result.size(),unknown.size())));
        return result;
    }

    public static final class Rocket {
        public final Evidence configuration;
        public final String name, payloadDefinition, service, qualification;
        public final Double heightM, payloadKg;

        public Rocket(Evidence config, String name, Double height, String definition, Double payload) {
            this(config,name,height,definition,payload,null,null);
        }

        public Rocket(Evidence config,String name,Double height,String definition,Double payload,
                      String service,String qualification) {
            this.service = label(service);
            this.qualification = label(qualification);
            configuration = Objects.requireNonNull(config);
            this.name = required(name);
            heightM = positive(height);
            payloadDefinition = label(definition);
            payloadKg = positive(payload);
        }

        public boolean comparablePayload(Rocket other) {
            return payloadKg != null && other.payloadKg != null && !"Unknown".equalsIgnoreCase(payloadDefinition)
                    && payloadDefinition.equals(other.payloadDefinition);
        }

        /** Heights in metres share one baseline. Missing measurements produce no bars. */
        public double[] bars(Rocket other, int pixels) {
            if (heightM == null || other.heightM == null || pixels <= 0) return new double[0];
            double scale = pixels / Math.max(heightM, other.heightM);
            return new double[]{heightM * scale, other.heightM * scale};
        }
    }

    private static Double positive(Double x) {
        return x == null || x.isInfinite() || !(x > 0) ? null : x;
    }

    private static String label(String s) {
        return s == null || s.trim().isEmpty() ? "Unknown" : s.trim();
    }

    private static String required(String s) {
        if (s == null || s.trim().isEmpty()) throw new IllegalArgumentException("Missing source identity or text");
        return s.trim();
    }
}
