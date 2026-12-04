package cu.us.dekhopur;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class PlaybackProgress {
    private static final long EXPIRY = 30L * 24 * 60 * 60 * 1000;

    private PlaybackProgress() {}

    static String scope(JSONObject me) {
        return "resume:" + Json.str(me, "username") + "/" + Json.first(Json.str(me, "profile_id"), "main");
    }

    static List<JSONObject> history(MainActivity app) throws Exception {
        String scope = scope(app.identity);
        List<JSONObject> local = read(app, scope);
        try {
            return merge(Json.rows(app.api.get("home-continue")), local);
        } catch (Exception error) {
            if (!local.isEmpty()) return merge(java.util.Collections.emptyList(), local);
            throw error;
        }
    }

    static List<JSONObject> merge(List<JSONObject> remote, List<JSONObject> local) {
        Map<String, JSONObject> byTitle = new LinkedHashMap<>();
        for (List<JSONObject> group : java.util.Arrays.asList(remote, local)) {
            for (JSONObject row : group) {
                String id = CatalogueRules.id(row);
                if (id.isEmpty() || row.optLong("updated_at") < System.currentTimeMillis() - EXPIRY) continue;
                JSONObject last = byTitle.get(id);
                if (last != null && last.optLong("updated_at") > row.optLong("updated_at")) continue;
                if (last != null && Json.str(row, "poster_url").isEmpty() && !Json.str(last, "poster_url").isEmpty()) {
                    try { row.put("poster_url", Json.str(last, "poster_url")); }
                    catch (org.json.JSONException ignored) {}
                }
                byTitle.put(id, row);
            }
        }
        List<JSONObject> result = new ArrayList<>(byTitle.values());
        result.sort(Comparator.comparingLong((JSONObject row) -> row.optLong("updated_at")).reversed());
        return result.subList(0, Math.min(40, result.size()));
    }

    static void remember(MainActivity app, String scope, JSONObject title, JSONObject episode,
                         int seconds, String mode, boolean opened, boolean sync) {
        JSONObject row = Json.object("id", CatalogueRules.id(title), "title", CatalogueRules.title(title),
                "poster_url", Json.str(title, "poster_url"), "season", episode.optInt("season"),
                "episode", episode.optInt("episode"), "seconds", seconds, "mode", mode,
                "opened", opened, "updated_at", System.currentTimeMillis());
        List<JSONObject> rows = merge(read(app, scope), java.util.Collections.singletonList(row));
        app.prefs.edit().putString(scope, new JSONArray(rows).toString()).apply();
        if (!sync || !scope.equals(scope(app.identity))) return;
        app.background(() -> {
            // A queued playback update must never write to a newly selected profile.
            if (!scope.equals(scope(app.identity))) return null;
            JSONObject payload = Json.object("id", CatalogueRules.id(title), "title", CatalogueRules.title(title),
                    "season", episode.optInt("season"), "episode", episode.optInt("episode"),
                    "seconds", seconds, "mode", mode, "episodeOpen", opened);
            return app.api.post("resume-sync", payload);
        });
    }

    static int position(MainActivity app, String scope, String id, int season, int episode) {
        for (JSONObject row : read(app, scope)) {
            if (CatalogueRules.id(row).equals(id) && row.optInt("season") == season && row.optInt("episode") == episode) {
                return row.optInt("seconds");
            }
        }
        return 0;
    }

    static List<JSONObject> read(MainActivity app, String scope) {
        try { return Json.rows(new JSONArray(app.prefs.getString(scope, "[]"))); }
        catch (org.json.JSONException ignored) { return java.util.Collections.emptyList(); }
    }

    static String label(JSONObject row) {
        int seconds = Math.max(0, row.optInt("seconds"));
        if (seconds == 0) return row.optInt("season") > 0
                ? "S" + row.optInt("season") + " · E" + row.optInt("episode") + " · Last opened" : "Last opened";
        String time = seconds >= 3600
                ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        return row.optInt("season") > 0 ? "S" + row.optInt("season") + " E" + row.optInt("episode") + "  •  " + time : time;
    }
}
