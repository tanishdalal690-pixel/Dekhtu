package cu.us.dekhopur;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.net.Uri;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

@OptIn(markerClass = UnstableApi.class)
final class MusicScreen {
    private static final String[] ARTISTS = {"Arijit Singh", "Shreya Ghoshal", "Shubh", "Diljit Dosanjh",
            "Atif Aslam", "Lata Mangeshkar", "Kishore Kumar", "Jubin Nautiyal"};
    private static final String[][] PICKS = {{"Elevated", "Shubh"}, {"Tum Hi Ho", "Arijit Singh"},
            {"Agar Tum Saath Ho", "Alka Yagnik"}, {"Lag Ja Gale", "Lata Mangeshkar"}, {"Ilahi", "Arijit Singh"}};
    private static final int[] COLOURS = {0xff483083, 0xff9c2744, 0xff134448, 0xff674b2f, 0xff343778};
    private static final String[] PROVIDERS = {"All sources", "My library", "JioSaavn", "Audius"};
    private static final String[] LANGUAGES = {"All languages", "English", "Hindi", "Punjabi"};
    private final MainActivity app;
    private final Design ui;
    private final List<JSONObject> mixes;
    private final Map<String, String> art = new HashMap<>();
    private List<JSONObject> library = Collections.emptyList();
    private List<JSONObject> queue = Collections.emptyList();
    private ExoPlayer player;
    private JSONObject now;
    private int revision;
    private boolean libraryLoaded;
    private boolean libraryLoading;
    private boolean shuffle;
    private boolean repeat;
    private boolean seeking;
    private TextView trackTitle;
    private TextView trackArtist;
    private TextView playPause;
    private TextView time;
    private SeekBar seek;
    private ImageView cover;
    private LinearLayout toolbar;
    private LinearLayout results;
    private LinearLayout homes;
    private LinearLayout recent;
    private LinearLayout owned;
    private EditText query;
    private EditText artist;
    private Spinner source;
    private Spinner language;
    private Runnable timer;
    private FrameLayout tab;
    private final List<ArtworkTile> artworkTiles = new ArrayList<>();
    private final Rect artworkVisible = new Rect();

