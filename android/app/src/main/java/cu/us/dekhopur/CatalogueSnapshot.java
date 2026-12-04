package cu.us.dekhopur;

import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static cu.us.dekhopur.CatalogueRules.*;

final class CatalogueSnapshot {
    static final long FRESH_MILLIS = 10 * 60_000L;
    private static final long MAX_AGE_MILLIS = 48 * 60 * 60_000L;
    private static final int MAX_CACHE_BYTES = 6 * 1024 * 1024;
    private static final int RAIL_LIMIT = 18;
    private static final String[] COLLECTIONS = {
            "Marvel", "Movies", "Anime", "Indian movies", "Hollywood", "DC", "Series", "Hindi anime"
    };
    private static final Pattern POPULAR_MOVIES = Pattern.compile(
            "Avengers.*|Spider-Man.*|The Dark Knight.*|Interstellar|Inception|K.G.F.*|RRR|Deadpool.*|Dune.*|Pathaan|Jawan|Avatar.*|Captain Marvel|Iron Man.*|Thor.*",
            Pattern.CASE_INSENSITIVE);
    // Compact browsing metadata only. Playback sources and session credentials stay out of this cache.
    private static final String[] CACHE_FIELDS = {
            "id", "title", "poster_url", "kind", "episode_count", "is_anime", "original_language",
            "origin_country", "release_date", "created_at", "synonyms"
    };

    final long savedAt;
    final List<JSONObject> rows;
    final Map<String, JSONObject> byId = new HashMap<>();
    final Map<JSONObject, String> normalizedTitles = new IdentityHashMap<>();
    final List<String> years;
    final List<JSONObject> recent;
    final List<JSONObject> browseRecent = new ArrayList<>(30);
    private final Set<String> browseRecentIds = new HashSet<>();
    final List<JSONObject> popular = new ArrayList<>();
    final int presentation;
    private final Map<String, List<JSONObject>> rails = new HashMap<>();
    private final Map<String, Integer> counts = new HashMap<>();

    CatalogueSnapshot(List<JSONObject> rows, long savedAt) {
        this.rows = rows;
        this.savedAt = savedAt;
        for (String type : COLLECTIONS) rails.put(type, new ArrayList<>(RAIL_LIMIT));
        for (String[] genre : GENRES) rails.put(genre[0], new ArrayList<>(RAIL_LIMIT));
        TreeSet<String> collectedYears = new TreeSet<>(Collections.reverseOrder());
        int displayHash = 1;
        for (JSONObject row : rows) {
            byId.put(id(row), row);
            String title = title(row);
            normalizedTitles.put(row, normalized(title));
            String year = year(row);
            if (!year.isEmpty()) collectedYears.add(year);
            for (String field : CACHE_FIELDS) displayHash = 31 * displayHash + Json.str(row, field).hashCode();
            for (String[] genre : GENRES) {
                List<JSONObject> rail = rails.get(genre[0]);
                if (rail.size() < RAIL_LIMIT && genre(row, genre[0])) rail.add(row);
            }
            for (String key : COLLECTIONS) {
                List<JSONObject> rail = rails.get(key);
                if (category(row, key)) {
                    if (rail.size() < RAIL_LIMIT) rail.add(row);
                    counts.merge(key, 1, Integer::sum);
                }
            }
            if (popular.size() < 10 && POPULAR_MOVIES.matcher(title).matches() && movie(row)) popular.add(row);
        }
        presentation = displayHash;
        years = new ArrayList<>(collectedYears);
        List<JSONObject> created = new ArrayList<>(rows);
        created.sort(Comparator.comparingLong((JSONObject row) -> row.optLong("created_at")).reversed());
        recent = new ArrayList<>(created.subList(0, Math.min(RAIL_LIMIT, created.size())));
        for (JSONObject row : created) {
            if (browseRecent.size() == 30 || row.optLong("created_at") <= 0) break;
            if (!movie(row)) continue;
            browseRecent.add(row);
            browseRecentIds.add(id(row));
        }
    }

    List<JSONObject> rail(String name) { return rails.getOrDefault(name, Collections.emptyList()); }

    int count(String name) { return counts.getOrDefault(name, 0); }

    boolean isBrowseRecent(JSONObject row) { return browseRecentIds.contains(id(row)); }

    boolean fresh() {
        long age = System.currentTimeMillis() - savedAt;
        return age >= 0 && age < FRESH_MILLIS;
    }

    static CatalogueSnapshot read(File directory, String account) {
        AtomicFile file = file(directory, account);
        if (file.getBaseFile().length() > MAX_CACHE_BYTES) return null;
        try {
            JSONObject stored = new JSONObject(new String(file.readFully(), StandardCharsets.UTF_8));
            long savedAt = stored.optLong("saved_at");
            long age = System.currentTimeMillis() - savedAt;
            JSONArray rows = stored.optJSONArray("rows");
            if (age < 0 || age > MAX_AGE_MILLIS || rows == null) return null;
            return new CatalogueSnapshot(Json.rows(rows), savedAt);
        } catch (Exception unavailable) {
            return null;
        }
    }

    void write(File directory, String account) {
        AtomicFile file = file(directory, account);
        FileOutputStream output = null;
        try {
            JSONArray data = new JSONArray();
            for (JSONObject row : rows) {
                JSONObject metadata = new JSONObject();
                for (String field : CACHE_FIELDS) if (!row.isNull(field)) metadata.put(field, row.opt(field));
                data.put(metadata);
            }
            byte[] bytes = Json.object("saved_at", savedAt, "rows", data).toString().getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_CACHE_BYTES) return;
            output = file.startWrite();
            output.write(bytes);
            file.finishWrite(output);
        } catch (Exception unavailable) {
            if (output != null) file.failWrite(output);
        }
    }

    private static AtomicFile file(File directory, String account) {
        UUID key = UUID.nameUUIDFromBytes(account.getBytes(StandardCharsets.UTF_8));
        return new AtomicFile(new File(directory, "catalogue-" + key + ".json"));
    }
}
