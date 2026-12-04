package cu.us.dekhopur;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class CatalogueRules {
    private static final Pattern SERIES_KIND = Pattern.compile("tv|series|ona|ova", Pattern.CASE_INSENSITIVE);
    private static final Pattern INDIAN_LANGUAGE = Pattern.compile("hi|ta|te|ml|kn|bn|pa|mr|gu|or");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WORD_BREAK = Pattern.compile("[^\\p{L}\\p{N}]+");
    static final Pattern MARVEL = Pattern.compile("iron man|marvel|avengers|thor|captain america|guardians of the galaxy|ant.man|doctor strange|black panther|black widow|shang.chi|eternals|spider.man|x.men|deadpool|logan|wolverine|venom|blade|fantastic four|daredevil|punisher|thunderbolts|loki|wandavision|moon knight|hawkeye|agatha all along", Pattern.CASE_INSENSITIVE);
    static final Pattern DC = Pattern.compile("batman|superman|justice league|shazam|aquaman|wonder woman|suicide squad|joker|the dark knight|blue beetle|black adam|the flash|green lantern", Pattern.CASE_INSENSITIVE);
    static final String[][] GENRES = {
            {"Action", "War|Animal|Uri|Drishyam|Don|Gadar|Fighter|Tiger|Singham|Dabangg|Agneepath|Raazi|Article 15|A Wednesday|Sooryavanshi"},
            {"Romance", "Rockstar|Jab We Met|Yeh Jawaani|Aashiqui|Kabir Singh|Raanjhanaa|Barfi|Devdas|Dilwale|Dear Zindagi|Ae Dil|Ram-Leela|Kapoor|Queen"},
            {"Comedy", "Hera Pheri|Munna Bhai|Welcome|Housefull|Golmaal|Dream Girl|Good Newwz|Badhaai|Chennai Express|Stree|Bhool Bhulaiyaa|Hindi Medium"},
            {"Horror", "Stree|Bhool Bhulaiyaa|Conjuring|Insidious|Annabelle|The Nun|Evil Dead|Paranormal|Bhoot|Raaz|Halloween|Hereditary|Midsommar"}
    };
    private static final Pattern[] GENRE_PATTERNS = java.util.Arrays.stream(GENRES)
            .map(value -> Pattern.compile(value[1], Pattern.CASE_INSENSITIVE)).toArray(Pattern[]::new);

    private CatalogueRules() {}

    static String title(JSONObject row) { return Json.str(row, "title"); }
    static String id(JSONObject row) { return Json.str(row, "id"); }

    static boolean episodic(JSONObject row) {
        return id(row).startsWith("tmdb-tv-") || row.optInt("episode_count") > 0
                || SERIES_KIND.matcher(Json.str(row, "kind")).matches();
    }

    static boolean movie(JSONObject row) {
        String key = id(row);
        return key.startsWith("yt-movie-") || key.startsWith("tmdb-movie-") || Json.str(row, "kind").equalsIgnoreCase("movie")
                || !episodic(row) && !anime(row);
    }

    static boolean anime(JSONObject row) {
        String id = id(row);
        String language = Json.str(row, "original_language");
        if (id.startsWith("mal-anime-")) return true;
        if (id.contains("-movie-") && !language.equals("zh") && !row.optBoolean("is_anime")) return false;
        if (MARVEL.matcher(title(row)).find()) return false;
        return row.optBoolean("is_anime") || (id.startsWith("tmdb-") || id.startsWith("popular-") || id.startsWith("review-anime-"))
                && (language.equals("zh") || language.equals("ja") || language.isEmpty());
    }

    static boolean indian(JSONObject row) {
        String lang = Json.str(row, "original_language");
        return id(row).startsWith("yt-movie-bw-") || INDIAN_LANGUAGE.matcher(lang).matches()
                || Json.str(row, "origin_country").contains("IN");
    }

    static String year(JSONObject row) {
        String date = Json.str(row, "release_date");
        return date.length() >= 4 ? date.substring(0, 4) : "";
    }

    static boolean category(JSONObject row, String category) {
        return switch (category) {
            case "Movies" -> movie(row);
            case "Series" -> episodic(row) && !anime(row);
            case "Anime" -> anime(row);
            case "Hindi anime" -> anime(row) && (id(row).equals("tmdb-tv-60572")
                    || title(row).toLowerCase(Locale.ROOT).contains("pokémon journeys")
                    || "hi".equals(Json.str(row, "original_language")));
            case "Indian movies" -> movie(row) && indian(row);
            case "Hollywood" -> movie(row) && !indian(row) && "en".equals(Json.str(row, "original_language"));
            case "Marvel" -> MARVEL.matcher(title(row)).find();
            case "DC" -> DC.matcher(title(row)).find();
            case "Donghua" -> anime(row) && "zh".equals(Json.str(row, "original_language"));
            default -> true;
        };
    }

    static boolean genre(JSONObject row, String genre) {
        for (int i = 0; i < GENRES.length; i++) {
            if (GENRES[i][0].equals(genre)) return GENRE_PATTERNS[i].matcher(title(row)).find();
        }
        return true;
    }

    static String normalized(String value) {
        String decomposed = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFKD);
        return WORD_BREAK.matcher(MARKS.matcher(decomposed).replaceAll("")).replaceAll(" ").trim();
    }

    static int score(JSONObject row, String query) {
        if (query.isEmpty()) return 0;
        return score(row, normalized(title(row)), query);
    }

    static int score(JSONObject row, String normalizedTitle, String query) {
        if (query.isEmpty()) return 0;
        int score = score(normalizedTitle, query);
        JSONArray aliases = row.optJSONArray("synonyms");
        if (aliases != null) for (int i = 0; i < aliases.length(); i++) {
            score = Math.min(score, score(normalized(aliases.optString(i)), query) + 2);
        }
        return score;
    }

    private static int score(String text, String query) {
        if (text.equals(query)) return 0;
        if (text.startsWith(query)) return 1;
        if (text.contains(" " + query)) return 2;
        if (text.contains(query)) return 3;
        for (String word : query.split(" ")) if (!text.contains(word)) return 10_000;
        return 4;
    }
}
