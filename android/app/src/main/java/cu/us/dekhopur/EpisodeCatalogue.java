package cu.us.dekhopur;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class EpisodeCatalogue {
    final Map<Integer, String> seasons = new TreeMap<>();
    private final DekhopurApi api;
    private final String titleId;
    private final List<JSONObject> published;

    private EpisodeCatalogue(DekhopurApi api, String titleId, List<JSONObject> published, JSONObject metadata) {
        this.api = api;
        this.titleId = titleId;
        this.published = published;
        for (JSONObject season : Json.rows(metadata.optJSONArray("seasons"))) {
            int number = season.optInt("number");
            if (number > 0) seasons.put(number, Json.first(Json.str(season, "name"), "Season " + number));
        }
        for (JSONObject episode : published) {
            int number = episode.optInt("season");
            if (number > 0) seasons.putIfAbsent(number, "Season " + number);
        }
    }

    static EpisodeCatalogue load(DekhopurApi api, String id) throws IOException {
        List<JSONObject> episodes = Collections.emptyList();
        IOException publishedError = null;
        try {
            episodes = Json.rows(api.get("episodes", "id", id));
        } catch (IOException error) {
            if (error instanceof DekhopurApi.Failure && ((DekhopurApi.Failure) error).status == 401) throw error;
            publishedError = error;
        }
        JSONObject metadata = new JSONObject();
        try {
            metadata = Json.asObject(api.get("anime-metadata", "id", id));
        } catch (IOException error) {
            if (episodes.isEmpty() || error instanceof DekhopurApi.Failure
                    && ((DekhopurApi.Failure) error).status == 401) throw error;
        }
        if (publishedError != null && episodes.isEmpty() && !metadata.has("seasons")) throw publishedError;
        return new EpisodeCatalogue(api, id, episodes, metadata);
    }

    List<JSONObject> episodes(int season) throws IOException {
        Map<Integer, JSONObject> combined = new TreeMap<>();
        IOException loadError = null;
        try {
            for (JSONObject episode : Json.rows(api.get("anime-season", "id", titleId, "season", String.valueOf(season)))) {
                combined.put(episode.optInt("episode"), episode);
            }
        } catch (IOException error) {
            if (error instanceof DekhopurApi.Failure && ((DekhopurApi.Failure) error).status == 401) throw error;
            loadError = error;
        }
        for (JSONObject episode : published) {
            if (episode.optInt("season") != season) continue;
            int number = episode.optInt("episode");
            JSONObject row = merge(combined.get(number), episode);
            if (!MediaLinks.videoMime(Json.str(episode, "video_url")).isEmpty()) {
                try { row.put("embed", false); }
                catch (org.json.JSONException ignored) {}
            }
            combined.put(number, row);
        }
        if (combined.isEmpty() && loadError != null) throw loadError;
        List<JSONObject> result = new ArrayList<>(combined.values());
        result.sort(Comparator.comparingInt(row -> row.optInt("episode")));
        return result;
    }

    static JSONObject merge(JSONObject first, JSONObject second) {
        JSONObject result = new JSONObject();
        for (JSONObject source : new JSONObject[]{first, second}) {
            if (source == null) continue;
            Iterator<String> keys = source.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!source.isNull(key)) {
                    try { result.put(key, source.opt(key)); }
                    catch (org.json.JSONException ignored) {}
                }
            }
        }
        return result;
    }

    static String label(JSONObject episode) {
        int number = episode.optInt("episode");
        String name = Json.str(episode, "name");
        return name.isEmpty() ? "Episode " + number : "Episode " + number + " · " + name;
    }
}
