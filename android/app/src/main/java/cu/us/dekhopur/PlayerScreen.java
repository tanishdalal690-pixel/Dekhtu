package cu.us.dekhopur;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.TrackSelectionDialogBuilder;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static cu.us.dekhopur.CatalogueRules.*;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

@OptIn(markerClass = UnstableApi.class)
final class PlayerScreen {
    private final MainActivity app;
    private final Design ui;
    private ExoPlayer player;
    private PlayerView playerView;
    private FrameLayout stage;
    private ImageView poster;
    private ImageView doomFrame;
    private TextView screenMessage;
    private TextView episodeTitle;
    private TextView serverButton;
    private TextView audioButton;
    private TextView subtitleButton;
    private TextView fullscreenButton;
    private TextView caption;
    private LinearLayout controlPanel;
    private LinearLayout episodesPanel;
    private LinearLayout episodeRows;
    private JSONObject title = new JSONObject();
    private JSONObject chosen = new JSONObject();
    private JSONObject resume = new JSONObject();
    private List<JSONObject> manualEpisodes = Collections.emptyList();
    private final Map<Integer, List<JSONObject>> allEpisodes = new LinkedHashMap<>();
    private final Map<Integer, String> seasons = new LinkedHashMap<>();
    private String scope;
    private int season;
    private int sourceVersion;
    private int requestedPosition;
    private int lastPosition;
    private long lastSync;
    private boolean fullscreen;
    private boolean playingHistory;
    private boolean metadataFailed;
    private Source active;
    private Runnable tick;

