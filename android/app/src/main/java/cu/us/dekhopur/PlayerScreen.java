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
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Spinner;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cu.us.dekhopur.CatalogueRules.*;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

import cu.us.dekhopur.PlaybackServers.Source;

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
    private EpisodeCatalogue episodes;
    private final Map<Integer, List<JSONObject>> allEpisodes = new LinkedHashMap<>();
    private String scope;
    private int season;
    private int sourceVersion;
    private int requestedPosition;
    private int lastPosition;
    private long lastSync;
    private boolean fullscreen;
    private boolean playingHistory;
    private Source active;
    private Runnable tick;

    PlayerScreen(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void open(JSONObject item, JSONObject history, Runnable back) {
        open(item, history, new JSONObject(), null, back);
    }

    void openSelection(JSONObject item, JSONObject episode, Source source, Runnable back) {
        if (source.external()) {
            external(item, episode, source);
        } else {
            open(item, new JSONObject(), episode, source, back);
        }
    }

    private void open(JSONObject item, JSONObject history, JSONObject selection, Source source, Runnable back) {
        close();
        app.music.pause();
        playingHistory = history.optLong("updated_at") > 0;
        resume = history;
        title = item;
        chosen = selection;
        episodes = null;
        allEpisodes.clear();
        season = selection.optInt("season");
        scope = PlaybackProgress.scope(app.identity);
        sourceVersion++;
        lastSync = 0;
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
        if (source != null) {
            updateEpisodeLabel();
            serverButton.setEnabled(true);
            start(source);
            if (season > 0) loadEpisodes();
            else addSupport();
            return;
        }
        app.fetch(() -> Json.asObject(app.api.get("title", "id", id(item))), full -> {
            title = EpisodeCatalogue.merge(item, full);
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

    private void movie() {
        chosen = new JSONObject();
        serverButton.setEnabled(true);
        screenMessage.setText("Choose a server");
        addSupport();
        String source = Json.str(title, "video_url");
        if (playingHistory && !title.optBoolean("embed") && !MediaLinks.videoMime(source).isEmpty()) {
            start(new Source("Server 1", "Original Language", source, false, "primary", title));
        } else {
            serverDialog();
        }
    }

    private void loadEpisodes() {
        if (player == null) screenMessage.setText("Loading episodes…");
        String key = id(title);
        app.fetch(() -> EpisodeCatalogue.load(app.api, key), catalogue -> {
            episodes = catalogue;
            if (catalogue.seasons.isEmpty()) {
                if (player == null && playingHistory && !Json.str(title, "video_url").isEmpty()) movie();
                else {
                    if (player == null) screenMessage.setText("No episodes available");
                    addSupport();
                }
                return;
            }
            List<Integer> numbers = new ArrayList<>(catalogue.seasons.keySet());
            Spinner seasonSelect = ui.seasonSelector(new ArrayList<>(catalogue.seasons.values()));
            seasonSelect.setContentDescription("Select season");
            ui.add(episodesPanel, ui.heading("Episodes", 21), 8);
            ui.add(episodesPanel, seasonSelect, 11);
            episodeRows = ui.column();
            ui.add(episodesPanel, episodeRows, 5);
            addSupport();
            int requested = season > 0 ? season : resume.optInt("season");
            int selected = Math.max(0, numbers.indexOf(requested));
            seasonSelect.setSelection(selected);
            seasonSelect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, View item,
                                                     int position, long id) {
                    int next = numbers.get(position);
                    if (next != season) loadSeason(next, false);
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
            loadSeason(numbers.get(selected), playingHistory && player == null);
        }, error -> {
            if (player == null) screenMessage.setText(app.explain(error));
            ui.add(episodesPanel, ui.button("Retry episodes", () -> {
                episodesPanel.removeAllViews();
                loadEpisodes();
            }), 8);
            addSupport();
        });
    }

    private void loadSeason(int value, boolean auto) {
        season = value;
        if (allEpisodes.containsKey(value)) {
            renderEpisodes(allEpisodes.get(value), auto);
            return;
        }
        episodeRows.removeAllViews();
        ui.add(episodeRows, ui.paragraph("Loading episodes…"), 8);
        EpisodeCatalogue catalogue = episodes;
        app.fetch(() -> catalogue.episodes(value), entries -> {
            allEpisodes.put(value, entries);
            if (season == value) renderEpisodes(entries, auto);
        }, error -> {
            if (season != value) return;
            episodeRows.removeAllViews();
            ui.add(episodeRows, ui.paragraph(app.explain(error)), 8);
            ui.add(episodeRows, ui.button("Retry episodes", () -> loadSeason(value, auto)), 8);
        });
    }

    private void renderEpisodes(List<JSONObject> items, boolean auto) {
        episodeRows.removeAllViews();
        if (player == null) screenMessage.setText(items.isEmpty() ? "No episodes available" : "Choose an episode");
        if (!items.isEmpty()) appendEpisodes(items);
        if (auto) for (JSONObject episode : items) {
            if (episode.optInt("episode") != resume.optInt("episode")) continue;
            selectEpisode(episode, true);
            break;
        }
    }

    private void appendEpisodes(List<JSONObject> items) {
        RecyclerView rail = new RecyclerView(app);
        rail.setLayoutManager(new LinearLayoutManager(app,
                LinearLayoutManager.HORIZONTAL, false));
        rail.setItemAnimator(null);
        rail.setAdapter(new EpisodeRail(items));
        episodeRows.addView(rail, new LinearLayout.LayoutParams(MATCH, ui.dp(155)));
        int active = 0;
        while (active < items.size() && !sameEpisode(items.get(active), chosen)) active++;
        if (active < items.size()) rail.scrollToPosition(active);
    }

    private boolean sameEpisode(JSONObject first, JSONObject second) {
        return first.optInt("season") == second.optInt("season")
                && first.optInt("episode") == second.optInt("episode");
    }

    private final class EpisodeRail extends RecyclerView.Adapter<EpisodeRail.Card> {
        final List<JSONObject> items;

        EpisodeRail(List<JSONObject> items) { this.items = items; }

        @Override public int getItemCount() { return items.size(); }

        @Override public Card onCreateViewHolder(ViewGroup parent, int viewType) {
            LinearLayout tile = ui.column();
            RecyclerView.LayoutParams size =
                    new RecyclerView.LayoutParams(ui.dp(155), MATCH);
            size.rightMargin = ui.dp(12);
            tile.setLayoutParams(size);
            tile.setClipToOutline(true);
            FrameLayout frame = new FrameLayout(app);
            ImageView artwork = ui.image(0);
            frame.addView(artwork, ui.frame(MATCH, MATCH, Gravity.FILL));
            if (ui.doom) app.doom.decorateMediaTile(frame);
            tile.addView(frame, new LinearLayout.LayoutParams(MATCH, ui.dp(87)));
            LinearLayout labels = ui.column();
            ui.pad(labels, 9, 8, 9, 5);
            TextView number = ui.eyebrow("");
            TextView name = ui.text("", 13, Design.WHITE, false);
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ui.add(labels, number, 0);
            ui.add(labels, name, 4);
            tile.addView(labels);
            tile.setFocusable(true);
            return new Card(tile, artwork, number, name);
        }

        @Override public void onBindViewHolder(Card card, int position) {
            JSONObject episode = items.get(position);
            card.itemView.setBackground(ui.gradient(ui.panel(), ui.background(), 13,
                    sameEpisode(episode, chosen) ? ui.accent() : Design.STROKE));
            card.number.setText("EPISODE " + episode.optInt("episode"));
            card.name.setText(Json.str(episode, "name"));
            ui.image(card.art, Json.str(episode, "thumbnail"), "", 155, 87);
            card.itemView.setContentDescription(EpisodeCatalogue.label(episode));
            card.itemView.setOnClickListener(view -> selectEpisode(episode, false));
        }

        final class Card extends RecyclerView.ViewHolder {
            final ImageView art;
            final TextView number;
            final TextView name;

            Card(View item, ImageView art, TextView number, TextView name) {
                super(item);
                this.art = art;
                this.number = number;
                this.name = name;
            }
        }
    }

    private void selectEpisode(JSONObject episode, boolean auto) {
        String url = Json.str(episode, "video_url");
        if (auto && !episode.optBoolean("embed") && !MediaLinks.videoMime(url).isEmpty()) {
            playEpisode(episode, new Source("Server 1", "Original Language", url, false, "primary", episode));
        } else {
            PlaybackServers.show(app, title, episode, source -> {
                if (source.external()) external(title, episode, source);
                else playEpisode(episode, source);
            });
        }
    }

    private void updateEpisodeLabel() {
        if (chosen.optInt("season") > 0) {
            episodeTitle.setText("S" + chosen.optInt("season") + " · " + EpisodeCatalogue.label(chosen));
        }
    }

    private void playEpisode(JSONObject episode, Source source) {
        saveCurrent(true);
        releasePlayer();
        chosen = episode;
        sourceVersion++;
        lastPosition = 0;
        updateEpisodeLabel();
        serverButton.setEnabled(true);
        audioButton.setEnabled(false);
        subtitleButton.setEnabled(false);
        start(source);
        List<JSONObject> current = allEpisodes.get(season);
        if (current != null) renderEpisodes(current, false);
    }

    private void serverDialog() {
        if (!serverButton.isEnabled()) return;
        PlaybackServers.show(app, title, chosen, source -> {
            if (source.external()) external(title, chosen, source);
            else start(source);
        });
    }

    private void external(JSONObject item, JSONObject episode, Source source) {
        if (!openExternal(source.url())) return;
        String profile = PlaybackProgress.scope(app.identity);
        int position = PlaybackProgress.position(app, profile, id(item),
                episode.optInt("season"), episode.optInt("episode"));
        PlaybackProgress.remember(app, profile, item, episode, position, source.mode(), true, true);
    }

    boolean openExternal(String url) {
        if (MediaLinks.https(url) == null) {
            app.toast("There’s no website link for this title.");
            return false;
        }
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
        String mime = MediaLinks.videoMime(source.url());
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
        caption.setText(source.name() + "  •  " + source.label());
        player = new ExoPlayer.Builder(app)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new OkHttpDataSource.Factory(app.api.media)))
                .build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        player.setHandleAudioBecomingNoisy(true);
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setPreferredAudioLanguages(app.prefs.getString("audio:" + scope, "und"), "und").build());
        playerView.setPlayer(player);
        MediaItem.Builder media = new MediaItem.Builder().setUri(source.url()).setMimeType(mime);
        List<MediaItem.SubtitleConfiguration> subtitles = subtitles(source.info());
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
        PlaybackProgress.remember(app, scope, title, chosen, seconds, active.mode(), false, sync);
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

}
