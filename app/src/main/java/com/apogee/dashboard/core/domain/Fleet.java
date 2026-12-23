package com.apogee.dashboard.core.domain;

import java.util.*;
import com.apogee.dashboard.core.domain.MissionFacts.Stage;

/** Bounded joins over provider-linked Falcon 9 stages and cached SpaceX history. */
public final class Fleet {
    private final Map<String,Launch> flown = new LinkedHashMap<>();
    private final Map<String,Stage> latest = new HashMap<>();
    private final Map<String,Set<String>> links = new HashMap<>();
    public final long asOfUtc;

    public Fleet(List<Launch> history, List<Stage> falconStages, long asOf) {
        asOfUtc = asOf;
        for (Launch l : history) {
            if (l.getSourceUpdatedUtc()!=null && l.getSourceUpdatedUtc()>asOf) continue;
            if (l.getNetUtc()!=null && l.getNetUtc()>asOf && l.getPrecision()==LaunchPrecision.EXACT) continue;
            if (!"SpaceX".equalsIgnoreCase(l.getProvider())) continue;
            switch (l.getStatus()) {
                case SUCCESS: case FAILURE: case PARTIAL_FAILURE:
                    flown.put(l.getId(),l);
                    break;
                default: break;
            }
        }
        List<Stage> recent = new ArrayList<>(falconStages);
        Collections.sort(recent,(a,b) -> {
            int order = Long.compare(b.booster.fetched,a.booster.fetched);
            if (order!=0) return order;
            order = a.booster.id.compareTo(b.booster.id);
            return order!=0 ? order : a.launchId.compareTo(b.launchId);
        });
        for (Stage s : recent) {
            Launch launch = flown.get(s.launchId);
            if (launch==null || s.booster.fetched>asOf
                    || (s.booster.updated!=null && s.booster.updated>asOf) || launch.getRocket()==null
                    || !launch.getRocket().matches("(?i)Falcon 9(?: .+)?")) continue;
            String id = s.booster.id;
            if (!links.containsKey(id)) {
                if (links.size()>=100) continue;
                links.put(id,new LinkedHashSet<>());
            }
            links.get(id).add(s.launchId);
            Stage old = latest.get(id);
            if (old == null || old.booster.fetched < s.booster.fetched) latest.put(id,s);
        }
    }

    public List<Launch> flights(String id) {
        List<Launch> result = new ArrayList<>();
        if (links.containsKey(id)) for (String link : links.get(id)) result.add(flown.get(link));
        return Collections.unmodifiableList(result);
    }

    public List<Stage> directory(String term, boolean rankedOnly) {
        List<Stage> result = new ArrayList<>();
        for (Stage s : latest.values()) {
            if (rankedOnly && s.documentedFlights == null) continue;
            String query = term.trim().toLowerCase(Locale.US);
            if (s.booster.id.toLowerCase(Locale.US).contains(query)
                    || s.serial.toLowerCase(Locale.US).contains(query)) result.add(s);
        }
        Collections.sort(result, (a,b) -> {
            int rank = rankedOnly ? b.documentedFlights.compareTo(a.documentedFlights) : 0;
            return rank == 0 ? a.booster.id.compareTo(b.booster.id) : rank;
        });
        return Collections.unmodifiableList(result);
    }

    public String scope() {
        return "Partial cache · " + flown.size() + " unique SpaceX missions with reported success, failure"
                + " or partial failure · exact NET in UTC for yearly counts and mean interval · checked "
                + TimeFormatter.formatUtcDateTime(asOfUtc);
    }

    public List<Long> times(int year) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        List<Long> result = new ArrayList<>();
        for (Launch l : flown.values()) {
            if (l.getNetUtc() == null || l.getPrecision() != LaunchPrecision.EXACT || l.getNetUtc() > asOfUtc) continue;
            c.setTimeInMillis(l.getNetUtc());
            if (c.get(Calendar.YEAR) == year) result.add(l.getNetUtc());
        }
        Collections.sort(result);
        return Collections.unmodifiableList(result);
    }

    public Double meanIntervalDays(int year) {
        List<Long> times = times(year);
        int last = times.size()-1;
        return last < 1 ? null : (times.get(last)-times.get(0)) / (86400000.0 * last);
    }
}
