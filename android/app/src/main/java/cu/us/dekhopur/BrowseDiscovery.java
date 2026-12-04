package cu.us.dekhopur;

import android.content.res.AssetManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static cu.us.dekhopur.CatalogueRules.anime;
import static cu.us.dekhopur.CatalogueRules.title;
import static cu.us.dekhopur.CatalogueRules.year;

final class BrowseDiscovery {
    private static final int[] COLORS = {0xffa83243, 0xff81426b, 0xff503866, 0xffb17b39,
            0xff316e6b, 0xff315f91, 0xff653a38, 0xff484d76};
    private static final List<String> PICKS = Arrays.asList("Solo Leveling", "Avengers: Endgame", "Dhurandhar",
            "One Piece", "Demon Slayer: Kimetsu no Yaiba", "Interstellar", "JUJUTSU KAISEN",
            "The Dark Knight", "Naruto Shippūden", "Dune: Part Two");
    private final List<Group> genres = new ArrayList<>();
    private final List<Group> anime = new ArrayList<>();
    private final List<Group> languages = new ArrayList<>();
    private final List<Group> years = new ArrayList<>();
    private final Map<String, List<Group>> aliases = new HashMap<>();

    BrowseDiscovery(AssetManager assets) {
        try (InputStream input = assets.open("browse_collections.json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int size;
            while ((size = input.read(buffer)) != -1) bytes.write(buffer, 0, size);
            JSONObject config = new JSONObject(bytes.toString("UTF-8"));
            for (JSONObject record : Json.rows(config.optJSONArray("collections"))) {
                boolean animeOnly = record.optBoolean("anime");
                List<Group> target = animeOnly ? anime : genres;
                Group group = new Group("collection-" + Json.str(record, "id"), Json.str(record, "label"),
                        COLORS[(target.size() + (animeOnly ? 2 : 0)) % COLORS.length], animeOnly);
                target.add(group);
                var titles = record.optJSONArray("titles");
                for (int i = 0; titles != null && i < titles.length(); i++) {
                    String name = titles.optString(i).toLowerCase(Locale.ROOT);
                    aliases.computeIfAbsent(name, ignored -> new ArrayList<>()).add(group);
                }
            }
            for (JSONObject language : Json.rows(config.optJSONArray("languages"))) {
                languages.add(new Group("lang-" + Json.str(language, "id"), Json.str(language, "label"),
                        COLORS[languages.size() % COLORS.length], false));
            }
        } catch (Exception ignored) {
            // The main Browse categories are available independently of discovery.
        }
        for (String[] era : new String[][]{{"2026", "2026"}, {"2025", "2025"}, {"2024", "2024"},
                {"2020s", "2020–2023"}, {"2010s", "2010–2019"}, {"classics", "Before 2010"}}) {
            years.add(new Group("year-" + era[0], era[1], COLORS[(years.size() + 3) % COLORS.length], false));
        }
    }

    List<Section> build(List<JSONObject> rows) {
        Map<String, Tile> tiles = new LinkedHashMap<>();
        Set<String> favourites = new HashSet<>();
        Set<Group> found = new HashSet<>();
        for (JSONObject row : rows) {
            found.clear();
            findCollections(row, found);
            for (Group group : found) collect(tiles, group, row);
            String language = "lang-" + Json.str(row, "original_language");
            String era = era(row);
            for (Group group : languages) if (group.id.equals(language)) collect(tiles, group, row);
            for (Group group : years) if (group.id.equals(era)) collect(tiles, group, row);
            if (PICKS.contains(title(row))) favourites.add(title(row));
        }
        return Arrays.asList(
                new Section("Explore by genre", "Handpicked collections for every mood",
                        availableTiles(tiles, genres), Collections.emptyList()),
                new Section("Popular picks", "Jump straight to a fan favourite", Collections.emptyList(),
                        PICKS.stream().filter(favourites::contains).collect(java.util.stream.Collectors.toList())),
                new Section("Anime collections", "Find your next anime obsession",
                        availableTiles(tiles, anime), Collections.emptyList()),
                new Section("Browse by language", "Original language, where recorded",
                        availableTiles(tiles, languages), Collections.emptyList()),
                new Section("Browse by release year", "Explore eras with known release dates",
                        availableTiles(tiles, years), Collections.emptyList()));
    }

    boolean matches(JSONObject row, String filter, Set<Group> found) {
        if (filter.startsWith("lang-")) return filter.substring(5).equals(Json.str(row, "original_language"));
        if (filter.startsWith("year-")) return filter.equals(era(row));
        if (!filter.startsWith("collection-")) return true;
        found.clear();
        findCollections(row, found);
        return found.stream().anyMatch(group -> group.id.equals(filter));
    }

    private void findCollections(JSONObject row, Set<Group> found) {
        String title = title(row).toLowerCase(Locale.ROOT);
        addAliases(row, found, title);
        for (int i = 5; i < title.length(); i++) {
            char value = title.charAt(i);
            if (value == ' ' || value == ':') addAliases(row, found, title.substring(0, i));
        }
    }

    private void addAliases(JSONObject row, Set<Group> found, String name) {
        List<Group> groups = aliases.get(name);
        if (groups == null) return;
        for (Group group : groups) if (!group.animeOnly || anime(row)) found.add(group);
    }

    private static String era(JSONObject row) {
        String year = year(row);
        if (year.isEmpty() || year.compareTo("0001") < 0) return "";
        if (year.compareTo("2010") < 0) return "year-classics";
        if (year.compareTo("2020") < 0) return "year-2010s";
        if (year.compareTo("2024") < 0) return "year-2020s";
        return "year-" + year;
    }

    private static void collect(Map<String, Tile> tiles, Group group, JSONObject row) {
        Tile tile = tiles.computeIfAbsent(group.id, key -> new Tile(group));
        tile.count++;
        if (tile.art == null && !Json.str(row, "poster_url").isEmpty()) tile.art = row;
    }

    private static List<Tile> availableTiles(Map<String, Tile> tiles, List<Group> groups) {
        List<Tile> result = new ArrayList<>();
        for (Group group : groups) if (tiles.containsKey(group.id)) result.add(tiles.get(group.id));
        return result;
    }

    record Group(String id, String label, int color, boolean animeOnly) {}
    record Section(String name, String description, List<Tile> tiles, List<String> picks) {}

    static final class Tile {
        final Group group;
        JSONObject art;
        int count;

        Tile(Group group) { this.group = group; }
    }
}
