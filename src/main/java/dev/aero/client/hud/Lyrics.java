package dev.aero.client.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Synced lyrics of the playing song from lrclib.net (free, no account); only the artist, title and length are sent. */
public final class Lyrics {
    public record Line(long at, String text) {}

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");

    private static String current = "";
    private static volatile List<Line> lines = List.of();

    private Lyrics() {}

    /** The lines of this track; empty while loading and when nobody has synced it. */
    public static List<Line> of(MediaSession.Track t) {
        if (!t.id().equals(current)) {
            String id = t.id();
            current = id;
            lines = List.of();
            Thread th = new Thread(() -> {
                List<Line> found = List.of();
                try {
                    found = load(t);
                } catch (Exception ignored) { // offline: no lyrics
                }
                if (id.equals(current)) {
                    lines = found;
                }
            }, "aero-lyrics");
            th.setDaemon(true);
            th.start();
        }
        return lines;
    }

    private static List<Line> load(MediaSession.Track t) throws Exception {
        String artist = t.artist().replaceFirst("(?i)( - topic|vevo)$", "").trim();
        String title = t.title().replaceAll("(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyric|visuali[sz]er|remaster|hd|4k)[^)\\]]*[)\\]]", "").trim();
        List<Line> found = search(artist, title, t.duration());
        int dash = title.indexOf(" - ");
        if (found.isEmpty() && dash > 0) { // videos: "Artist - Title", uploaded by somebody else
            found = search(title.substring(0, dash).trim(), title.substring(dash + 3).trim(), t.duration());
        }
        return found;
    }

    private static List<Line> search(String artist, String title, long duration) throws Exception {
        String url = "https://lrclib.net/api/search?track_name=" + enc(title) + (artist.isEmpty() ? "" : "&artist_name=" + enc(artist));
        HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                .header("User-Agent", "AeroClient").GET().build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) {
            return List.of();
        }
        JsonArray all = JsonParser.parseString(r.body()).getAsJsonArray();
        String best = null;
        double bestOff = Double.MAX_VALUE;
        for (JsonElement e : all) { // the version whose length fits best, others would run out of sync
            JsonObject o = e.getAsJsonObject();
            JsonElement synced = o.get("syncedLyrics");
            if (synced == null || synced.isJsonNull() || synced.getAsString().isBlank()) {
                continue;
            }
            JsonElement d = o.get("duration");
            double off = duration <= 0 || d == null || d.isJsonNull() ? 0 : Math.abs(d.getAsDouble() - duration / 1000.0);
            if (off < bestOff) {
                bestOff = off;
                best = synced.getAsString();
            }
        }
        return best == null || bestOff > 15 ? List.of() : parse(best);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** LRC: one or more [mm:ss.xx] stamps in front of each line. */
    public static List<Line> parse(String lrc) {
        List<Line> out = new ArrayList<>();
        for (String raw : lrc.split("\n")) {
            Matcher m = STAMP.matcher(raw);
            List<Long> at = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                String f = m.group(3);
                long ms = f == null ? 0 : Math.round(Double.parseDouble("0." + f) * 1000);
                at.add(Long.parseLong(m.group(1)) * 60_000 + Long.parseLong(m.group(2)) * 1000 + ms);
                end = m.end();
            }
            for (long a : at) {
                out.add(new Line(a, raw.substring(end).trim()));
            }
        }
        out.sort(java.util.Comparator.comparingLong(Line::at));
        return out;
    }

    /** Index of the line being sung at this time, -1 before the first one. */
    public static int indexAt(List<Line> l, long ms) {
        int i = -1;
        while (i + 1 < l.size() && l.get(i + 1).at() <= ms) {
            i++;
        }
        return i;
    }
}
