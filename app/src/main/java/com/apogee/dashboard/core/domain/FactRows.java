package com.apogee.dashboard.core.domain;

import java.util.*;
import static com.apogee.dashboard.core.domain.MissionFacts.*;

/** Presentation of already normalized records. No endpoint or navigation dependency. */
public final class FactRows {
    private FactRows() {}

    private static String measure(Double value,String unit) {
        return value==null ? "Unknown" : value+" "+unit;
    }

    public static String payload(Payload p) {
        if (p==null) return "Payload unknown";
        return p.name+" · "+measure(p.kilograms,"kg")+" · orbit "+p.orbit+"\n"+p.record.credit();
    }

    public static String stage(Stage s) {
        if (s==null) return "Booster unknown";
        String reuse = s.reused==null ? "Unknown" : s.reused ? "Yes" : "No";
        return s.serial+" · ID "+s.booster.id+" · "+s.status+"\nDocumented flights "
                +(s.documentedFlights==null ? "Unknown" : s.documentedFlights)+" · reused on "+s.launchId+" · "+reuse
                +"\nRecovery plan · "+s.plan+"\nReported outcome · "+s.outcome.name().replace('_',' ')
                +"\n"+s.booster.credit();
    }

    public static String rocket(Rocket r) {
        return r.name+" · "+r.configuration.id+" · "+r.service+"\nHeight "+measure(r.heightM,"m")
                +" · payload "+measure(r.payloadKg,"kg")+" · "+r.payloadDefinition
                +"\nQualification · "+r.qualification+"\n"+r.configuration.credit();
    }

    public static String comparison(Rocket a,Rocket b) {
        if (a.configuration.id.equals(b.configuration.id)) return "Choose two different configurations";
        String height = a.heightM==null || b.heightM==null ? "Height unavailable" : "Shared linear height scale · metres";
        String payload = a.payloadKg==null || b.payloadKg==null ? "Payload unavailable"
                : a.comparablePayload(b) ? "Comparable payload · "+a.payloadDefinition
                : "Payload definitions differ or are unknown";
        return height+"\n"+payload;
    }

    public static List<String> leaderboard(Fleet fleet) {
        List<String> rows = new ArrayList<>();
        rows.add(fleet.scope()+"\nFalcon 9 · documented flight totals only · omitted without counts "
                +fleet.withoutDocumentedCount);
        int rank = 0, count = 0, last = -1;
        for (Stage s : fleet.directory("",true)) {
            count++;
            if (s.documentedFlights!=last) rank = count;
            last = s.documentedFlights;
            rows.add("#"+rank+" · "+s.serial+" · "+s.booster.id+" · "+last+" flights\n"+s.booster.credit());
        }
        if (count==0) rows.add("No documented counts");
        return rows;
    }

    public static String statistics(Fleet fleet,int year) {
        Double days = fleet.meanIntervalDays(year);
        return fleet.scope()+"\n"+year+" · "+fleet.times(year).size()+" launches · mean interval "
                +(days==null ? "Unknown" : String.format(Locale.UK,"%.2f days",days));
    }

    public static String milestone(Event e) {
        String date = "Undated";
        if (e.time!=null) switch (e.precision) {
            case EXACT: date = TimeFormatter.formatUtcDateTime(e.time); break;
            case ESTIMATED: date = "Estimated "+TimeFormatter.formatUtcDateTime(e.time); break;
            case DAY: date = TimeFormatter.formatDateBucketUtc(e.time); break;
            case MONTH: date = TimeFormatter.formatMonthBucketUtc(e.time); break;
            case YEAR: date = TimeFormatter.formatYearBucketUtc(e.time); break;
            default: break;
        }
        return date+" · "+e.phase+"\n"+e.text+"\n"+e.record.credit();
    }
}
