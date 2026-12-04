package cu.us.dekhopur;

import android.graphics.Color;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static cu.us.dekhopur.CatalogueRules.*;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class CatalogueScreens {
    private static final List<String> CATEGORIES = Arrays.asList("All", "Movies", "Series", "Anime",
            "Hindi anime", "Donghua", "Indian movies", "Hollywood", "Marvel", "DC");
    private static final String[] FEATURED = {"tmdb-tv-127532", "tmdb-tv-85937", "tmdb-tv-1429",
            "tmdb-tv-37854", "tmdb-tv-31910", "tmdb-tv-95479", "tmdb-tv-114410", "tmdb-tv-13916", "tmdb-tv-30984"};
    private final MainActivity app;
    private final Design ui;
    private final Map<String, JSONObject> titleArt = new HashMap<>();
    private final JSONObject pinned;
    private List<JSONObject> catalogue = Collections.emptyList();
    private JSONObject discovery = new JSONObject();
    private long loadedAt = Long.MIN_VALUE;
    private Browse browse;
    private final RecyclerView.RecycledViewPool railPool = new RecyclerView.RecycledViewPool();

    CatalogueScreens(MainActivity app) {
        this.app = app;
        ui = app.ui;
        JSONObject art = new JSONObject();
        try (InputStream stream = app.getAssets().open("hero_art.json")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = stream.read(buffer)) != -1) bytes.write(buffer, 0, n);
            art = new JSONObject(bytes.toString("UTF-8"));
        } catch (Exception ignored) {}
        pinned = art;
    }

    void clear() {
        catalogue = Collections.emptyList();
        discovery = new JSONObject();
        titleArt.clear();
        railPool.clear();
        browse = null;
        loadedAt = Long.MIN_VALUE;
    }

    boolean restoreSection(String route) {
        if (route.equals("browse") || route.equals("search")) {
            if (browse != null) browse.show();
            else browse("All", route.equals("search"));
        } else if (route.equals("saved") || route.equals("continue")) {
            saved(route.equals("continue"));
        } else {
            return false;
        }
        return true;
    }

    private void load(Consumer<List<JSONObject>> ready, Runnable retry) {
        if (loadedAt != Long.MIN_VALUE && SystemClock.elapsedRealtime() - loadedAt < 600_000L) {
            ready.accept(catalogue);
            return;
        }
        if (catalogue.isEmpty()) app.loading("Loading catalogue…");
        else ready.accept(catalogue);
        app.fetch(() -> Json.rows(app.api.get("titles", "compact", "1", "rev", "18")), rows -> {
            boolean hadRows = !catalogue.isEmpty();
            loadedAt = SystemClock.elapsedRealtime();
            catalogue = rows;
            if (!hadRows) ready.accept(rows);
        }, err -> {
            if (err instanceof DekhopurApi.Failure && ((DekhopurApi.Failure) err).status == 401) app.expired();
            else if (catalogue.isEmpty()) app.retry(err, retry, null);
        });
    }

    void home() {
        app.shell("home", null);
        load(this::homeContent, this::home);
    }

    private void homeContent(List<JSONObject> rows) {
        LinearLayout feed = ui.column();
        ui.pad(feed, 0, 0, 0, 14);
        app.setBody(ui.scroll(feed));
        Map<String, JSONObject> index = new HashMap<>();
        for (JSONObject title : rows) index.put(id(title), title);
        List<JSONObject> featured = new ArrayList<>();
        for (String key : FEATURED) if (index.containsKey(key)) featured.add(index.get(key));
        if (featured.isEmpty()) featured.addAll(rows.subList(0, Math.min(6, rows.size())));
        if (!featured.isEmpty()) new Hero(feed, featured).show();
        else {
            LinearLayout empty = ui.column();
            ui.pad(empty, 16, 28, 16, 20);
            ui.add(empty, ui.heading("Explore Dekhopur", 31), 0);
            ui.add(empty, ui.paragraph("The catalogue has no titles yet."), 10);
            ui.add(feed, empty, 0);
        }

        if (ui.doom) app.doom.addEvent(feed);
        LinearLayout filters = chips(feed);
        for (String genre : Arrays.asList("Action", "Romance", "Comedy", "Horror")) {
            chip(filters, genre, false, () -> {
                browse = new Browse("All", false);
                browse.genre = genre;
                browse.show();
            });
        }
        for (String name : Arrays.asList("All", "Movies", "Series", "Anime", "Indian movies", "Hindi anime")) {
            chip(filters, name, false, () -> browse(name, false));
        }

        LinearLayout resume = ui.column();
        ui.add(feed, resume, 0);
        app.fetch(() -> PlaybackProgress.history(app), list -> {
            if (!list.isEmpty()) rail(resume, "Continue Watching", list, false, true, () -> saved(true));
        }, ignored -> {});

        LinearLayout trending = ui.column();
        ui.add(feed, trending, 0);
        Consumer<JSONObject> rankings = ranks -> {
            trending.removeAllViews();
            List<JSONObject> movies = ranked(index, ranks.optJSONArray("movies"), "tmdb-movie-");
            List<JSONObject> anime = ranked(index, ranks.optJSONArray("anime"), "tmdb-tv-");
            List<JSONObject> popular = ranked(index, ranks.optJSONArray("popularAnime"), "tmdb-tv-");
            if (movies.size() < 5) movies = select(rows, "Movies").stream()
                    .filter(x -> title(x).matches("(?i)Avengers.*|Spider-Man.*|The Dark Knight.*|Interstellar|Inception|K.G.F.*|RRR|Deadpool.*|Dune.*|Pathaan|Jawan|Avatar.*|Captain Marvel|Iron Man.*|Thor.*"))
                    .collect(Collectors.toList());
            if (anime.size() < 5) anime = featured.stream().filter(CatalogueRules::anime).collect(Collectors.toList());
            rail(trending, movies.size() < 10 ? "Top Movies" : "Top 10 Movies", movies, true, false, null);
            rail(trending, "Trending Anime", anime, false, false, null);
            rail(trending, "Popular Anime", popular, false, false, null);
        };
        rankings.accept(discovery);
        app.fetch(() -> Json.asObject(app.api.get("home-discovery")), result -> {
            discovery = result;
            rankings.accept(result);
        }, ignored -> {});
        rail(feed, "Marvel", select(rows, "Marvel"), false, false, () -> browse("Marvel", false));
        List<JSONObject> recent = new ArrayList<>(rows);
        recent.sort(Comparator.comparingLong((JSONObject x) -> x.optLong("created_at")).reversed());
        rail(feed, "Recently added", recent, false, false, () -> {
            browse = new Browse("All", false);
            browse.order = "Recently added";
            browse.show();
        });
        rail(feed, "Movies to watch", select(rows, "Movies"), false, false, () -> browse("Movies", false));
        rail(feed, "Anime collection", select(rows, "Anime"), false, false, () -> browse("Anime", false));
        rail(feed, "Best of Bollywood", select(rows, "Indian movies"), false, false, () -> browse("Indian movies", false));
        rail(feed, "Hollywood blockbusters", select(rows, "Hollywood"), false, false, () -> browse("Hollywood", false));
        rail(feed, "DC universe", select(rows, "DC"), false, false, () -> browse("DC", false));
        for (int i = 0; i < GENRES.length; i++) {
            String genre = GENRES[i][0];
            String label = new String[]{"Action and thrillers", "Romance and drama", "Comedy favourites", "Horror and supernatural"}[i];
            rail(feed, label, rows.stream().filter(x -> genre(x, genre)).collect(Collectors.toList()), false, false, null);
        }
        rail(feed, "Binge-worthy series", select(rows, "Series"), false, false, () -> browse("Series", false));
        rail(feed, "Hindi anime", select(rows, "Hindi anime"), false, false, () -> browse("Hindi anime", false));
        TextView attribution = ui.text("This product uses the TMDB API but is not endorsed or certified by TMDB.", 11, 0xffaaa4ad, false);
        ui.pad(attribution, 16, 4, 16, 0);
        ui.add(feed, attribution, 19);
    }

    private List<JSONObject> ranked(Map<String, JSONObject> rows, JSONArray ranks, String prefix) {
        List<JSONObject> output = new ArrayList<>();
        if (ranks != null) for (int i = 0; i < ranks.length(); i++) {
            JSONObject item = rows.get(prefix + ranks.optInt(i));
            if (item != null) output.add(item);
        }
        return output;
    }

    private List<JSONObject> select(List<JSONObject> rows, String category) {
        return rows.stream().filter(x -> category(x, category)).collect(Collectors.toList());
    }

    void browse(String category, boolean search) {
        browse = new Browse(category, search);
        browse.show();
    }

    void saved(boolean history) {
        String name = history ? "Continue Watching" : "My List";
        app.shell(history ? "continue" : "saved", this::home);
        app.loading("Loading " + name + "…");
        app.fetch(() -> history ? PlaybackProgress.history(app) : Json.rows(app.api.get("mylist")), rows -> {
            LinearLayout content = ui.column();
            ui.pad(content, 12, 12, 12, 8);
            ui.add(content, ui.heading(name, 29), 4);
            if (rows.isEmpty()) {
                ui.add(content, ui.paragraph(history ? "Titles you start watching will appear here."
                        : "Add titles from their details to build your list."), 14);
                ui.add(content, ui.button("Explore the catalogue", () -> browse("All", false)), 14);
            } else {
                RecyclerView view = grid(rows, history, t -> { if (history) resume(t); else detail(t, () -> saved(false)); });
                content.addView(view, new LinearLayout.LayoutParams(MATCH, 0, 1));
            }
            app.setBody(content);
        }, error -> app.retry(error, () -> saved(history), null));
    }

    private void resume(JSONObject item) {
        app.player.open(item, item, () -> saved(true));
    }

    private LinearLayout chips(LinearLayout parent) {
        HorizontalScrollView scroll = new HorizontalScrollView(app);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = ui.row();
        ui.pad(row, 14, 0, 8, 0);
        scroll.addView(row, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        ui.add(parent, scroll, 6);
        return row;
    }

    private void chip(LinearLayout row, String label, boolean selected, Runnable action) {
        TextView value = ui.action(label, selected ? ui.accent() : Design.WHITE,
                selected ? (ui.doom ? 0x2562db8e : 0x28ff587c) : 0x0fffffff, 32, action);
        value.setSelected(selected);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP, ui.dp(44));
        params.rightMargin = ui.dp(8);
        row.addView(value, params);
    }

    private void rail(LinearLayout parent, String label, List<JSONObject> items, boolean ranked,
                      boolean resume, Runnable viewAll) {
        if (items.isEmpty()) return;
        if (ui.doom) label = switch (label) {
            case "Top 10 Movies" -> "Doom’s Top 10";
            case "Top Movies" -> "Doom’s Selection";
            case "Popular Anime" -> "The Anime Archives";
            case "Trending Anime" -> "Trending in the Multiverse";
            default -> label;
        };
        LinearLayout header = ui.row();
        ui.pad(header, 15, 0, 12, 0);
        header.addView(ui.heading(label, 20), new LinearLayout.LayoutParams(0, WRAP, 1));
        if (viewAll != null) header.addView(ui.action("View all ›", ui.accent(), 0, 8, viewAll));
        ui.add(parent, header, 16);
        RecyclerView list = new RecyclerView(app);
        list.setClipToPadding(false);
        ui.pad(list, 11, 0, 10, 0);
        list.setLayoutManager(new LinearLayoutManager(app, LinearLayoutManager.HORIZONTAL, false));
        if (!ranked && !resume) list.setRecycledViewPool(railPool);
        List<JSONObject> visible = items.subList(0, Math.min(items.size(), ranked ? 10 : 18));
        list.setAdapter(new Cards(visible, true, ranked, resume, t -> {
            if (resume) app.player.open(t, t, this::home);
            else detail(t, this::home);
        }));
        ui.add(parent, list, 4);
    }

    private RecyclerView grid(List<JSONObject> items, boolean resume, Consumer<JSONObject> action) {
        RecyclerView results = new RecyclerView(app);
        int columns = Math.max(2, Math.min(7, app.getResources().getConfiguration().screenWidthDp / 118));
        results.setLayoutManager(new GridLayoutManager(app, columns));
        results.setAdapter(new Cards(items, false, false, resume, action));
        results.setClipToPadding(false);
        ui.pad(results, 2, 4, 2, 6);
        return results;
    }

    static String fallback(JSONObject item) {
        return DekhopurApi.SITE + "/poster?v=7&id=" + android.net.Uri.encode(id(item))
                + "&title=" + android.net.Uri.encode(title(item));
    }

    static String poster(JSONObject item) {
        String source = Json.str(item, "poster_url");
        if (id(item).matches("yt-movie-bw-(baahubali-1|baahubali-2|leo)")
                || source.contains("placehold.co") || source.contains("via.placeholder.com")
                || source.startsWith("/poster") || source.isEmpty()) return fallback(item);
        if (source.startsWith("/")) return DekhopurApi.SITE + source;
        return source.startsWith("https://") ? source.replace("/t/p/w500/", "/t/p/w342/") : fallback(item);
    }

    private final class Cards extends RecyclerView.Adapter<Cards.Holder> {
        List<JSONObject> items;
        final boolean rail;
        final boolean ranked;
        final boolean resume;
        final Consumer<JSONObject> onClick;

        Cards(List<JSONObject> items, boolean rail, boolean ranked, boolean resume, Consumer<JSONObject> onClick) {
            this.items = new ArrayList<>(items);
            this.rail = rail;
            this.ranked = ranked;
            this.resume = resume;
            this.onClick = onClick;
        }

        @Override public int getItemCount() { return items.size(); }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            LinearLayout card = ui.column();
            card.setFocusable(true);
            ui.pad(card, 4, 4, 4, 5);
            card.setLayoutParams(new RecyclerView.LayoutParams(rail ? ui.dp(ranked ? 140 : 114) : MATCH, WRAP));
            FrameLayout art = new FrameLayout(app);
            ImageView image = ui.image(8);
            art.addView(image, ui.frame(MATCH, MATCH, Gravity.FILL));
            TextView rank = ui.heading("", 44);
            if (ranked) {
                rank.setShadowLayer(ui.dp(5), 0, ui.dp(2), Color.BLACK);
                ui.pad(rank, 5, 0, 0, 1);
                art.addView(rank, ui.frame(WRAP, WRAP, Gravity.START | Gravity.BOTTOM));
            }
            int height = rail ? 150 : Math.min(225, Math.round((app.getResources().getConfiguration().screenWidthDp
                    / (float) Math.max(2, Math.min(7, app.getResources().getConfiguration().screenWidthDp / 118)) - 13) * 1.48f));
            card.addView(art, new LinearLayout.LayoutParams(MATCH, ui.dp(height)));
            TextView caption = ui.text("", 12, Design.WHITE, true);
            caption.setMaxLines(2);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            ui.add(card, caption, 6);
            TextView time = ui.text("", 11, ui.accent(), false);
            if (resume) ui.add(card, time, 4);
            return new Holder(card, image, caption, rank, time, height);
        }

        @Override public void onBindViewHolder(Holder holder, int index) {
            JSONObject item = items.get(index);
            ui.image(holder.image, poster(item), fallback(item), 142, holder.height);
            holder.caption.setText(title(item));
            if (ranked) holder.rank.setText(String.valueOf(index + 1));
            if (resume) holder.time.setText(PlaybackProgress.label(item));
            holder.itemView.setContentDescription(title(item) + (resume ? ", " + PlaybackProgress.label(item) : ""));
            holder.itemView.setOnClickListener(view -> onClick.accept(item));
        }

        @Override public void onViewRecycled(Holder holder) {
            com.bumptech.glide.Glide.with(holder.image).clear(holder.image);
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView image;
            final TextView caption;
            final TextView rank;
            final TextView time;
            final int height;

            Holder(View view, ImageView image, TextView caption, TextView rank, TextView time, int height) {
                super(view);
                this.image = image;
                this.caption = caption;
                this.rank = rank;
                this.time = time;
                this.height = height;
            }
        }
    }

    private final class Hero {
        final LinearLayout parent;
        final List<JSONObject> featured;
        final FrameLayout frame = new FrameLayout(app);
        final ImageView image = ui.image(0);
        final ImageView logo = ui.image(0);
        final TextView title = ui.heading("", 34);
        final TextView tagline = ui.paragraph("");
        final LinearLayout dots = ui.row();
        int position;
        int request;
        Runnable timer;

        Hero(LinearLayout parent, List<JSONObject> featured) {
            this.parent = parent;
            this.featured = featured;
        }

        void show() {
            int height = Math.min(348, Math.max(270, (int) (.75 * app.getResources().getConfiguration().screenWidthDp)));
            frame.addView(image, ui.frame(MATCH, MATCH, Gravity.FILL));
            View fade = new View(app);
            fade.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x1109090d, 0x0609090d, 0xaa09090d, ui.background()}));
            frame.addView(fade, ui.frame(MATCH, MATCH, Gravity.FILL));
            LinearLayout words = ui.column();
            ui.pad(words, 18, 0, 18, 10);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setShadowLayer(ui.dp(8), 0, 0, Color.BLACK);
            logo.setScaleType(ImageView.ScaleType.FIT_START);
            logo.setBackground(null);
            words.addView(logo, new LinearLayout.LayoutParams(ui.dp(230), ui.dp(61)));
            ui.add(words, title, 0);
            tagline.setMaxLines(2);
            ui.add(words, tagline, 5);
            TextView play = ui.action("▶  Play", Color.BLACK, 0xfff6f3f5, 24,
                    () -> detail(featured.get(position), CatalogueScreens.this::home));
            LinearLayout.LayoutParams playSize = new LinearLayout.LayoutParams(WRAP, ui.dp(45));
            playSize.topMargin = ui.dp(9);
            words.addView(play, playSize);
            ui.add(words, dots, 4);
            frame.addView(words, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
            parent.addView(frame, new LinearLayout.LayoutParams(MATCH, ui.dp(height)));
            frame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    if (timer != null) app.main.removeCallbacks(timer);
                }
            });
            paint();
        }

        void paint() {
            JSONObject item = featured.get(position);
            int render = ++request;
            title.setText(title(item));
            logo.setVisibility(View.GONE);
            title.setVisibility(View.VISIBLE);
            JSONObject art = pinned.optJSONObject(id(item));
            String source = art == null ? poster(item) : Json.first(Json.str(art, "fallback"), poster(item));
            ui.image(image, source, poster(item), 720, 380);
            tagline.setText(Json.first(CatalogueRules.year(item),
                    anime(item) ? "Anime" : episodic(item) ? "Series" : "Movie"));
            if (titleArt.containsKey(id(item))) {
                showArt(item, titleArt.get(id(item)));
            } else {
                app.fetch(() -> Json.asObject(app.api.get("home-art", "id", id(item))), result -> {
                    titleArt.put(id(item), result);
                    if (render == request && frame.isAttachedToWindow()) showArt(item, result);
                }, ignored -> {});
            }
            dots.removeAllViews();
            for (int i = 0; i < featured.size(); i++) {
                int index = i;
                TextView dot = ui.action(i == position ? "●" : "•", i == position ? ui.accent() : Design.MUTED,
                        0, 12, () -> { position = index; paint(); });
                dot.setContentDescription("Featured title " + (i + 1) + " of " + featured.size());
                dot.setSelected(i == position);
                ui.pad(dot, 0, 0, 0, 0);
                int width = Math.min(38, Math.max(23, (app.getResources().getConfiguration().screenWidthDp - 42) / featured.size()));
                dots.addView(dot, new LinearLayout.LayoutParams(ui.dp(width), ui.dp(34)));
            }
            if (timer != null) app.main.removeCallbacks(timer);
            timer = () -> {
                if (frame.isShown() && app.current.equals("home") && app.hasWindowFocus()
                        && app.viewport.isShown()) {
                    position = (position + 1) % featured.size();
                    paint();
                } else if (frame.isAttachedToWindow()) {
                    app.main.postDelayed(timer, 7200);
                }
            };
            if (ui.motion() && featured.size() > 1) app.main.postDelayed(timer, 7200);
        }

        private void showArt(JSONObject item, JSONObject data) {
            JSONObject preset = Json.asObject(pinned.optJSONObject(id(item)));
            String src = Json.first(Json.str(preset, "url"), Json.str(data, "portrait"), Json.str(data, "url"), poster(item));
            ui.image(image, src, Json.first(Json.str(preset, "fallback"), poster(item)), 720, 420);
            String mark = Json.str(data, "logo");
            if (mark.startsWith("https://")) {
                logo.setVisibility(View.VISIBLE);
                com.bumptech.glide.Glide.with(logo).load(mark).fitCenter().into(logo);
                logo.setContentDescription(title(item));
                title.setVisibility(View.GONE);
            }
            JSONArray genres = data.optJSONArray("genres");
            List<String> metadata = new ArrayList<>();
            String year = Json.first(Json.str(data, "year"), CatalogueRules.year(item));
            if (!year.isEmpty()) metadata.add(year);
            if (genres != null) for (int i = 0; i < Math.min(3, genres.length()); i++) metadata.add(genres.optString(i));
            if (!metadata.isEmpty()) tagline.setText(String.join("  •  ", metadata));
        }
    }

    private final class Browse {
        final boolean search;
        String type;
        String order = "Catalogue order";
        String genre = "All genres";
        String language = "All languages";
        String year = "Any year";
        String query = "";
        String next = "";
        private int revision;
        private int filterRevision;
        private Runnable debounce;
        private boolean fetching;
        private final List<JSONObject> bulk = new ArrayList<>();
        private List<JSONObject> base = Collections.emptyList();
        private Cards adapter;
        private RecyclerView results;
        private TextView message;
        private TextView more;
        private LinearLayout chips;
        private int renderedPage;

        Browse(String type, boolean search) { this.type = type; this.search = search; }

        void show() {
            app.shell(search ? "search" : "browse", CatalogueScreens.this::home);
            load(this::render, this::show);
        }

        private void render(List<JSONObject> rows) {
            base = rows;
            renderedPage = app.generation;
            LinearLayout panel = ui.column();
            LinearLayout heading = ui.row();
            ui.pad(heading, 14, 8, 12, 2);
            heading.addView(ui.heading(search ? "Search" : "Explore the catalogue", 24),
                    new LinearLayout.LayoutParams(0, WRAP, 1));
            heading.addView(ui.action("Filters", ui.accent(), 0x12ffffff, 21, this::filters));
            panel.addView(heading);
            LinearLayout searchBar = ui.column();
            ui.pad(searchBar, 14, 0, 14, 0);
            EditText field = ui.field("Search catalogue", query, 100, false);
            field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            ui.add(searchBar, field, 5);
            ui.add(panel, searchBar, 0);
            chips = chips(panel);
            paintChips();
            message = ui.paragraph("");
            ui.pad(message, 15, 0, 15, 0);
            ui.add(panel, message, 8);
            results = grid(Collections.emptyList(), false, t -> detail(t, this::show));
            adapter = (Cards) results.getAdapter();
            panel.addView(results, new LinearLayout.LayoutParams(MATCH, 0, 1));
            more = ui.action("Load more anime", ui.accent(), 0, 10, () -> fetchBulk(false));
            ui.add(panel, more, 1);
            results.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(RecyclerView view, int dx, int dy) {
                    if (dy > 0 && !view.canScrollVertically(1) && !next.isEmpty()) fetchBulk(false);
                }
            });
            field.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence newText, int start, int before, int count) {
                    query = newText.toString();
                    update(240);
                }
                @Override public void afterTextChanged(Editable text) {}
            });
            field.setOnEditorActionListener((view, action, event) -> {
                app.hideKeyboard();
                update(0);
                return true;
            });
            app.setBody(panel);
            panel.setFocusableInTouchMode(true);
            panel.requestFocus();
            update(0);
        }

        private void paintChips() {
            chips.removeAllViews();
            for (String name : CATEGORIES) chip(chips, name, name.equals(type), () -> {
                type = name;
                paintChips();
                update(0);
            });
        }

        private void update(int delay) {
            if (debounce != null) app.main.removeCallbacks(debounce);
            revision++;
            filterRevision++;
            bulk.clear();
            next = "";
            fetching = false;
            int screen = renderedPage;
            debounce = () -> {
                if (screen != app.generation) return;
                apply(true);
                if (shouldFetch()) fetchBulk(true);
            };
            app.main.postDelayed(debounce, delay);
        }

        private boolean shouldFetch() {
            return genre.equals("All genres") && language.equals("All languages")
                    && (type.equals("Anime") || type.equals("All") && query.trim().length() >= 3)
                    && (query.trim().isEmpty() || query.trim().length() >= 3);
        }

        private void fetchBulk(boolean initial) {
            if (fetching || !shouldFetch() || !initial && next.isEmpty()) return;
            fetching = true;
            int ticket = revision;
            String term = query.trim();
            String cursor = initial ? "" : next;
            apply(false);
            app.fetch(() -> Json.asObject(app.api.get("bulk-anime", "q", term, "after", cursor)), result -> {
                if (ticket != revision) return;
                fetching = false;
                bulk.addAll(Json.rows(result.optJSONArray("rows")));
                next = Json.str(result, "next");
                apply(false);
            }, err -> {
                if (ticket != revision) return;
                fetching = false;
                apply(false);
                more.setVisibility(View.VISIBLE);
                more.setText("Retry anime catalogue");
                more.setOnClickListener(view -> fetchBulk(initial));
            });
        }

        private void apply(boolean reset) {
            int filterTicket = ++filterRevision;
            String term = normalized(query);
            String category = type;
            String requestedGenre = genre;
            String originalLanguage = language;
            String requestedYear = year;
            String sort = order;
            List<JSONObject> extra = new ArrayList<>(bulk);
            List<JSONObject> catalogueRows = base;
            showLoadMore();
            app.fetch(() -> {
                Map<String, JSONObject> matched = new LinkedHashMap<>();
                for (List<JSONObject> list : Arrays.asList(catalogueRows, extra)) {
                    for (JSONObject row : list) {
                        if (!category(row, category) || !genre(row, requestedGenre)) continue;
                        if (!originalLanguage.equals("All languages")
                                && !originalLanguage.equals(Json.str(row, "original_language"))) continue;
                        if (!requestedYear.equals("Any year") && !requestedYear.equals(year(row))) continue;
                        if (score(row, term) >= 10_000) continue;
                        String key = normalized(title(row)) + "/" + year(row);
                        matched.putIfAbsent(key, row);
                    }
                }
                List<JSONObject> wanted = new ArrayList<>(matched.values());
                if (!term.isEmpty()) wanted.sort(Comparator.comparingInt(x -> score(x, term)));
                else if (sort.equals("Title A–Z")) wanted.sort(Comparator.comparing(x -> title(x).toLowerCase(Locale.ROOT)));
                else if (sort.equals("Recently added")) wanted.sort(Comparator.comparingLong((JSONObject x) -> x.optLong("created_at")).reversed());
                else if (sort.equals("Newest release")) wanted.sort(Comparator.comparing(CatalogueRules::year).reversed());
                return wanted;
            }, wanted -> {
                if (filterTicket != filterRevision) return;
                adapter.items = wanted;
                adapter.notifyDataSetChanged();
                if (reset && !wanted.isEmpty()) results.scrollToPosition(0);
                message.setText(wanted.isEmpty() ? fetching ? "Searching anime…" : "No titles match your filters."
                        : wanted.size() + (wanted.size() == 1 ? " title" : " titles"));
            }, error -> message.setText(app.explain(error)));
        }

        private void showLoadMore() {
            more.setVisibility(!next.isEmpty() || fetching ? View.VISIBLE : View.GONE);
            more.setText(fetching ? "Loading anime…" : "Load more anime");
            more.setEnabled(!fetching);
            more.setOnClickListener(view -> fetchBulk(false));
        }

        private void filters() {
            LinearLayout form = ui.column();
            ui.pad(form, 19, 4, 19, 10);
            List<String> genres = Arrays.asList("All genres", "Action", "Romance", "Comedy", "Horror");
            List<String> languages = Arrays.asList("All languages", "hi", "en", "ja", "zh", "ta", "te", "ko", "ml", "pa", "kn");
            List<String> languageLabels = Arrays.asList("All languages", "Hindi", "English", "Japanese",
                    "Chinese", "Tamil", "Telugu", "Korean", "Malayalam", "Punjabi", "Kannada");
            List<String> years = new ArrayList<>(base.stream().map(CatalogueRules::year).filter(y -> !y.isEmpty())
                    .distinct().sorted(Collections.reverseOrder()).collect(Collectors.toList()));
            years.add(0, "Any year");
            List<String> orders = Arrays.asList("Catalogue order", "Recently added", "Newest release", "Title A–Z");
            android.widget.Spinner genresView = filterRow(form, "Genre", genres, genres.indexOf(genre));
            android.widget.Spinner langView = filterRow(form, "Original language", languageLabels, languages.indexOf(language));
            android.widget.Spinner yearsView = filterRow(form, "Release year", years, years.indexOf(year));
            android.widget.Spinner orderView = filterRow(form, "Sort by", orders, orders.indexOf(order));
            new android.app.AlertDialog.Builder(app).setTitle("Browse filters").setView(ui.scroll(form))
                    .setNeutralButton("Clear filters", (dialog, which) -> {
                        genre = "All genres";
                        language = "All languages";
                        order = "Catalogue order";
                        year = "Any year";
                        update(0);
                    }).setNegativeButton("Cancel", null).setPositiveButton("Apply", (dialog, which) -> {
                        genre = genres.get(genresView.getSelectedItemPosition());
                        language = languages.get(langView.getSelectedItemPosition());
                        order = orders.get(orderView.getSelectedItemPosition());
                        year = years.get(yearsView.getSelectedItemPosition());
                        update(0);
                    }).show();
        }

        private android.widget.Spinner filterRow(LinearLayout form, String label, List<String> options, int index) {
            ui.add(form, ui.text(label, 13, Design.WHITE, true), 10);
            var spinner = ui.selector(options);
            spinner.setSelection(Math.max(0, index));
            spinner.setContentDescription(label);
            ui.add(form, spinner, 5);
            return spinner;
        }
    }

    void detail(JSONObject item, Runnable returnTo) {
        TitleDetails.show(app, item, returnTo);
    }
}
