package com.apogee.dashboard.core.domain;

import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Small offline calendar and projections of publisher metadata. */
public final class Discovery {
    private Discovery() {}

    public enum Feed {
        NEWS("https://api.spaceflightnewsapi.net/v4/articles/?limit=20", 3600000L),
        APOD("https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY", 86400000L);
        public final String url;
        public final long interval;
        Feed(String url, long interval) {
            this.url = url;
            this.interval = interval;
        }
    }

    public static final class Item {
        public final String title, credit, link, image;
        Item(String title, String credit, String link, String image) {
            this.title = title;
            this.credit = credit;
            this.link = link;
            this.image = image;
        }
    }

    public static List<Item> fromCache(Feed feed,JSONArray rows,boolean images) throws JSONException {
        if (rows.length()>(feed==Feed.APOD ? 1 : 20)) throw new JSONException("Unbounded cache");
        List<Item> result = new ArrayList<>();
        for (int i=0;i<rows.length();i++) {
            JSONArray row = rows.getJSONArray(i);
            if (row.length()!=4 || !(row.opt(0) instanceof String) || !(row.opt(1) instanceof String)
                    || !(row.opt(2) instanceof String) || !Webcast.allowed(true,row.getString(2)))
                throw new JSONException("Malformed cached item");
            String url = row.optString(3,"");
            result.add(new Item(row.getString(0),row.getString(1),row.getString(2),
                    feed==Feed.APOD && images && nasaImage(url) ? url : null));
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean nasaImage(String url) {
        if (!Webcast.allowed(true,url)) return false;
        URI uri = URI.create(url);
        return "apod.nasa.gov".equalsIgnoreCase(uri.getHost()) && uri.getPort()==-1
                && uri.getRawQuery()==null && uri.getRawFragment()==null
                && uri.getRawPath().matches("/apod/image/[0-9]{4}/[A-Za-z0-9_.-]+[.](?i:jpg|jpeg|png)");
    }

    public static Item today(long utc) {
        return events(utc).get(0);
    }

    public static List<Item> events(long utc) {
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd", Locale.UK);
        fmt.setTimeZone(TimeZone.getTimeZone("Europe/London"));
        String day = fmt.format(new Date(utc));
        List<Item> rows = new ArrayList<>();
        Item primary = highlight(day);
        if (primary!=null) rows.add(primary);
        ShuttleCalendar.append(day,rows);
        if (rows.isEmpty()) rows.add(new Item("No event in the offline collection for this date.",
                "London · MM-DD " + day,null,null));
        return rows;
    }

    private static Item highlight(String day) {
        String eight = "https://www.nasa.gov/mission/apollo-8/";
        String eleven = "https://www.nasa.gov/mission/apollo-11/";
        switch (day) {
            case "07-16": return new Item("1969 · Apollo 11 lifted off for the Moon.", "NASA · Apollo 11", eleven, null);
            case "07-20": return new Item("1969 · Eagle landed in the Sea of Tranquility.", "NASA · Apollo 11", eleven, null);
            case "07-24": return new Item("1969 · Apollo 11 returned to Earth.", "NASA · Apollo 11", eleven, null);
            case "12-21": return new Item("1968 · Apollo 8 began its journey to lunar orbit.", "NASA · Apollo 8", eight, null);
            case "12-27": return new Item("1968 · Apollo 8 splashed down in the Pacific.", "NASA · Apollo 8", eight, null);
            case "12-25": return new Item("2021 · An Ariane 5 carried Webb into space from French Guiana.",
                    "NASA · Webb", "https://science.nasa.gov/mission/webb/", null);
            default: return null;
        }
    }

    private static String field(JSONObject source, String key, int limit) {
        Object value = source.opt(key);
        if (!(value instanceof String)) return "";
        String s = ((String)value).trim();
        return s.length() <= limit ? s : s.substring(0,limit-1) + "…";
    }

    public static List<Item> parse(Feed feed, String body) throws JSONException {
        JSONObject root = new JSONObject(body);
        List<Item> rows = new ArrayList<>();
        if (feed == Feed.NEWS) {
            JSONArray articles = root.getJSONArray("results");
            Set<String> seen = new HashSet<>();
            for (int i=0;i<Math.min(20,articles.length());i++) {
                JSONObject a = articles.optJSONObject(i);
                if (a == null) continue;
                String title = field(a,"title",160), site = field(a,"news_site",80);
                String link = a.optString("url","");
                Long time = Iso8601Parser.parseUtcMillis(a.optString("published_at",""));
                if (title.isEmpty() || site.isEmpty() || time == null
                        || !Webcast.allowed(true,link) || !seen.add(link)) continue;
                rows.add(new Item(title,site+" · "+TimeFormatter.formatUtcDateTime(time),link,null));
            }
        } else {
            String date = root.getString("date");
            String title = field(root,"title",160);
            if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || title.isEmpty()
                    || Iso8601Parser.parseUtcMillis(date+"T00:00:00Z")==null) throw new JSONException("Invalid APOD");
            String type = field(root,"media_type",20);
            String url = root.optString("url","");
            String image = null;
            boolean restricted = root.has("copyright");
            if ("image".equals(type) && !restricted && nasaImage(url)) image = url;
            String mode = "video".equals(type) ? "Video" : "image".equals(type) ? "Image" : "Other media";
            String credit = "NASA APOD · "+date+" · "+mode;
            if (restricted) credit += " · Copyright "+field(root,"copyright",180);
            rows.add(new Item(title+"\n"+field(root,"explanation",480),credit,
                    "https://apod.nasa.gov/apod/ap"+date.substring(2).replace("-","")+".html",image));
        }
        if (rows.isEmpty()) throw new JSONException("No usable entries");
        return rows;
    }

    public static int sample(int width, int height) {
        if (width<=0 || height<=0 || width>32768 || height>32768) return 0;
        int scale = 1;
        while (width>800*scale || height>480*scale) scale *= 2;
        return scale;
    }
}
