package cu.us.dekhopur;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;

final class MediaLinks {
    private static final Pattern YOUTUBE_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

    private MediaLinks() {}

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
