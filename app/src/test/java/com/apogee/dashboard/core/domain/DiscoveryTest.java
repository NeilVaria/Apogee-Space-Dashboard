package com.apogee.dashboard.core.domain;

import static org.junit.Assert.*;
import static com.apogee.dashboard.core.domain.Discovery.*;
import java.util.*;
import org.json.*;
import org.junit.Test;

public class DiscoveryTest {
    @Test public void londonCalendarAndMissingDays() {
        long midnight = Iso8601Parser.parseUtcMillis("2026-07-19T23:00:00Z");
        assertNull(today(midnight-1).link);
        assertTrue(today(midnight).link.endsWith("/apollo-11/"));
        assertTrue(today(Iso8601Parser.parseUtcMillis("2026-12-25T12:00:00Z")).title.contains("Webb"));
        assertNull(today(Iso8601Parser.parseUtcMillis("2024-02-29T12:00:00Z")).link);
    }

    @Test public void allShuttleDatesAreValidAndAttributed() {
        Set<String> ids = new HashSet<>();
        long previous = 0;
        for (String record : ShuttleCalendar.FLIGHTS) {
            String[] fields = record.split(" ");
            assertTrue(ids.add(fields[0]));
            long start = Iso8601Parser.parseUtcMillis(fields[2]+"T00:00:00Z");
            assertTrue(start>previous);
            previous = start;
            if (fields[3].equals("-")) {
                assertTrue(fields[0].equals("51L") || fields[0].equals("107"));
            } else {
                previous = Iso8601Parser.parseUtcMillis(fields[3]+"T00:00:00Z");
                assertTrue(previous>start && previous-start<=18*86400000L);
            }
        }
        assertEquals(135,ids.size());
        int entries = 0, days = 0;
        for (int i=0;i<366;i++) {
            List<Item> rows = events(1704110400000L+i*86400000L);
            if (rows.get(0).link==null) continue;
            days++;
            for (Item item : rows) {
                assertTrue(item.link.startsWith("https://www.nasa.gov/") || item.link.startsWith("https://science.nasa.gov/"));
                entries++;
            }
        }
        assertEquals(275,entries);
        assertEquals(192,days);
    }

    @Test public void newsBoundsAndPublisherLinks() throws Exception {
        JSONArray articles = new JSONArray();
        for (int i=0;i<25;i++) articles.put(new JSONObject()
            .put("title",new String(new char[300]).replace((char)0,'x')).put("news_site","Publisher")
            .put("published_at","2026-07-19T23:00:00.123Z").put("summary","omit")
            .put("url",i==0 ? "http://example.org" : "https://example.org/"+(i/2)));
        List<Item> items = parse(Feed.NEWS,new JSONObject().put("results",articles).toString());
        assertEquals(10,items.size());
        assertEquals(160,items.get(0).title.length());
        assertTrue(items.get(0).credit.contains("Publisher"));
    }

    @Test(expected=JSONException.class) public void emptyFeedCannotReplaceCache() throws Exception {
        parse(Feed.NEWS,"{results:[]}");
    }

    @Test public void imageRightsAndMediaFallback() throws Exception {
        String url = "https://apod.nasa.gov/apod/image/2612/star.jpg";
        JSONObject data = new JSONObject().put("date","2026-12-21").put("title","Stars")
                .put("url",url).put("media_type","image");
        assertEquals(url,parse(Feed.APOD,data.toString()).get(0).image);
        for (String type : Arrays.asList("video","unknown"))
            assertNull(parse(Feed.APOD,data.put("media_type",type).toString()).get(0).image);
        data.put("media_type","image").put("copyright","Artist");
        Item entry = parse(Feed.APOD,data.toString()).get(0);
        assertNull(entry.image);
        assertTrue(entry.credit.contains("Artist"));
        data.remove("copyright");
        assertNull(parse(Feed.APOD,data.put("url","https://example.org/apod/image/a").toString()).get(0).image);
    }

    @Test public void sampleBounds() {
        assertEquals(0,sample(-1,100));
        assertEquals(0,sample(100000,200));
        assertEquals(1,sample(800,480));
        assertEquals(2,sample(801,480));
        assertEquals(16,sample(8000,6000));
    }
}
