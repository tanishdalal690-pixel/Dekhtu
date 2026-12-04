package cu.us.dekhopur;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;

final class MediaLinks {
    private static final HttpUrl DEKHOPUR = HttpUrl.get(DekhopurApi.SITE);
    private static final Pattern TITLE_ID = Pattern.compile("[A-Za-z0-9_-]{1,160}");
    private static final Pattern SERIES_ID = Pattern.compile("tmdb-tv-[1-9][0-9]{0,9}");
    private static final Pattern MOVIE_ID = Pattern.compile("(?:tmdb|yt)-movie-[A-Za-z0-9_-]{1,150}");
    private static final Pattern YOUTUBE_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    private MediaLinks() {}

    static String websiteSeriesPage(String id, int season) {
        if (!TITLE_ID.matcher(id).matches()) return "";
        HttpUrl.Builder page = DEKHOPUR.newBuilder().addPathSegment("title").addQueryParameter("id", id);
        if (season >= 1 && season <= 1000) page.addQueryParameter("season", String.valueOf(season));
        return page.fragment("episodes").build().toString();
    }

    static String websiteServerPicker(String id, int season, int episode) {
        if (!TITLE_ID.matcher(id).matches()) return "";
        HttpUrl.Builder page = DEKHOPUR.newBuilder().addPathSegment("title").addQueryParameter("id", id);
        if (season == 0 && episode == 0) {
            return page.addQueryParameter("play", "1").fragment("player").build().toString();
        }
        if (!validEpisode(season, episode)) return "";
        return episodeQuery(page, season, episode).addQueryParameter("resume", "1")
                .addQueryParameter("mode", "primary").fragment("episodes").build().toString();
    }

    static String websiteSeriesPlayer(String id, int season, int episode) {
        if (!SERIES_ID.matcher(id).matches() || !validEpisode(season, episode)) return "";
        return episodeQuery(DEKHOPUR.newBuilder().addPathSegments("watch/series").addQueryParameter("id", id),
                season, episode).build().toString();
    }

    static String websiteMoviePlayer(String id) {
        if (!MOVIE_ID.matcher(id).matches()) return "";
        if (id.equals("tmdb-movie-299534")) return DEKHOPUR.newBuilder().addPathSegments("watch/endgame").build().toString();
        if (id.equals("yt-movie-bw-pathaan")) return DEKHOPUR.newBuilder().addPathSegment("nexstream-test").build().toString();
        return DEKHOPUR.newBuilder().addPathSegments("watch/movie").addQueryParameter("id", id).build().toString();
    }

    private static boolean validEpisode(int season, int episode) {
        return season >= 1 && season <= 1000 && episode >= 1 && episode <= 10_000;
    }

    private static HttpUrl.Builder episodeQuery(HttpUrl.Builder page, int season, int episode) {
        return page.addQueryParameter("season", String.valueOf(season))
                .addQueryParameter("episode", String.valueOf(episode));
    }

    static HttpUrl https(String raw) {
        HttpUrl url = HttpUrl.parse(raw);
        return url != null && url.isHttps() && url.username().isEmpty() && url.password().isEmpty() ? url : null;
    }

    static String videoMime(String raw) {
        HttpUrl url = https(raw);
        if (url == null) return "";
        String path = url.encodedPath().toLowerCase(Locale.ROOT);
        if (path.endsWith(".m3u8")) return "application/x-mpegURL";
        if (path.endsWith(".mpd")) return "application/dash+xml";
        if (path.endsWith(".mp4") || path.endsWith(".m4v")) return "video/mp4";
        if (path.endsWith(".webm")) return "video/webm";
        return "";
    }

    static String subtitleMime(String raw, String declared) {
        HttpUrl url = https(raw);
        if (url == null) return "";
        String path = url.encodedPath().toLowerCase(Locale.ROOT);
        if (path.endsWith(".vtt") || declared.equals("text/vtt")) return "text/vtt";
        if (path.endsWith(".srt") || declared.equals("application/x-subrip")) return "application/x-subrip";
        if (path.endsWith(".ttml") || declared.equals("application/ttml+xml")) return "application/ttml+xml";
        return "";
    }

    static String youtubeId(String raw) {
        HttpUrl url = https(raw);
        if (url == null) return "";
        String host = url.host();
        String id = null;
        if (host.equals("youtu.be") && url.pathSegments().size() == 1) {
            id = url.pathSegments().get(0);
        } else if (host.matches("(?:www\\.|m\\.)?youtube\\.com|(?:www\\.)?youtube-nocookie\\.com")) {
            if (url.encodedPath().equals("/watch")) {
                id = url.queryParameter("v");
            } else {
                Matcher match = Pattern.compile("^/(?:embed|shorts)/([A-Za-z0-9_-]{11})/?$").matcher(url.encodedPath());
                if (match.matches()) id = match.group(1);
            }
        }
        return id != null && YOUTUBE_ID.matcher(id).matches() ? id : "";
    }

    static String officialYouTube(String id) {
        return YOUTUBE_ID.matcher(id).matches() ? "https://www.youtube.com/watch?v=" + id : "";
    }
}
