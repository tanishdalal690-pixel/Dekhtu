package cu.us.dekhopur;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class NativeContractsTest {
    @Test public void familyProfileTilesUseThemeAccentWhenTheApiOmitsIt() throws Exception {
        JSONObject response = new JSONObject("{\"profiles\":[{\"id\":\"main\",\"name\":\"Viewer\",\"avatar\":\"🎬\"}]}");
        JSONObject profile = Json.rows(response.optJSONArray("profiles")).get(0);
        int defaultAccent = 0xffa72659;
        int doomAccent = 0xff34573e;
        assertEquals(defaultAccent, AccountScreens.color(Json.str(profile, "accent"), defaultAccent));
        assertEquals(doomAccent, AccountScreens.color(Json.str(Json.object("name", "+"), "accent"), doomAccent));
        assertEquals(defaultAccent, AccountScreens.color(null, defaultAccent));
        assertEquals(defaultAccent, AccountScreens.color("#broken", defaultAccent));
        assertEquals(0xff34ab5f, AccountScreens.color("#34aB5F", defaultAccent));
    }

    @Test public void distinguishesCatalogueMoviesSeriesAnimeAndHindiFeed() {
        JSONObject anime = Json.object("id", "tmdb-tv-60572", "title", "Pokémon", "original_language", "ja");
        JSONObject series = Json.object("id", "tmdb-tv-1", "title", "Series", "original_language", "en");
        JSONObject movie = Json.object("id", "yt-movie-bw-2", "title", "Hindi movie", "original_language", "hi");
        assertTrue(CatalogueRules.category(anime, "Anime"));
        assertTrue(CatalogueRules.category(anime, "Hindi anime"));
        assertFalse(CatalogueRules.category(anime, "Series"));
        assertTrue(CatalogueRules.category(series, "Series"));
        assertTrue(CatalogueRules.category(movie, "Indian movies"));
        assertFalse(CatalogueRules.category(movie, "Hindi anime"));
    }

    @Test public void searchNormalizesAccentsAndMatchesMetadataAliases() {
        JSONObject title = Json.object("title", "Pokémon", "synonyms", new JSONArray(Arrays.asList("Pocket Monsters")));
        assertEquals("pokemon", CatalogueRules.normalized("POKÉMON"));
        assertEquals(0, CatalogueRules.score(title, "pokemon"));
        assertTrue(CatalogueRules.score(title, "pocket monsters") < 10_000);
        assertTrue(CatalogueRules.score(title, "one piece") >= 10_000);
    }

    @Test public void rejectsEmbedsAndInsecureOrCredentialedStreamUrls() {
        assertEquals("application/x-mpegURL", MediaLinks.videoMime("https://cdn.example/master.m3u8?session=test"));
        assertEquals("application/dash+xml", MediaLinks.videoMime("https://cdn.example/manifest.mpd"));
        assertEquals("video/mp4", MediaLinks.videoMime("https://cdn.example/movie.MP4"));
        assertEquals("", MediaLinks.videoMime("https://provider.example/embed?id=movie.mp4"));
        assertEquals("", MediaLinks.videoMime("http://cdn.example/movie.mp4"));
        assertEquals("", MediaLinks.videoMime("https://name:pass@cdn.example/movie.mp4"));
        assertEquals("", MediaLinks.videoMime("https://name@cdn.example/movie.mp4"));
        assertEquals("text/vtt", MediaLinks.subtitleMime("https://cdn.example/en.vtt", ""));
    }

    @Test public void officialYouTubeLinksMustMatchAnExactProviderHostAndId() {
        assertEquals("aBCDEF12345", MediaLinks.youtubeId("https://www.youtube.com/watch?v=aBCDEF12345"));
        assertEquals("aBCDEF12345", MediaLinks.youtubeId("https://youtu.be/aBCDEF12345"));
        assertEquals("", MediaLinks.youtubeId("https://youtube.com.example/watch?v=aBCDEF12345"));
        assertEquals("", MediaLinks.youtubeId("https://youtube.com/watch?v=long-and-invalid-id"));
        assertEquals("https://www.youtube.com/watch?v=aBCDEF12345", MediaLinks.officialYouTube("aBCDEF12345"));
    }

    @Test public void progressIsScopedAndMostRecentEpisodeKeepsItsPoster() {
        assertNotEquals(PlaybackProgress.scope(Json.object("username", "viewer", "profile_id", "a")),
                PlaybackProgress.scope(Json.object("username", "viewer", "profile_id", "b")));
        long now = System.currentTimeMillis();
        JSONObject remote = Json.object("id", "series", "title", "Series", "episode", 1, "season", 1,
                "poster_url", "https://cdn.example/poster.jpg", "updated_at", now - 2500, "seconds", 420);
        JSONObject local = Json.object("id", "series", "title", "Series", "episode", 2, "season", 1, "updated_at", now, "seconds", 30);
        List<JSONObject> rows = PlaybackProgress.merge(Collections.singletonList(remote), Collections.singletonList(local));
        assertEquals(1, rows.size());
        assertEquals(2, rows.get(0).optInt("episode"));
        assertEquals("https://cdn.example/poster.jpg", rows.get(0).optString("poster_url"));
        assertEquals("S1 E2  •  0:30", PlaybackProgress.label(rows.get(0)));
    }
}