    PlayerScreen(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void open(JSONObject item, JSONObject history, Runnable back) {
        close();
        app.music.pause();
        playingHistory = history.optLong("updated_at") > 0;
        resume = history;
        title = item;
        chosen = new JSONObject();
        manualEpisodes = Collections.emptyList();
        allEpisodes.clear();
        seasons.clear();
        season = 0;
        scope = PlaybackProgress.scope(app.identity);
        sourceVersion++;
        lastSync = 0;
        metadataFailed = false;
        app.page("player", back);
        app.topBar(CatalogueRules.title(item), back);
        LinearLayout content = ui.column();
        playerView = new PlayerView(app);
        playerView.setControllerAutoShow(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
        playerView.setShowNextButton(false);
        playerView.setShowPreviousButton(false);
        playerView.setFullscreenButtonClickListener(ignored -> toggleFullscreen());
        stage = new FrameLayout(app);
        stage.setBackgroundColor(Color.BLACK);
        stage.addView(playerView, ui.frame(MATCH, MATCH, Gravity.CENTER));
        poster = ui.image(0);
        stage.addView(poster, ui.frame(MATCH, MATCH, Gravity.CENTER));
        ui.image(poster, CatalogueScreens.poster(item), CatalogueScreens.fallback(item), 660, 360);
        View shade = new View(app);
        shade.setBackground(ui.vertical(0x00000000, 0xe5000000, 0));
        stage.addView(shade, ui.frame(MATCH, MATCH, Gravity.CENTER));
        shade.setTag("shade");
        doomFrame = ui.doom ? app.doom.lowerFrame(stage) : null;
        screenMessage = ui.heading("Checking playback…", 19);
        screenMessage.setGravity(Gravity.CENTER);
        ui.pad(screenMessage, 14, 8, 14, 12);
        stage.addView(screenMessage, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
        content.addView(stage, new LinearLayout.LayoutParams(MATCH, stageHeight()));

        controlPanel = ui.column();
        ui.pad(controlPanel, 14, 8, 14, 0);
        episodeTitle = ui.heading("", 18);
        ui.add(controlPanel, episodeTitle, 3);
        caption = ui.paragraph("");
        caption.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(controlPanel, caption, 5);
        LinearLayout mainControls = ui.row();
        serverButton = control(mainControls, "Servers", this::serverDialog);
        fullscreenButton = control(mainControls, "Full screen", this::toggleFullscreen);
        ui.add(controlPanel, mainControls, 6);
        LinearLayout tracks = ui.row();
        audioButton = control(tracks, "Audio", () -> chooseTrack(C.TRACK_TYPE_AUDIO));
        subtitleButton = control(tracks, "Subtitles", () -> chooseTrack(C.TRACK_TYPE_TEXT));
        ui.add(controlPanel, tracks, 5);
        content.addView(controlPanel);
        episodesPanel = ui.column();
        ui.pad(episodesPanel, 14, 8, 14, 12);
        content.addView(ui.scroll(episodesPanel), new LinearLayout.LayoutParams(MATCH, 0, 1));
        app.setBody(content);
        serverButton.setEnabled(false);
        audioButton.setEnabled(false);
        subtitleButton.setEnabled(false);
        fullscreenButton.setEnabled(false);
        app.fetch(() -> Json.asObject(app.api.get("title", "id", id(item))), full -> {
            title = mergeTitle(item, full);
            if (episodic(title) || history.optInt("season") > 0) loadEpisodes();
            else movie();
        }, error -> {
            if (episodic(item) || history.optInt("season") > 0) loadEpisodes();
            else if (!Json.str(item, "video_url").isEmpty()) movie();
            else {
                screenMessage.setText(app.explain(error));
                ui.add(episodesPanel, ui.button("Try again", () -> open(item, history, back)), 8);
                addSupport();
            }
        });
    }

    private JSONObject mergeTitle(JSONObject original, JSONObject updated) {
        JSONObject combined = new JSONObject();
        for (JSONObject source : java.util.Arrays.asList(original, updated)) {
            java.util.Iterator<String> keys = source.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!source.isNull(key)) {
                    try { combined.put(key, source.opt(key)); }
                    catch (org.json.JSONException ignored) {}
                }
            }
        }
        return combined;
    }

    private void movie() {
        chosen = new JSONObject();
        serverButton.setEnabled(true);
        screenMessage.setText("Choose a server");
        addSupport();
        String source = Json.str(title, "video_url");
        if (!title.optBoolean("embed") && !MediaLinks.videoMime(source).isEmpty()) {
            start(new Source("Server 1", "Original language", source, false, "primary", title));
        } else {
            serverDialog();
        }
    }

    private void loadEpisodes() {
        screenMessage.setText("Loading seasons…");
        episodeTitle.setText("Episodes");
        app.fetch(() -> {
            List<JSONObject> direct;
            JSONObject meta;
            try { direct = Json.rows(app.api.get("episodes", "id", id(title))); }
            catch (Exception ignored) { direct = Collections.emptyList(); }
            try { meta = Json.asObject(app.api.get("anime-metadata", "id", id(title))); }
            catch (Exception ignored) { meta = new JSONObject(); }
            return new EpisodeData(direct, meta);
        }, data -> {
            manualEpisodes = data.direct;
            for (JSONObject option : Json.rows(data.metadata.optJSONArray("seasons"))) {
                int number = option.optInt("number");
                if (number > 0) seasons.put(number, Json.first(Json.str(option, "name"), "Season " + number));
            }
            for (JSONObject episode : manualEpisodes) {
                int number = episode.optInt("season");
                if (number > 0) seasons.putIfAbsent(number, "Season " + number);
            }
            if (seasons.isEmpty() && data.metadata.length() == 0 && manualEpisodes.isEmpty()) {
                metadataFailed = true;
                screenMessage.setText("Episode metadata could not be loaded.");
                ui.add(episodesPanel, ui.button("Retry seasons", this::retrySeasons), 8);
                addSupport();
                return;
            }
            if (seasons.isEmpty()) {
                movie();
                return;
            }
            LinearLayout seasonRow = ui.row();
            seasonRow.addView(ui.heading("Episodes", 20), new LinearLayout.LayoutParams(0, WRAP, 1));
            seasonRow.addView(ui.action("Choose season", ui.accent(), 0x12ffffff, 11, this::chooseSeason));
            ui.add(episodesPanel, seasonRow, 0);
            episodeRows = ui.column();
            ui.add(episodesPanel, episodeRows, 7);
            addSupport();
            int requested = resume.optInt("season");
            season = seasons.containsKey(requested) ? requested : seasons.keySet().stream().min(Integer::compareTo).orElse(1);
            loadSeason(season, playingHistory);
        }, error -> {
            screenMessage.setText(app.explain(error));
            ui.add(episodesPanel, ui.button("Retry seasons", this::retrySeasons), 8);
            addSupport();
        });
    }

    private void retrySeasons() {
        episodesPanel.removeAllViews();
        if (metadataFailed) metadataFailed = false;
        loadEpisodes();
    }

    private void chooseSeason() {
        List<Integer> options = new ArrayList<>(seasons.keySet());
        Collections.sort(options);
        String[] labels = options.stream().map(seasons::get).toArray(String[]::new);
        new AlertDialog.Builder(app).setTitle("Choose season")
                .setSingleChoiceItems(labels, options.indexOf(season), (dialog, selected) -> {
                    dialog.dismiss();
                    loadSeason(options.get(selected), false);
                }).setNegativeButton("Cancel", null).show();
    }

    private void loadSeason(int value, boolean auto) {
        season = value;
        if (allEpisodes.containsKey(value)) {
            renderEpisodes(value, allEpisodes.get(value), auto);
            return;
        }
        episodeRows.removeAllViews();
        ui.add(episodeRows, ui.paragraph("Loading " + seasons.get(value) + "…"), 8);
        String key = id(title);
        app.fetch(() -> Json.rows(app.api.get("anime-season", "id", key, "season", String.valueOf(value))),
                remote -> {
                    List<JSONObject> entries = mergeEpisodes(remote, value);
                    allEpisodes.put(value, entries);
                    if (season == value) renderEpisodes(value, entries, auto);
                }, error -> {
                    if (season != value) return;
                    List<JSONObject> entries = mergeEpisodes(Collections.emptyList(), value);
                    if (!entries.isEmpty()) renderEpisodes(value, entries, auto);
                    else {
                        episodeRows.removeAllViews();
                        ui.add(episodeRows, ui.paragraph(app.explain(error)), 8);
                        ui.add(episodeRows, ui.button("Retry episodes", () -> loadSeason(value, auto)), 8);
                    }
                });
    }

    private List<JSONObject> mergeEpisodes(List<JSONObject> remote, int requestedSeason) {
        Map<Integer, JSONObject> byEpisode = new LinkedHashMap<>();
        for (JSONObject episode : remote) byEpisode.put(episode.optInt("episode"), episode);
        for (JSONObject local : manualEpisodes) {
            if (local.optInt("season") != requestedSeason) continue;
            int number = local.optInt("episode");
            JSONObject metadata = byEpisode.get(number);
            JSONObject merged = metadata == null ? local : mergeTitle(metadata, local);
            if (!MediaLinks.videoMime(Json.str(local, "video_url")).isEmpty()) {
                try { merged.put("embed", false); }
                catch (org.json.JSONException ignored) {}
            }
            byEpisode.put(number, merged);
        }
        List<JSONObject> entries = new ArrayList<>(byEpisode.values());
        entries.sort(Comparator.comparingInt(x -> x.optInt("episode")));
        return entries;
    }

    private void renderEpisodes(int value, List<JSONObject> items, boolean auto) {
        episodeRows.removeAllViews();
        ui.add(episodeRows, ui.eyebrow(seasons.get(value).toUpperCase(Locale.ROOT)), 5);
        if (player == null) screenMessage.setText(items.isEmpty() ? "No episodes available" : "Choose an episode");
        // Large season listings are rendered in pages so native controls stay responsive.
        appendEpisodes(items, 0);
        if (auto) for (JSONObject episode : items) {
            if (episode.optInt("episode") != resume.optInt("episode")) continue;
            selectEpisode(episode, true);
            break;
        }
    }

    private void appendEpisodes(List<JSONObject> items, int offset) {
        int limit = Math.min(items.size(), offset + 40);
        for (int index = offset; index < limit; index++) {
            JSONObject episode = items.get(index);
            LinearLayout row = ui.row();
            ui.pad(row, 5, 4, 6, 4);
            ImageView art = ui.image(8);
            FrameLayout thumbnail = new FrameLayout(app);
            thumbnail.addView(art, ui.frame(MATCH, MATCH, Gravity.FILL));
            if (ui.doom) app.doom.decorateMediaTile(thumbnail);
            row.addView(thumbnail, new LinearLayout.LayoutParams(ui.dp(82), ui.dp(50)));
            ui.image(art, Json.first(Json.str(episode, "thumbnail"), CatalogueScreens.poster(title)), "", 82, 50);
            LinearLayout text = ui.column();
            ui.pad(text, 12, 1, 4, 0);
            ui.add(text, ui.text(episodeName(episode), 15, Design.WHITE, true), 0);
            String description = Json.str(episode, "description");
            if (!description.isEmpty()) {
                TextView desc = ui.paragraph(description);
                desc.setMaxLines(2);
                desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
                ui.add(text, desc, 4);
            }
            row.addView(text, new LinearLayout.LayoutParams(0, WRAP, 1));
            row.setBackground(ui.gradient(ui.panel(), ui.background(), 10, Design.STROKE));
            row.setOnClickListener(view -> selectEpisode(episode, false));
            row.setFocusable(true);
            ui.add(episodeRows, row, 6);
        }
        if (limit < items.size()) {
            TextView more = ui.button("More episodes", () -> {});
            more.setOnClickListener(view -> { episodeRows.removeView(more); appendEpisodes(items, limit); });
            ui.add(episodeRows, more, 6);
        }
    }

    private String episodeName(JSONObject item) {
        return "E" + item.optInt("episode") + "  " + Json.first(Json.str(item, "name"), "Episode");
    }

    private void selectEpisode(JSONObject episode, boolean auto) {
        saveCurrent(true);
        releasePlayer();
        chosen = episode;
        sourceVersion++;
        lastPosition = 0;
        episodeTitle.setText("S" + episode.optInt("season") + "  " + episodeName(episode));
        screenMessage.setVisibility(View.VISIBLE);
        screenMessage.setText("Choose a server");
        poster.setVisibility(View.VISIBLE);
        stage.findViewWithTag("shade").setVisibility(View.VISIBLE);
        serverButton.setEnabled(true);
        audioButton.setEnabled(false);
        subtitleButton.setEnabled(false);
        fullscreenButton.setEnabled(false);
        caption.setText("");
        if (auto && !episode.optBoolean("embed") && !MediaLinks.videoMime(Json.str(episode, "video_url")).isEmpty()) {
            start(new Source("Server 1", "Original language", Json.str(episode, "video_url"), false, "primary", episode));
        } else {
            serverDialog();
        }
    }

    private void serverDialog() {
        if (!serverButton.isEnabled()) return;
        int ticket = ++sourceVersion;
        JSONObject selected = chosen;
        String id = id(title);
        int s = selected.optInt("season");
        int e = selected.optInt("episode");
        boolean isEpisode = s > 0 && e > 0;
        AlertDialog dialog = new AlertDialog.Builder(app).setTitle("Choose a server").setNegativeButton("Cancel", null).create();
        LinearLayout list = ui.column();
        ui.pad(list, 19, 6, 19, 10);
        ui.add(list, ui.paragraph(isEpisode ? "Season " + s + "  •  Episode " + e : CatalogueRules.title(title)), 4);
        JSONObject primary = isEpisode ? selected : title;
        String main = Json.str(primary, "video_url");
        String youtube = MediaLinks.youtubeId(main);
        if (!primary.optBoolean("embed") && !MediaLinks.videoMime(main).isEmpty()) {
            addSource(list, dialog, new Source("Server 1", "Original language", main, false, "primary", primary));
        } else if (!youtube.isEmpty()) {
            addSource(list, dialog, new Source("Open in YouTube", "Official video", MediaLinks.officialYouTube(youtube),
                    true, "primary", primary));
        } else {
            ui.add(list, ui.paragraph(main.isEmpty() ? "Server 1 has no playback source."
                    : "Server 1 uses an embedded provider. Native playback is unavailable."), 14);
        }
        if (isEpisode) {
            serverOption(list, dialog, ticket, "Server 2", "server-two", "server2", id, s, e);
            if (id.equals("tmdb-tv-60572") && s >= 23 && s <= 25) hindiOption(list, dialog, ticket, s, e);
            else if (anime(title) && primary.optBoolean("embed")) {
                ui.add(list, ui.paragraph("The website’s SUB / DUB embed has no direct native stream."), 11);
            }
        }
        if (id.equals("yt-movie-bw-pathaan")) serverOption(list, dialog, ticket, "Server 3", "server-three", "primary", id, 0, 0);
        dialog.setView(ui.scroll(list));
        dialog.show();
    }

    private void serverOption(LinearLayout list, AlertDialog dialog, int ticket, String label, String route,
                              String mode, String id, int season, int episode) {
        TextView status = ui.paragraph("Checking " + label + "…");
        ui.add(list, status, 11);
        app.fetch(() -> Json.asObject(season > 0
                        ? app.api.get(route, "id", id, "season", String.valueOf(season), "episode", String.valueOf(episode))
                        : app.api.get(route, "id", id)), data -> {
            if (!dialog.isShowing() || ticket != sourceVersion) return;
            String url = Json.str(data, "url");
            if (!data.optBoolean("available") || MediaLinks.https(url) == null) {
                status.setText(label + " is unavailable for this title.");
                return;
            }
            list.removeView(status);
            boolean external = MediaLinks.videoMime(url).isEmpty();
            addSource(list, dialog, new Source(label, external ? "Open authorized external provider" : "Native playback",
                    url, external, mode, data));
        }, error -> {
            if (dialog.isShowing() && ticket == sourceVersion) status.setText(label + " could not be checked.");
        });
    }

    private void hindiOption(LinearLayout list, AlertDialog dialog, int ticket, int season, int episode) {
        TextView status = ui.paragraph("Checking official Hindi episode…");
        ui.add(list, status, 11);
        app.fetch(() -> Json.asObject(app.api.get("pokemon-journeys", "season", String.valueOf(season),
                "episode", String.valueOf(episode))), data -> {
            if (!dialog.isShowing() || ticket != sourceVersion) return;
            String url = MediaLinks.officialYouTube(Json.str(data, "video"));
            if (!data.optBoolean("available") || url.isEmpty()) {
                status.setText("Official Hindi episode unavailable.");
                return;
            }
            list.removeView(status);
            addSource(list, dialog, new Source("Play · Hindi", "Pokémon Asia Official · YouTube",
                    url, true, "hindi", data));
        }, error -> {
            if (dialog.isShowing() && ticket == sourceVersion) status.setText("Official Hindi episode unavailable.");
        });
    }

    private void addSource(LinearLayout list, AlertDialog dialog, Source source) {
        ui.add(list, ui.button(source.name + "\n" + source.label, () -> {
            dialog.dismiss();
            if (source.external) {
                if (openExternal(source.url)) {
                    if (chosen.optInt("season") > 0) {
                        int prior = resumePosition();
                        PlaybackProgress.remember(app, scope, title, chosen, prior, source.mode, true, true);
                    }
                }
            } else {
                start(source);
            }
        }), 9);
    }

    private boolean openExternal(String url) {
        try {
            app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
            return true;
        } catch (ActivityNotFoundException unavailable) {
            app.alert("Can’t open this provider", "Install a browser or the provider’s app and try again.");
            return false;
        }
    }

    private void start(Source source) {
        int position = player == null ? resumePosition() : Math.max(0, (int) (player.getCurrentPosition() / 1000));
        saveCurrent(true);
        releasePlayer();
        app.music.pause();
        String mime = MediaLinks.videoMime(source.url);
        if (mime.isEmpty()) {
            screenMessage.setText("This source has no compatible native stream.");
            return;
        }
        active = source;
        lastPosition = position;
        requestedPosition = position;
        poster.setVisibility(View.GONE);
        stage.findViewWithTag("shade").setVisibility(View.GONE);
        screenMessage.setVisibility(View.GONE);
        fullscreenButton.setEnabled(true);
        caption.setText(source.name + "  •  " + source.label);
        player = new ExoPlayer.Builder(app)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new OkHttpDataSource.Factory(app.api.media)))
                .build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        player.setHandleAudioBecomingNoisy(true);
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setPreferredAudioLanguages(app.prefs.getString("audio:" + scope, "und"), "und").build());
        playerView.setPlayer(player);
        MediaItem.Builder media = new MediaItem.Builder().setUri(source.url).setMimeType(mime);
        List<MediaItem.SubtitleConfiguration> subtitles = subtitles(source.info);
        if (!subtitles.isEmpty()) media.setSubtitleConfigurations(subtitles);
        int ticket = ++sourceVersion;
        JSONObject selected = chosen;
        player.setMediaItem(media.build(), position * 1000L);
        player.addListener(new Player.Listener() {
            @Override public void onTracksChanged(Tracks tracks) {
                audioButton.setEnabled(tracks.isTypeSupported(C.TRACK_TYPE_AUDIO));
                subtitleButton.setEnabled(tracks.isTypeSupported(C.TRACK_TYPE_TEXT));
            }

            @Override public void onIsPlayingChanged(boolean playing) {
                if (playing) app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }

            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_ENDED) {
                    saveCurrent(true);
                    caption.setText("Playback finished");
                } else if (state == Player.STATE_READY && screenMessage.getVisibility() == View.VISIBLE) {
                    screenMessage.setVisibility(View.GONE);
                }
            }

            @Override public void onPlayerError(PlaybackException error) {
                caption.setText("This stream could not be played. Choose a server to retry or switch sources.");
                screenMessage.setText("Playback unavailable");
                screenMessage.setVisibility(View.VISIBLE);
            }
        });
        player.prepare();
        player.play();
        app.fetch(() -> Json.asObject(Json.asObject(app.api.get("resume-sync", "id", id(title),
                        "season", String.valueOf(selected.optInt("season")), "episode", String.valueOf(selected.optInt("episode"))))
                        .optJSONObject("progress")), row -> {
            if (ticket != sourceVersion || player == null || player.getCurrentPosition() > (requestedPosition + 8) * 1000L) return;
            int remote = row.optInt("seconds");
            if (remote > requestedPosition) player.seekTo(remote * 1000L);
        }, ignored -> {});
        tick = new Runnable() {
            @Override public void run() {
                if (player == null) return;
                if (player.isPlaying()) saveCurrent(false);
                app.main.postDelayed(this, 10_000);
            }
        };
        app.main.postDelayed(tick, 10_000);
    }

    private int resumePosition() {
        int s = chosen.optInt("season");
        int e = chosen.optInt("episode");
        int saved = PlaybackProgress.position(app, scope, id(title), s, e);
        if (resume.optInt("season") == s && resume.optInt("episode") == e) {
            saved = Math.max(saved, resume.optInt("seconds"));
        }
        return saved;
    }

    private List<MediaItem.SubtitleConfiguration> subtitles(JSONObject info) {
        List<MediaItem.SubtitleConfiguration> result = new ArrayList<>();
        for (JSONObject row : Json.rows(info.optJSONArray("subtitles"))) {
            String source = Json.first(Json.str(row, "url"), Json.str(row, "file"), Json.str(row, "src"));
            String mime = MediaLinks.subtitleMime(source, Json.str(row, "mimeType"));
            if (!mime.isEmpty()) {
                result.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(source)).setMimeType(mime)
                        .setLabel(Json.first(Json.str(row, "label"), Json.str(row, "language"), "Subtitles"))
                        .setLanguage(Json.first(Json.str(row, "language"), Json.str(row, "lang"), "und")).build());
            }
        }
        return result;
    }

    private void chooseTrack(int type) {
        if (player == null) return;
        String title = type == C.TRACK_TYPE_AUDIO ? "Audio language" : "Subtitles";
        android.app.Dialog dialog = new TrackSelectionDialogBuilder(app, title, player, type)
                .setShowDisableOption(type == C.TRACK_TYPE_TEXT).build();
        dialog.setOnDismissListener(ignored -> {
            if (player == null || type != C.TRACK_TYPE_AUDIO) return;
            for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
                if (group.getType() != type) continue;
                for (int i = 0; i < group.length; i++) {
                    if (group.isTrackSelected(i) && group.getTrackFormat(i).language != null) {
                        app.prefs.edit().putString("audio:" + scope, group.getTrackFormat(i).language).apply();
                        return;
                    }
                }
            }
        });
        dialog.show();
    }

    private void addSupport() {
        ui.add(episodesPanel, ui.action("Report a playback issue", ui.accent(), 0, 9, () -> {
            JSONObject previousTitle = title;
            JSONObject previousEpisode = chosen;
            String name = CatalogueRules.title(title) + (chosen.optInt("season") == 0 ? ""
                    : " · S" + chosen.optInt("season") + " E" + chosen.optInt("episode"));
            SupportScreens.form(app, name, () -> open(previousTitle, previousEpisode, app.catalogue::home));
        }), 12);
    }

    private TextView control(LinearLayout row, String label, Runnable action) {
        TextView button = ui.button(label, action);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, WRAP, 1);
        params.rightMargin = ui.dp(6);
        row.addView(button, params);
        return button;
    }

    private int stageHeight() {
        return ui.dp(Math.max(176, Math.min(420, (int) (app.getResources().getConfiguration().screenWidthDp * .5625))));
    }

    private void toggleFullscreen() {
        if (player == null) return;
        fullscreen = !fullscreen;
        setFullscreen(fullscreen);
    }

    private void setFullscreen(boolean enabled) {
        fullscreen = enabled;
        if (stage == null) return;
        View toolbar = app.layout.getChildAt(0);
        if (toolbar != app.body) toolbar.setVisibility(enabled ? View.GONE : View.VISIBLE);
        controlPanel.setVisibility(enabled ? View.GONE : View.VISIBLE);
        if (doomFrame != null) doomFrame.setVisibility(enabled ? View.GONE : View.VISIBLE);
        View episodeScroll = (View) episodesPanel.getParent();
        if (episodeScroll != null) episodeScroll.setVisibility(enabled ? View.GONE : View.VISIBLE);
        stage.setLayoutParams(new LinearLayout.LayoutParams(MATCH, enabled ? MATCH : stageHeight()));
        View decor = app.getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = app.getWindow().getInsetsController();
            if (controller != null) {
                if (enabled) {
                    controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    controller.hide(WindowInsets.Type.systemBars());
                } else {
                    controller.show(WindowInsets.Type.systemBars());
                }
            }
        } else {
            decor.setSystemUiVisibility(enabled ? View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }

    boolean exitFullscreen() {
        if (!fullscreen) return false;
        setFullscreen(false);
        return true;
    }

    void configurationChanged(Configuration configuration) {
        if (app.current.equals("player") && stage != null && !fullscreen) {
            stage.setLayoutParams(new LinearLayout.LayoutParams(MATCH, stageHeight()));
        }
    }

    void pause() {
        if (player == null) return;
        saveCurrent(true);
        player.pause();
    }

    private void saveCurrent(boolean flush) {
        if (player == null || active == null || !app.signedIn()) return;
        int seconds = (int) Math.min(86400, Math.max(0, player.getCurrentPosition() / 1000));
        if (seconds < 1 || seconds == lastPosition && !flush) return;
        long now = SystemClock.elapsedRealtime();
        boolean sync = lastSync == 0 || now - lastSync >= 300_000L;
        PlaybackProgress.remember(app, scope, title, chosen, seconds, active.mode, false, sync);
        if (sync) lastSync = now;
        lastPosition = seconds;
    }

    private void releasePlayer() {
        if (tick != null) app.main.removeCallbacks(tick);
        tick = null;
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
        app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    void close() {
        if (fullscreen) setFullscreen(false);
        saveCurrent(true);
        releasePlayer();
        active = null;
        sourceVersion++;
    }

    private static final class Source {
        final String name;
        final String label;
        final String url;
        final boolean external;
        final String mode;
        final JSONObject info;

        Source(String name, String label, String url, boolean external, String mode, JSONObject info) {
            this.name = name;
            this.label = label;
            this.url = url;
            this.external = external;
            this.mode = mode;
            this.info = info;
        }
    }

    private static final class EpisodeData {
        final List<JSONObject> direct;
        final JSONObject metadata;

        EpisodeData(List<JSONObject> direct, JSONObject metadata) {
            this.direct = direct;
            this.metadata = metadata;
        }
    }
}