    MusicScreen(MainActivity app) {
        this.app = app;
        ui = app.ui;
        List<JSONObject> parsed = Collections.emptyList();
        try (InputStream in = app.getAssets().open("music_collections.json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
            parsed = Json.rows(new JSONArray(bytes.toString("UTF-8")));
        } catch (Exception ignored) {}
        mixes = parsed;
    }

    void show() {
        if (!app.tab("music", app.catalogue::home)) {
            syncControls();
            loadVisibleArt();
            if (player != null) animateSeek();
            return;
        }
        tab = app.body;
        artworkTiles.clear();
        libraryLoading = false;
        LinearLayout screen = ui.column();
        LinearLayout content = ui.column();
        ui.pad(content, 15, 9, 15, 15);
        content.setBackground(ui.radial(ui.doom ? 0xff23412b : 0xff362446, ui.background(), .72f, 0f, 430));
        screen.addView(ui.scroll(content), new LinearLayout.LayoutParams(MATCH, 0, 1));
        app.setBody(screen);
        ui.add(content, ui.heading("Music", 30), 5);
        LinearLayout searchPanel = ui.column();
        ui.pad(searchPanel, 14, 14, 14, 13);
        searchPanel.setBackground(ui.gradient(ui.doom ? 0xff24382b : 0xff2a2437, ui.background(), 17, Design.STROKE));
        ui.add(searchPanel, ui.eyebrow("FIND YOUR NEXT FAVOURITE"), 0);
        ui.add(searchPanel, ui.heading("Discover music", 24), 6);
        LinearLayout searchRow = ui.row();
        query = ui.field("Search songs, artists, albums", "", 500, false);
        searchRow.addView(query, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView go = ui.primary("Search", this::search);
        LinearLayout.LayoutParams goSize = new LinearLayout.LayoutParams(WRAP, WRAP);
        goSize.leftMargin = ui.dp(6);
        searchRow.addView(go, goSize);
        ui.add(searchPanel, searchRow, 10);
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((view, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            search();
            return true;
        });
        toolbar = ui.column();
        artist = ui.field("Artist (optional)", "", 80, false);
        ui.add(toolbar, artist, 8);
        LinearLayout selects = ui.row();
        language = ui.selector(Arrays.asList(LANGUAGES));
        language.setContentDescription("Music language");
        source = ui.selector(Arrays.asList(PROVIDERS));
        source.setContentDescription("Music source");
        selects.addView(language, new LinearLayout.LayoutParams(0, WRAP, 1));
        LinearLayout.LayoutParams sourceSize = new LinearLayout.LayoutParams(0, WRAP, 1);
        sourceSize.leftMargin = ui.dp(6);
        selects.addView(source, sourceSize);
        ui.add(toolbar, selects, 7);
        ui.add(toolbar, ui.action("‹ Music home", ui.accent(), 0, 8, this::home), 5);
        toolbar.setVisibility(View.GONE);
        ui.add(searchPanel, toolbar, 0);
        query.setOnFocusChangeListener((view, focused) -> {
            query.setBackground(ui.gradient(0x09ffffff, 0x09ffffff, 12, focused ? ui.accent() : Design.STROKE));
            if (focused) toolbar.setVisibility(View.VISIBLE);
        });
        ui.add(content, searchPanel, 12);
        results = ui.column();
        ui.add(content, results, 0);
        homes = ui.column();
        ui.add(content, homes, 0);
        makeControls(screen);
        home();
        loadLibrary();
        syncControls();
        if (player != null) animateSeek();
        ViewTreeObserver.OnScrollChangedListener scroll = this::loadVisibleArt;
        screen.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                screen.getViewTreeObserver().addOnScrollChangedListener(scroll);
                screen.post(MusicScreen.this::loadVisibleArt);
            }
            @Override public void onViewDetachedFromWindow(View view) {
                if (screen.getViewTreeObserver().isAlive()) {
                    screen.getViewTreeObserver().removeOnScrollChangedListener(scroll);
                }
            }
        });
        if (screen.isAttachedToWindow()) {
            screen.getViewTreeObserver().addOnScrollChangedListener(scroll);
            screen.post(this::loadVisibleArt);
        }
        screen.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> loadVisibleArt());
    }

    private void home() {
        revision++;
        query.setText("");
        artist.setText("");
        language.setSelection(0);
        source.setSelection(0);
        app.hideKeyboard();
        toolbar.setVisibility(View.GONE);
        results.removeAllViews();
        homes.setVisibility(View.VISIBLE);
        if (homes.getChildCount() > 0) {
            renderRecent();
            renderLibrary();
            return;
        }
        LinearLayout picks = rail(homes, "Featured for you");
        for (int i = 0; i < PICKS.length; i++) {
            String song = PICKS[i][0];
            String name = PICKS[i][1];
            tile(picks, song, name, "♫", COLOURS[i], "song:" + song + ":" + name,
                    () -> search(song, name, 0));
        }
        LinearLayout playlists = rail(homes, "Curated playlists");
        for (int i = 0; i < mixes.size(); i++) {
            JSONObject mix = mixes.get(i);
            tile(playlists, Json.str(mix, "title"), Json.str(mix, "desc"), Json.str(mix, "symbol"),
                    COLOURS[i % COLOURS.length], "", () -> openMix(mix));
        }
        LinearLayout artists = rail(homes, "Explore artists");
        for (int i = 0; i < ARTISTS.length; i++) {
            String name = ARTISTS[i];
            tile(artists, name, "", "♫", COLOURS[i % COLOURS.length], "artist:" + name + ":",
                    () -> search(name, "", 0));
        }
        recent = ui.column();
        ui.add(homes, recent, 0);
        owned = ui.column();
        ui.add(homes, owned, 0);
        renderRecent();
        renderLibrary();
    }

    private LinearLayout rail(LinearLayout parent, String label) {
        ui.add(parent, ui.heading(label, 21), 17);
        HorizontalScrollView scroll = new HorizontalScrollView(app);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tiles = ui.row();
        tiles.setGravity(Gravity.TOP);
        scroll.addView(tiles, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        ui.add(parent, scroll, 9);
        return tiles;
    }

    private void tile(LinearLayout parent, String title, String subtitle, String symbol, int color, String key, Runnable click) {
        LinearLayout tile = ui.column();
        ui.pad(tile, 10, 9, 10, 8);
        tile.setBackground(ui.gradient(ui.doom ? 0xff243e2c : color, ui.panel(), 14, Design.STROKE));
        FrameLayout artFrame = new FrameLayout(app);
        ImageView image = ui.image(7);
        TextView glyph = ui.heading(symbol, 28);
        glyph.setGravity(Gravity.CENTER_VERTICAL);
        artFrame.addView(glyph, ui.frame(MATCH, MATCH, Gravity.FILL));
        image.setBackground(ui.fill(android.graphics.Color.TRANSPARENT, 7));
        artFrame.addView(image, ui.frame(MATCH, MATCH, Gravity.FILL));
        if (ui.doom) app.doom.decorateMediaTile(artFrame);
        tile.addView(artFrame, new LinearLayout.LayoutParams(MATCH, ui.dp(69)));
        TextView name = ui.text(title, 13, Design.WHITE, true);
        name.setMaxLines(2);
        ui.add(tile, name, 6);
        if (!subtitle.isEmpty()) ui.add(tile, ui.text(subtitle, 11, Design.MUTED, false), 3);
        tile.setFocusable(true);
        tile.setOnClickListener(view -> click.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(133), WRAP);
        params.rightMargin = ui.dp(8);
        parent.addView(tile, params);
        if (!key.isEmpty()) artworkTiles.add(new ArtworkTile(artFrame, image, key));
    }

    private void loadVisibleArt() {
        if (!app.current.equals("music") || tab == null || !tab.isAttachedToWindow()) return;
        for (ArtworkTile tile : artworkTiles) {
            if (tile.requested || SystemClock.elapsedRealtime() < tile.retryAfter
                    || !tile.frame.getGlobalVisibleRect(artworkVisible)) continue;
            tile.requested = true;
            String cached = art.get(tile.key);
            if (cached != null) {
                if (!cached.isEmpty()) ui.image(tile.image, cached, "", 133, 77);
                continue;
            }
            FrameLayout page = tab;
            app.fetchArtwork(() -> Json.str(Json.asObject(app.api.artwork("music-home-art", "key", tile.key)), "image"),
                    value -> {
                        art.put(tile.key, value);
                        if (app.retainsTab(page) && !value.isEmpty()) ui.image(tile.image, value, "", 133, 77);
                    }, ignored -> {
                        tile.requested = false;
                        tile.retryAfter = SystemClock.elapsedRealtime() + 30_000;
                    });
        }
    }

    private void openMix(JSONObject mix) {
        revision++;
        homes.setVisibility(View.GONE);
        toolbar.setVisibility(View.VISIBLE);
        results.removeAllViews();
        ui.add(results, ui.heading(Json.str(mix, "title"), 22), 16);
        JSONArray songs = mix.optJSONArray("songs");
        if (songs != null) for (int i = 0; i < songs.length(); i++) {
            JSONArray entry = songs.optJSONArray(i);
            if (entry == null) continue;
            String track = entry.optString(0);
            String performer = entry.optString(1);
            ui.add(results, ui.button(track + "  ·  " + performer, () -> search(track, performer, 0)), 7);
        }
    }

    private void loadLibrary() {
        if (libraryLoaded || libraryLoading) return;
        libraryLoading = true;
        app.fetchTab(tab, () -> Json.rows(app.api.get("music-tracks")), rows -> {
            libraryLoading = false;
            libraryLoaded = true;
            library = rows;
            renderLibrary();
        }, error -> {
            libraryLoading = false;
            if (owned == null) return;
            owned.removeAllViews();
            ui.add(owned, ui.heading("Our library", 21), 16);
            ui.add(owned, ui.paragraph(app.explain(error)), 6);
            ui.add(owned, ui.button("Retry library", this::loadLibrary), 6);
        });
    }

    private void renderLibrary() {
        if (owned == null) return;
        owned.removeAllViews();
        ui.add(owned, ui.heading("Our library", 21), 15);
        if (library.isEmpty()) {
            ui.add(owned, ui.paragraph(libraryLoaded ? "No tracks have been added to this library." : "Loading library…"), 7);
            return;
        }
        appendList(owned, library, 0);
    }

    private void appendList(LinearLayout parent, List<JSONObject> rows, int offset) {
        int limit = Math.min(rows.size(), offset + 30);
        for (int i = offset; i < limit; i++) {
            JSONObject track = rows.get(i);
            int index = i;
            mediaRow(parent, track, () -> start(rows, index));
        }
        if (limit < rows.size()) {
            TextView more = ui.button("More tracks", () -> {});
            more.setOnClickListener(view -> {
                parent.removeView(more);
                appendList(parent, rows, limit);
            });
            ui.add(parent, more, 8);
        }
    }

    private void search(String title, String performer, int lang) {
        query.setText(title);
        artist.setText(performer);
        language.setSelection(lang);
        search();
    }

    private void search() {
        String name = query.getText().toString().trim();
        String performer = artist.getText().toString().trim();
        int provider = source.getSelectedItemPosition();
        int lang = language.getSelectedItemPosition();
        if (name.length() < 2) { query.setError("Enter at least two characters."); return; }
        app.hideKeyboard();
        homes.setVisibility(View.GONE);
        toolbar.setVisibility(View.VISIBLE);
        results.removeAllViews();
        ui.add(results, ui.paragraph("Searching for " + name + "…"), 14);
        int request = ++revision;
        Search response = new Search();
        int jobs = (provider == 0 || provider == 1 ? 1 : 0)
                + (provider == 0 || provider == 2 ? 1 : 0)
                + ((provider == 0 || provider == 3) && lang <= 1 && !name.startsWith("https://") ? 1 : 0);
        response.pending = jobs;
        if (jobs == 0) {
            results.removeAllViews();
            ui.add(results, ui.paragraph("Select English or All languages for Audius."), 15);
            return;
        }
        if (provider == 0 || provider == 1) {
            app.fetchTab(tab, () -> {
                List<JSONObject> rows = libraryLoaded ? library : Json.rows(app.api.get("music-tracks"));
                List<JSONObject> matches = new ArrayList<>();
                String term = CatalogueRules.normalized(name);
                String artistName = CatalogueRules.normalized(performer);
                for (JSONObject row : rows) {
                    String who = CatalogueRules.normalized(Json.str(row, "artist"));
                    String words = CatalogueRules.normalized(Json.str(row, "title") + " " + who + " " + Json.str(row, "album"));
                    if (words.contains(term) && who.contains(artistName)) matches.add(row);
                }
                return matches;
            }, tracks -> complete(response, request, tracks, Collections.emptyList(), ""), error ->
                    complete(response, request, Collections.emptyList(), Collections.emptyList(), app.explain(error)));
        }
        if (provider == 0 || provider == 2) {
            String language = lang == 0 ? "" : LANGUAGES[lang].toLowerCase(Locale.ROOT);
            app.fetchTab(tab, () -> Json.asObject(app.api.get("music-saavn-search", "q", name, "artist", performer, "lang", language)),
                    payload -> complete(response, request, Json.rows(payload.optJSONArray("results")),
                            Json.rows(payload.optJSONArray("catalogue")), ""), error ->
                            complete(response, request, Collections.emptyList(), Collections.emptyList(), app.explain(error)));
        }
        if ((provider == 0 || provider == 3) && lang <= 1 && !name.startsWith("https://")) {
            app.fetchTab(tab, () -> Json.rows(Json.asObject(app.api.get("music-audio-search", "q",
                            (name + " " + performer).trim())).optJSONArray("results")),
                    tracks -> complete(response, request, tracks, Collections.emptyList(), ""), error ->
                            complete(response, request, Collections.emptyList(), Collections.emptyList(), app.explain(error)));
        }
    }

    private void complete(Search data, int request, List<JSONObject> tracks, List<JSONObject> metadata, String error) {
        if (request != revision) return;
        for (JSONObject track : tracks) {
            String url = Json.str(track, "url");
            if (MediaLinks.https(url) != null) data.tracks.putIfAbsent(url, track);
        }
        data.catalogue.addAll(metadata);
        if (!error.isEmpty()) data.error = error;
        if (--data.pending > 0) return;
        results.removeAllViews();
        if (data.tracks.isEmpty() && data.catalogue.isEmpty()) {
            ui.add(results, ui.paragraph(Json.first(data.error, "No tracks found.")), 14);
        }
        if (!data.tracks.isEmpty()) {
            ui.add(results, ui.heading("Available to play", 21), 16);
            appendList(results, new ArrayList<>(data.tracks.values()), 0);
        }
        if (!data.catalogue.isEmpty()) {
            ui.add(results, ui.heading("Catalogue matches", 21), 16);
            for (JSONObject song : data.catalogue) {
                String official = Json.str(song, "officialUrl");
                if (MediaLinks.https(official) != null) mediaRow(results, song, () -> openOfficial(official));
            }
        }
        if (!data.error.isEmpty() && (!data.tracks.isEmpty() || !data.catalogue.isEmpty())) {
            ui.add(results, ui.paragraph(data.error), 13);
        }
    }

    private void mediaRow(LinearLayout parent, JSONObject track, Runnable action) {
        LinearLayout row = ui.row();
        ui.pad(row, 8, 7, 10, 7);
        row.setBackground(ui.gradient(ui.panel(), ui.background(), 12, Design.STROKE));
        ImageView image = ui.image(7);
        row.addView(image, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        ui.image(image, Json.str(track, "thumbnail"), "", 44, 44);
        LinearLayout labels = ui.column();
        ui.pad(labels, 9, 0, 0, 0);
        ui.add(labels, ui.text(Json.str(track, "title"), 14, Design.WHITE, true), 0);
        ui.add(labels, ui.text(Json.str(track, "artist") + providerLabel(track), 12, Design.MUTED, false), 5);
        row.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.addView(ui.text(Json.str(track, "url").isEmpty() ? "↗" : "▶", 16, ui.accent(), true));
        row.setFocusable(true);
        row.setOnClickListener(view -> action.run());
        ui.add(parent, row, 7);
    }

    private String providerLabel(JSONObject track) {
        String provider = Json.str(track, "source");
        return provider.isEmpty() ? "" : "  •  " + provider;
    }

    private void openOfficial(String url) {
        try {
            app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException unavailable) {
            app.toast("No app can open this link.");
        }
    }

    private void makeControls(LinearLayout screen) {
        LinearLayout dock = ui.column();
        ui.pad(dock, 13, 7, 13, 2);
        dock.setBackground(ui.gradient(ui.doom ? 0xff273d2e : 0xff242129, ui.background(), 0, 0));
        LinearLayout nowPlaying = ui.row();
        cover = ui.image(8);
        nowPlaying.addView(cover, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));
        LinearLayout words = ui.column();
        ui.pad(words, 9, 0, 0, 0);
        trackTitle = ui.text("Nothing playing", 14, Design.WHITE, true);
        trackArtist = ui.text("", 12, Design.MUTED, false);
        ui.add(words, trackTitle, 0);
        ui.add(words, trackArtist, 4);
        nowPlaying.addView(words, new LinearLayout.LayoutParams(0, WRAP, 1));
        playPause = ui.action("▶", ui.accent(), 0, 12, () -> {
            if (player == null) { app.toast("Choose a track to play."); return; }
            if (player.isPlaying()) player.pause();
            else {
                if (player.getPlaybackState() == Player.STATE_IDLE) player.prepare();
                if (player.getPlaybackState() == Player.STATE_ENDED) player.seekTo(0);
                player.play();
            }
        });
        playPause.setContentDescription("Play or pause music");
        nowPlaying.addView(playPause);
        dock.addView(nowPlaying);

        LinearLayout progress = ui.row();
        seek = new SeekBar(app);
        seek.setMax(1000);
        seek.setEnabled(false);
        seek.setContentDescription("Music playback position");
        progress.addView(seek, new LinearLayout.LayoutParams(0, ui.dp(30), 1));
        time = ui.text("0:00", 11, Design.MUTED, false);
        progress.addView(time);
        dock.addView(progress);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean byUser) {
                if (player != null && byUser && player.getDuration() > 0) {
                    time.setText(clock(player.getDuration() * value / 1000L));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (player != null && player.getDuration() > 0) player.seekTo(player.getDuration() * bar.getProgress() / 1000L);
                seeking = false;
            }
        });
        LinearLayout buttons = ui.row();
        mini(buttons, "⏮", "Previous track", () -> { if (player != null) player.seekToPrevious(); });
        mini(buttons, "⏭", "Next track", () -> { if (player != null) player.seekToNextMediaItem(); });
        TextView shuffleButton = mini(buttons, "⇄", "Shuffle", () -> {});
        shuffleButton.setTextColor(shuffle ? ui.accent() : Design.MUTED);
        shuffleButton.setOnClickListener(view -> {
            shuffle = !shuffle;
            if (player != null) player.setShuffleModeEnabled(shuffle);
            shuffleButton.setTextColor(shuffle ? ui.accent() : Design.MUTED);
            app.toast(shuffle ? "Shuffle on" : "Shuffle off");
        });
        TextView repeatButton = mini(buttons, "↻", "Repeat track", () -> {});
        repeatButton.setTextColor(repeat ? ui.accent() : Design.MUTED);
        repeatButton.setOnClickListener(view -> {
            repeat = !repeat;
            if (player != null) player.setRepeatMode(repeat ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
            repeatButton.setTextColor(repeat ? ui.accent() : Design.MUTED);
            app.toast(repeat ? "Repeat on" : "Repeat off");
        });
        dock.addView(buttons);
        screen.addView(dock, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private TextView mini(LinearLayout buttons, String icon, String label, Runnable click) {
        TextView button = ui.action(icon, Design.WHITE, 0, 10, click);
        button.setContentDescription(label);
        ui.pad(button, 0, 0, 0, 0);
        buttons.addView(button, new LinearLayout.LayoutParams(0, ui.dp(42), 1));
        return button;
    }

    private void start(List<JSONObject> items, int index) {
        JSONObject item = items.get(index);
        if (MediaLinks.https(Json.str(item, "url")) == null) {
            app.toast("This track has no playable audio source.");
            return;
        }
        List<JSONObject> valid = new ArrayList<>();
        int selected = 0;
        for (JSONObject track : items) {
            if (MediaLinks.https(Json.str(track, "url")) == null) continue;
            if (track == item) selected = valid.size();
            valid.add(track);
        }
        queue = valid;
        if (player == null) createPlayer();
        List<MediaItem> media = new ArrayList<>();
        for (JSONObject track : queue) media.add(MediaItem.fromUri(Json.str(track, "url")));
        player.setMediaItems(media, selected, 0L);
        player.setShuffleModeEnabled(shuffle);
        player.setRepeatMode(repeat ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
        player.prepare();
        player.play();
        animateSeek();
    }

    private void createPlayer() {
        player = new ExoPlayer.Builder(app).setMediaSourceFactory(
                new DefaultMediaSourceFactory(new OkHttpDataSource.Factory(app.api.media))).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true);
        player.setHandleAudioBecomingNoisy(true);
        player.addListener(new Player.Listener() {
            @Override public void onMediaItemTransition(MediaItem item, int reason) {
                int index = player.getCurrentMediaItemIndex();
                if (item == null || index < 0 || index >= queue.size()) return;
                now = queue.get(index);
                syncControls();
            }

            @Override public void onIsPlayingChanged(boolean playing) {
                if (playing && now != null) remember(now);
                syncControls();
            }

            @Override public void onPlayerError(PlaybackException error) {
                if (app.current.equals("music")) app.toast("This recording could not play. Try another recording.");
                syncControls();
            }
        });
    }

    private void syncControls() {
        if (!app.current.equals("music") || playPause == null) return;
        trackTitle.setText(now == null ? "Nothing playing" : Json.str(now, "title"));
        trackArtist.setText(now == null ? "" : Json.str(now, "artist"));
        boolean playing = player != null && player.isPlaying();
        playPause.setText(playing ? "Ⅱ" : "▶");
        playPause.setContentDescription(playing ? "Pause music" : "Play music");
        String image = now == null ? "" : Json.str(now, "thumbnail");
        if (!image.equals(cover.getTag())) {
            ui.image(cover, image, "", 40, 40);
            cover.setTag(image);
        }
    }

    private void animateSeek() {
        if (timer != null) app.main.removeCallbacks(timer);
        timer = new Runnable() {
            @Override public void run() {
                if (!app.current.equals("music") || player == null) return;
                long position = player.getCurrentPosition();
                long duration = player.getDuration();
                seek.setEnabled(duration > 0);
                if (!seeking) {
                    seek.setProgress(duration > 0 ? (int) (1000L * position / duration) : 0);
                    time.setText(clock(position) + (duration > 0 ? " / " + clock(duration) : ""));
                }
                app.main.postDelayed(this, 450);
            }
        };
        app.main.post(timer);
    }

    private String clock(long millis) {
        long seconds = Math.max(0, millis / 1000L);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private String recentKey() { return "music:" + PlaybackProgress.scope(app.identity); }

    private List<JSONObject> recent() {
        try { return Json.rows(new JSONArray(app.prefs.getString(recentKey(), "[]"))); }
        catch (Exception ignored) { return new ArrayList<>(); }
    }

    private void remember(JSONObject item) {
        List<JSONObject> list = recent();
        list.removeIf(row -> Json.str(row, "title").equals(Json.str(item, "title"))
                && Json.str(row, "artist").equals(Json.str(item, "artist")));
        JSONObject snapshot = Json.object("title", Json.str(item, "title"), "artist", Json.str(item, "artist"),
                "thumbnail", Json.str(item, "thumbnail"));
        list.add(0, snapshot);
        app.prefs.edit().putString(recentKey(), new JSONArray(list.subList(0, Math.min(12, list.size()))).toString()).apply();
        if (app.current.equals("music")) renderRecent();
    }

    private void renderRecent() {
        if (recent == null) return;
        recent.removeAllViews();
        List<JSONObject> items = recent();
        if (items.isEmpty()) return;
        LinearLayout top = ui.row();
        top.addView(ui.heading("Recently played", 21), new LinearLayout.LayoutParams(0, WRAP, 1));
        top.addView(ui.action("Clear", ui.accent(), 0, 8, () -> {
            app.prefs.edit().remove(recentKey()).apply();
            renderRecent();
        }));
        ui.add(recent, top, 16);
        for (JSONObject item : items) mediaRow(recent, item,
                () -> search(Json.str(item, "title"), Json.str(item, "artist"), 0));
    }

    void pause() { if (player != null) player.pause(); }

    void reset() {
        app.invalidateTab("music");
        revision++;
        if (timer != null) app.main.removeCallbacks(timer);
        if (player != null) {
            player.release();
            player = null;
        }
        now = null;
        library = Collections.emptyList();
        libraryLoaded = false;
        libraryLoading = false;
        queue = Collections.emptyList();
    }

    private static final class ArtworkTile {
        final View frame;
        final ImageView image;
        final String key;
        boolean requested;
        long retryAfter;

        ArtworkTile(View frame, ImageView image, String key) {
            this.frame = frame;
            this.image = image;
            this.key = key;
        }
    }

    private static final class Search {
        final Map<String, JSONObject> tracks = new LinkedHashMap<>();
        final List<JSONObject> catalogue = new ArrayList<>();
        int pending;
        String error = "";
    }
}
