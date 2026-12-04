package cu.us.dekhopur;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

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
import java.text.NumberFormat;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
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
    private static final CategoryCover[] BROWSE_COVERS = {
            new CategoryCover("Marvel", "Marvel", "tmdb-movie-299534", 0xffb91c32),
            new CategoryCover("Anime", "Anime", "tmdb-tv-127532", 0xff5145a6),
            new CategoryCover("Movies", "Movies", "tmdb-movie-693134", 0xff176479),
            new CategoryCover("DC", "DC", "tmdb-movie-155", 0xff153b78),
            new CategoryCover("Bollywood", "Indian movies", "tmdb-movie-1291608", 0xffa74b20),
            new CategoryCover("Hollywood", "Hollywood", "tmdb-movie-157336", 0xff78612a),
            new CategoryCover("Recently added", "Recent", "", 0xff534187),
            new CategoryCover("All titles", "All", "tmdb-tv-1429", 0xff41414b)
    };
    private final MainActivity app;
    private final Design ui;
    private final Map<String, JSONObject> titleArt = new HashMap<>();
    private final Set<String> loadingTitleArt = new HashSet<>();
    private final JSONObject pinned;
    private final BrowseDiscovery browseDiscovery;
    private CatalogueSnapshot catalogue;
    private final Map<FrameLayout, Consumer<CatalogueSnapshot>> catalogueObservers = new LinkedHashMap<>();
    private volatile int catalogueVersion;
    private boolean diskChecked;
    private boolean catalogueLoading;
    private long retryAfter;
    private JSONObject discovery;
    private boolean discoveryLoading;
    private Integer importedAnime;
    private boolean countingAnime;
    private Browse browsing;
    private Browse searching;
    private HomeFeed homeFeed;
    private Hero homeHero;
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
        browseDiscovery = new BrowseDiscovery(app.getAssets());
    }

    void clear() {
        catalogueVersion++;
        catalogue = null;
        catalogueLoading = false;
        diskChecked = false;
        retryAfter = 0;
        discovery = null;
        discoveryLoading = false;
        importedAnime = null;
        countingAnime = false;
        titleArt.clear();
        loadingTitleArt.clear();
        clearProfileViews();
    }

    void invalidateCatalogue() {
        clear();
        diskChecked = true;
    }

    void clearProfileViews() {
        browsing = null;
        searching = null;
        app.clearTabs();
    }

    void clearTabViews() {
        catalogueObservers.clear();
        railPool.clear();
        homeFeed = null;
        homeHero = null;
    }

    boolean restoreSection(String route) {
        if (route.equals("browse") || route.equals("search")) {
            openBrowse(route.equals("search"));
        } else if (route.equals("saved") || route.equals("continue")) {
            saved(route.equals("continue"));
        } else {
            return false;
        }
        return true;
    }

    private void observeCatalogue(FrameLayout target, Consumer<CatalogueSnapshot> ready) {
        catalogueObservers.entrySet().removeIf(item -> !app.retainsTab(item.getKey()));
        catalogueObservers.put(target, ready);
        if (catalogue != null) ready.accept(catalogue);
        else if (target == app.body && target.getChildCount() == 0) app.loading("Loading catalogue…");
        refreshCatalogue();
    }

    private void refreshCatalogue() {
        if (catalogueLoading || catalogue != null && catalogue.fresh()
                || SystemClock.elapsedRealtime() < retryAfter) return;
        String account = catalogueAccount();
        int version = catalogueVersion;
        catalogueLoading = true;
        if (!diskChecked) {
            diskChecked = true;
            app.fetchShared(() -> CatalogueSnapshot.read(app.getCacheDir(), account), cached -> {
                if (version != catalogueVersion) return;
                if (cached != null) publishCatalogue(cached);
                if (cached != null && cached.fresh()) catalogueLoading = false;
                else requestCatalogue(account, version);
            }, error -> {
                if (version == catalogueVersion) requestCatalogue(account, version);
            });
        } else {
            requestCatalogue(account, version);
        }
    }

    private String catalogueAccount() {
        JSONObject identity = app.identity;
        return Json.str(identity, "role") + "/" + Json.str(identity, "username");
    }

    private void requestCatalogue(String account, int version) {
        app.fetchShared(() -> {
            Object data = app.api.get("titles", "compact", "1", "rev", "18");
            if (!(data instanceof JSONArray)) throw new java.io.IOException("Invalid catalogue");
            CatalogueSnapshot snapshot = new CatalogueSnapshot(Json.rows(data), System.currentTimeMillis());
            if (version == catalogueVersion && account.equals(catalogueAccount())) {
                snapshot.write(app.getCacheDir(), account);
            }
            return snapshot;
        }, result -> {
            if (version != catalogueVersion) return;
            catalogueLoading = false;
            publishCatalogue(result);
        }, error -> {
            if (version != catalogueVersion) return;
            catalogueLoading = false;
            if (error instanceof DekhopurApi.Failure && ((DekhopurApi.Failure) error).status == 401) {
                app.expired();
            } else if (catalogue == null) {
                for (FrameLayout target : catalogueObservers.keySet()) {
                    if (!app.retainsTab(target)) continue;
                    LinearLayout message = ui.column();
                    ui.pad(message, 16, 22, 16, 12);
                    ui.add(message, ui.heading("Catalogue unavailable", 24), 0);
                    ui.add(message, ui.paragraph(app.explain(error)), 9);
                    ui.add(message, ui.primary("Try again", () -> {
                        app.loading("Loading catalogue…");
                        refreshCatalogue();
                    }), 14);
                    app.setBody(target, message);
                }
            } else {
                retryAfter = SystemClock.elapsedRealtime() + 60_000L;
            }
        });
    }

    private void publishCatalogue(CatalogueSnapshot snapshot) {
        CatalogueSnapshot previous = catalogue;
        catalogue = snapshot;
        if (previous != null && previous.rows.size() == snapshot.rows.size()
                && previous.presentation == snapshot.presentation) return;
        for (Map.Entry<FrameLayout, Consumer<CatalogueSnapshot>> item : catalogueObservers.entrySet()) {
            if (app.retainsTab(item.getKey())) item.getValue().accept(snapshot);
        }
    }

    void home() {
        if (app.tab("home", null)) {
            FrameLayout target = app.body;
            observeCatalogue(target, snapshot -> homeContent(target, snapshot));
        } else {
            refreshCatalogue();
            if (homeFeed != null) homeFeed.refreshHistory();
            if (homeHero != null) homeHero.schedule();
        }
    }

    private void homeContent(FrameLayout target, CatalogueSnapshot data) {
        LinearLayout masthead = ui.column();
        List<JSONObject> featured = new ArrayList<>();
        for (String key : FEATURED) if (data.byId.containsKey(key)) featured.add(data.byId.get(key));
        if (featured.isEmpty()) featured.addAll(data.rows.subList(0, Math.min(6, data.rows.size())));
        homeHero = null;
        if (!featured.isEmpty()) {
            homeHero = new Hero(masthead, featured);
            homeHero.show();
        }
        else {
            LinearLayout empty = ui.column();
            ui.pad(empty, 16, 28, 16, 20);
            ui.add(empty, ui.heading("Explore Dekhopur", 31), 0);
            ui.add(empty, ui.paragraph("The catalogue has no titles yet."), 10);
            ui.add(masthead, empty, 0);
        }
        if (ui.doom) app.doom.addEvent(masthead);
        LinearLayout filters = chips(masthead);
        for (String[] genre : GENRES) {
            chip(filters, genre[0], false, () -> {
                browsing = new Browse("All", false);
                browsing.categoryOpened = true;
                browsing.genre = genre[0];
                app.invalidateTab("browse");
                browsing.show();
            });
        }
        for (String name : Arrays.asList("All", "Movies", "Series", "Anime", "Indian movies", "Hindi anime")) {
            chip(filters, name, false, () -> browse(name, false));
        }
        int position = 0, offset = 0;
        if (homeFeed != null && homeFeed.target == target) {
            LinearLayoutManager old = (LinearLayoutManager) homeFeed.list.getLayoutManager();
            position = Math.max(0, old.findFirstVisibleItemPosition());
            View first = old.findViewByPosition(position);
            if (first != null) offset = first.getTop();
        }
        homeFeed = new HomeFeed(target, masthead, data, featured);
        app.setBody(target, homeFeed.list);
        if (position > 0 || offset != 0) {
            ((LinearLayoutManager) homeFeed.list.getLayoutManager()).scrollToPositionWithOffset(
                    Math.min(position, homeFeed.getItemCount() - 1), offset);
        }
        homeFeed.refreshHistory();
        loadDiscovery();
    }

    private void loadDiscovery() {
        if (discovery != null || discoveryLoading) return;
        int version = catalogueVersion;
        discoveryLoading = true;
        app.fetchShared(() -> Json.asObject(app.api.get("home-discovery")), result -> {
            if (version != catalogueVersion) return;
            discoveryLoading = false;
            discovery = result;
            if (homeFeed != null && app.retainsTab(homeFeed.target)) homeFeed.updateRails();
        }, error -> {
            if (version == catalogueVersion) discoveryLoading = false;
        });
    }

    private List<JSONObject> ranked(Map<String, JSONObject> rows, JSONArray ranks, String prefix) {
        List<JSONObject> output = new ArrayList<>();
        if (ranks != null) for (int i = 0; i < Math.min(18, ranks.length()); i++) {
            JSONObject item = rows.get(prefix + ranks.optInt(i));
            if (item != null) output.add(item);
        }
        return output;
    }

    void openBrowse(boolean search) {
        Browse screen = search ? searching : browsing;
        if (screen == null) {
            screen = new Browse("All", search);
            if (search) searching = screen;
            else browsing = screen;
        }
        screen.show();
    }

    void browse(String category, boolean search) {
        Browse screen = new Browse(category, search);
        screen.categoryOpened = true;
        if (search) searching = screen;
        else browsing = screen;
        app.invalidateTab(search ? "search" : "browse");
        screen.show();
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
                RecyclerView view = grid(rows, history, t -> { if (history) resume(t, () -> saved(true)); else detail(t, () -> saved(false)); });
                content.addView(view, new LinearLayout.LayoutParams(MATCH, 0, 1));
            }
            app.setBody(content);
        }, error -> app.retry(error, () -> saved(history), null));
    }

    private void resume(JSONObject item, Runnable back) {
        if (item.optInt("season") > 0 || episodic(item)) {
            TitleDetails.show(app, item, item, back);
        } else {
            app.player.open(item, item, back);
        }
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

    private final class HomeFeed extends RecyclerView.Adapter<HomeFeed.Holder> {
        final FrameLayout target;
        final RecyclerView list = new RecyclerView(app);
        final LinearLayout masthead;
        final CatalogueSnapshot data;
        final List<JSONObject> featured;
        List<JSONObject> history = Collections.emptyList();
        List<Rail> rails = Collections.emptyList();
        String localHistory;
        long lastHistory;
        boolean readingHistory;

        HomeFeed(FrameLayout target, LinearLayout masthead, CatalogueSnapshot data, List<JSONObject> featured) {
            this.target = target;
            this.masthead = masthead;
            this.data = data;
            this.featured = featured;
            list.setLayoutManager(new LinearLayoutManager(app));
            list.setClipToPadding(false);
            list.setItemAnimator(null);
            ui.pad(list, 0, 0, 0, 14);
            setHasStableIds(true);
            updateRails();
            list.setAdapter(this);
        }

        void refreshHistory() {
            String scope = PlaybackProgress.scope(app.identity);
            String saved = app.prefs.getString(scope, "[]");
            if (!saved.equals(localHistory)) {
                localHistory = saved;
                history = PlaybackProgress.merge(history, PlaybackProgress.read(app, scope));
                updateRails();
            }
            if (readingHistory || lastHistory != 0 && SystemClock.elapsedRealtime() - lastHistory < 60_000) return;
            readingHistory = true;
            app.fetchTab(target, () -> PlaybackProgress.history(app), items -> {
                readingHistory = false;
                lastHistory = SystemClock.elapsedRealtime();
                if (homeFeed != this || !scope.equals(PlaybackProgress.scope(app.identity))) return;
                history = items;
                updateRails();
            }, error -> {
                readingHistory = false;
                lastHistory = SystemClock.elapsedRealtime();
            });
        }

        void updateRails() {
            List<Rail> visible = new ArrayList<>();
            JSONObject rankings = discovery == null ? new JSONObject() : discovery;
            List<JSONObject> movies = ranked(data.byId, rankings.optJSONArray("movies"), "tmdb-movie-");
            if (movies.size() < 5) movies = data.popular;
            List<JSONObject> anime = ranked(data.byId, rankings.optJSONArray("anime"), "tmdb-tv-");
            if (anime.size() < 5) anime = featured.stream().filter(CatalogueRules::anime).collect(Collectors.toList());
            add(visible, movies.size() < 10 ? "Top Movies" : "Top 10 Movies", movies, true, false, null);
            add(visible, "Continue Watching", history, false, true, () -> saved(true));
            List<JSONObject> popularAnime = ranked(data.byId, rankings.optJSONArray("popularAnime"), "tmdb-tv-");
            add(visible, "Popular Anime", popularAnime, false, false, null);
            if (popularAnime.isEmpty()) add(visible, "Trending Anime", anime, false, false, null);
            collection(visible, "Marvel", "Marvel");
            if (!popularAnime.isEmpty()) add(visible, "Trending Anime", anime, false, false, null);
            add(visible, "Recently added", data.recent, false, false, () -> {
                browsing = new Browse("All", false);
                browsing.categoryOpened = true;
                browsing.order = "Recently added";
                app.invalidateTab("browse");
                browsing.show();
            });
            collection(visible, "Movies to watch", "Movies");
            collection(visible, "Anime collection", "Anime");
            collection(visible, "Best of Bollywood", "Indian movies");
            collection(visible, "Hollywood blockbusters", "Hollywood");
            collection(visible, "DC universe", "DC");
            add(visible, "Action and thrillers", data.rail("Action"), false, false, null);
            add(visible, "Romance and drama", data.rail("Romance"), false, false, null);
            add(visible, "Comedy favourites", data.rail("Comedy"), false, false, null);
            add(visible, "Horror and supernatural", data.rail("Horror"), false, false, null);
            collection(visible, "Binge-worthy series", "Series");
            collection(visible, "Hindi anime", "Hindi anime");
            boolean same = rails.size() == visible.size();
            for (int i = 0; same && i < rails.size(); i++) same = rails.get(i).matches(visible.get(i));
            if (!same) {
                rails = visible;
                notifyDataSetChanged();
            }
        }

        private void add(List<Rail> into, String label, List<JSONObject> rows, boolean ranked,
                         boolean resume, Runnable viewAll) {
            if (!rows.isEmpty()) into.add(new Rail(label, rows, ranked, resume, viewAll));
        }

        private void collection(List<Rail> into, String label, String name) {
            add(into, label, data.rail(name), false, false, () -> browse(name, false));
        }

        @Override public int getItemCount() { return rails.size() + 2; }

        @Override public int getItemViewType(int position) {
            return position == 0 ? 0 : position == rails.size() + 1 ? 2 : 1;
        }

        @Override public long getItemId(int position) {
            return position == 0 ? -2L : position == rails.size() + 1 ? -3L
                    : (rails.get(position - 1).label.hashCode() & 0xffffffffL);
        }

        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            if (type == 0) return new Holder(masthead);
            if (type == 2) {
                TextView note = ui.text("This product uses the TMDB API but is not endorsed or certified by TMDB.", 11, 0xffaaa4ad, false);
                ui.pad(note, 16, 17, 16, 3);
                return new Holder(note);
            }
            return new Holder(ui.column());
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            if (getItemViewType(position) != 1) return;
            Rail section = rails.get(position - 1);
            if (holder.bound != null && holder.bound.matches(section)) return;
            LinearLayout container = (LinearLayout) holder.itemView;
            container.removeAllViews();
            rail(container, section.label, section.rows, section.ranked, section.resume, section.viewAll);
            holder.bound = section;
        }

        private final class Holder extends RecyclerView.ViewHolder {
            Rail bound;
            Holder(View item) { super(item); }
        }
    }

    private static final class Rail {
        final String label;
        final List<JSONObject> rows;
        final boolean ranked;
        final boolean resume;
        final Runnable viewAll;

        Rail(String label, List<JSONObject> rows, boolean ranked, boolean resume, Runnable viewAll) {
            this.label = label;
            this.rows = rows;
            this.ranked = ranked;
            this.resume = resume;
            this.viewAll = viewAll;
        }

        boolean matches(Rail other) { return label.equals(other.label) && rows.equals(other.rows); }
    }

    private void rail(LinearLayout parent, String label, List<JSONObject> items, boolean ranked,
                      boolean resume, Runnable viewAll) {
        if (items.isEmpty()) return;
        String metric = switch (label) {
            case "Top 10 Movies" -> "TMDB weekly trends";
            case "Popular Anime" -> "TMDB popularity";
            default -> "";
        };
        if (ui.doom) label = switch (label) {
            case "Top 10 Movies" -> "Doom’s Top 10";
            case "Top Movies" -> "Doom’s Selection";
            case "Popular Anime" -> "The Anime Archives";
            case "Trending Anime" -> "Trending in the Multiverse";
            default -> label;
        };
        LinearLayout header = ui.row();
        ui.pad(header, 15, 0, 12, 0);
        LinearLayout labels = ui.row();
        if (ui.doom && !metric.isEmpty()) {
            View marker = new View(app);
            marker.setBackgroundColor(0xff76b999);
            LinearLayout.LayoutParams markerSize = new LinearLayout.LayoutParams(ui.dp(3), ui.dp(15));
            markerSize.rightMargin = ui.dp(8);
            labels.addView(marker, markerSize);
        }
        TextView heading = ui.heading(label, 20);
        labels.addView(heading, new LinearLayout.LayoutParams(WRAP, WRAP));
        if (!metric.isEmpty()) {
            TextView source = ui.text(metric, 11, ui.doom ? 0xff8da598 : Design.MUTED, false);
            source.setLetterSpacing(.06f);
            LinearLayout.LayoutParams sourceSize = new LinearLayout.LayoutParams(0, WRAP, 1);
            sourceSize.leftMargin = ui.dp(9);
            labels.addView(source, sourceSize);
        }
        header.addView(labels, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (viewAll != null) header.addView(ui.action("View all ›", ui.accent(), 0, 8, viewAll));
        ui.add(parent, header, 16);
        RecyclerView list = new RecyclerView(app);
        list.setClipToPadding(false);
        ui.pad(list, 11, 0, 10, 0);
        LinearLayoutManager manager = new LinearLayoutManager(app, LinearLayoutManager.HORIZONTAL, false);
        manager.setInitialPrefetchItemCount(2);
        list.setLayoutManager(manager);
        if (!ranked && !resume) list.setRecycledViewPool(railPool);
        List<JSONObject> visible = items.subList(0, Math.min(items.size(), ranked ? 10 : 18));
        list.setAdapter(new Cards(visible, true, ranked, resume, t -> {
            if (resume) resume(t, this::home);
            else detail(t, this::home);
        }));
        ui.add(parent, list, 4);
    }

    private RecyclerView grid(List<JSONObject> items, boolean resume, Consumer<JSONObject> action) {
        RecyclerView results = new RecyclerView(app);
        results.setHasFixedSize(true);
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
            ImageView roots = ui.doom && !resume ? app.doom.posterLayer(art) : null;
            TextView rank = ui.heading("", 44);
            if (ranked) {
                rank.setTextSize(58);
                if (ui.doom) {
                    rank.setTextColor(0x204db881);
                    rank.setShadowLayer(ui.dp(1.5f), 0, 0, 0xffa1d6ba);
                } else rank.setShadowLayer(ui.dp(5), 0, ui.dp(2), Color.BLACK);
                ui.pad(rank, 5, 0, 0, 1);
                art.addView(rank, ui.frame(WRAP, WRAP, Gravity.START | Gravity.BOTTOM));
            }
            int screenWidth = app.getResources().getConfiguration().screenWidthDp;
            int width = rail ? (ranked ? 132 : 106) : screenWidth / Math.max(2, Math.min(7, screenWidth / 118)) - 13;
            int height = rail ? 150 : Math.min(225, Math.round(width * 1.48f));
            card.addView(art, new LinearLayout.LayoutParams(MATCH, ui.dp(height)));
            TextView caption = ui.text("", 12, Design.WHITE, true);
            caption.setMaxLines(2);
            caption.setEllipsize(TextUtils.TruncateAt.END);
            if (!ranked) ui.add(card, caption, 6);
            TextView time = ui.text("", 11, ui.accent(), false);
            if (resume) ui.add(card, time, 4);
            return new Holder(card, image, roots, caption, rank, time, width, height);
        }

        @Override public void onBindViewHolder(Holder holder, int index) {
            JSONObject item = items.get(index);
            ui.image(holder.image, poster(item), fallback(item), holder.width, holder.height);
            if (holder.roots != null) app.doom.bindPoster(holder.roots, id(item));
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
            final ImageView roots;
            final TextView caption;
            final TextView rank;
            final TextView time;
            final int height;
            final int width;

            Holder(View view, ImageView image, ImageView roots, TextView caption, TextView rank, TextView time,
                   int width, int height) {
                super(view);
                this.image = image;
                this.roots = roots;
                this.caption = caption;
                this.rank = rank;
                this.time = time;
                this.height = height;
                this.width = width;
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
        final TextView play;
        final int width = Math.min(620, app.getResources().getConfiguration().screenWidthDp);
        final int height = Math.min(348, Math.max(270, (int) (.75 * width)));
        int position;
        String imageSource = "";
        String logoSource = "";
        final android.graphics.Rect visible = new android.graphics.Rect();
        final Runnable timer = this::advance;

        Hero(LinearLayout parent, List<JSONObject> featured) {
            this.parent = parent;
            this.featured = featured;
            play = ui.action("▶ Play", Color.BLACK, 0xffeeeeef, 24,
                    () -> detail(featured.get(position), CatalogueScreens.this::home));
        }

        void show() {
            frame.setBackgroundColor(ui.background());
            frame.addView(image, ui.frame(MATCH, MATCH, Gravity.FILL));
            View fade = new View(app);
            fade.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x1109090d, 0x0609090d, 0xaa09090d, ui.background()}));
            frame.addView(fade, ui.frame(MATCH, MATCH, Gravity.FILL));
            if (ui.doom) app.doom.decorateHero(frame);
            LinearLayout words = ui.column();
            ui.pad(words, 20, 0, 18, ui.doom ? 20 : 10);
            if (ui.doom) title.setTextSize(Math.max(19, Math.min(28, width * .048f)));
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setShadowLayer(ui.dp(8), 0, 0, Color.BLACK);
            logo.setScaleType(ImageView.ScaleType.FIT_START);
            logo.setBackground(null);
            words.addView(logo, new LinearLayout.LayoutParams(ui.dp(230), ui.dp(61)));
            if (ui.doom) ui.add(words, ui.eyebrow("MOVIES · ANIME · SERIES"), 0);
            ui.add(words, title, ui.doom ? 6 : 0);
            tagline.setMaxLines(2);
            ui.add(words, tagline, 5);
            play.setTextSize(13);
            LinearLayout.LayoutParams playSize = new LinearLayout.LayoutParams(WRAP, ui.dp(ui.doom ? 34 : 45));
            playSize.topMargin = ui.dp(9);
            words.addView(play, playSize);
            if (!ui.doom) ui.add(words, dots, 4);
            frame.addView(words, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
            if (ui.doom) {
                FrameLayout.LayoutParams paging = ui.frame(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
                paging.rightMargin = ui.dp(8);
                paging.bottomMargin = ui.dp(7);
                frame.addView(dots, paging);
            }
            parent.addView(frame, new LinearLayout.LayoutParams(MATCH, ui.dp(height)));
            frame.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {
                    requestArt(featured.get(position));
                    schedule();
                }
                @Override public void onViewDetachedFromWindow(View view) { app.main.removeCallbacks(timer); }
            });
            paint();
        }

        void paint() {
            JSONObject item = featured.get(position);
            Glide.with(logo).clear(logo);
            logoSource = "";
            logo.setVisibility(View.GONE);
            title.setVisibility(View.VISIBLE);
            title.setText(title(item));
            tagline.setText(episodic(item) ? "Series" : Json.first(CatalogueRules.year(item), "Movie"));
            play.setText(episodic(item) ? "View episodes" : "▶ Play");
            play.setBackground(ui.fill(episodic(item) ? (ui.doom ? 0xffaed6ba : 0xffeeeef0) : 0xffeeeeef,
                    episodic(item) ? 8 : 24));
            JSONObject cached = titleArt.get(id(item));
            showArt(item, cached == null ? new JSONObject() : cached);
            if (frame.isAttachedToWindow()) requestArt(item);
            dots.removeAllViews();
            for (int i = 0; i < featured.size(); i++) {
                int index = i;
                TextView dot = ui.action(i == position ? "●" : "•", i == position ? ui.accent() : Design.MUTED,
                        0, 12, () -> { position = index; paint(); });
                dot.setContentDescription("Featured title " + (i + 1) + " of " + featured.size());
                dot.setSelected(i == position);
                ui.pad(dot, 0, 0, 0, 0);
                int dotWidth = ui.doom ? Math.min(23, Math.max(14, (width - 165) / featured.size()))
                        : Math.min(38, Math.max(23, (width - 42) / featured.size()));
                dots.addView(dot, new LinearLayout.LayoutParams(ui.dp(dotWidth), ui.dp(34)));
            }
            schedule();
        }

        private void requestArt(JSONObject item) {
            String key = id(item);
            JSONObject known = titleArt.get(key);
            if (known != null) {
                showArt(item, known);
                return;
            }
            if (!loadingTitleArt.add(key)) return;
            int version = catalogueVersion;
            app.fetchArtwork(() -> Json.asObject(app.api.artwork("home-art", "id", key)), result -> {
                if (version != catalogueVersion) return;
                loadingTitleArt.remove(key);
                titleArt.put(key, result);
                Hero active = homeHero;
                if (active != null && active.frame.isAttachedToWindow()) {
                    JSONObject current = active.featured.get(active.position);
                    if (id(current).equals(key)) active.showArt(current, result);
                }
            }, ignored -> {
                if (version == catalogueVersion) loadingTitleArt.remove(key);
            });
        }

        private void schedule() {
            app.main.removeCallbacks(timer);
            if (ui.motion() && featured.size() > 1 && frame.isShown()) app.main.postDelayed(timer, 7200);
        }

        private void advance() {
            if (!frame.isShown()) return;
            if (frame.hasWindowFocus() && frame.getLocalVisibleRect(visible)
                    && visible.height() >= frame.getHeight() / 2) {
                position = (position + 1) % featured.size();
                paint();
            } else {
                schedule();
            }
        }

        private void showArt(JSONObject item, JSONObject data) {
            JSONObject preset = Json.asObject(pinned.optJSONObject(id(item)));
            String source = Json.first(Json.str(preset, "url"), Json.str(data, "portrait"), Json.str(data, "url"), poster(item));
            if (!source.equals(imageSource)) {
                imageSource = source;
                String fallback = Json.first(Json.str(preset, "fallback"), poster(item));
                if (ui.doom) {
                    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    var glide = Glide.with(image);
                    var request = glide.load(source).fitCenter().override(ui.dp(width), ui.dp(height));
                    if (!fallback.equals(source)) request.error(glide.load(fallback).fitCenter()
                            .override(ui.dp(width), ui.dp(height)));
                    request.into(image);
                } else ui.image(image, source, fallback, width, height);
            }
            String mark = Json.str(data, "logo");
            if (mark.startsWith("https://") && !mark.equals(logoSource)) {
                logoSource = mark;
                Glide.with(logo).load(mark).fitCenter().override(ui.dp(230), ui.dp(61))
                        .listener(new RequestListener<Drawable>() {
                            @Override public boolean onLoadFailed(GlideException error, Object model,
                                                                   Target<Drawable> target, boolean first) {
                                return false;
                            }

                            @Override public boolean onResourceReady(Drawable resource, Object model,
                                                                      Target<Drawable> target, DataSource source,
                                                                      boolean first) {
                                if (mark.equals(logoSource)) {
                                    logo.setVisibility(View.VISIBLE);
                                    logo.setContentDescription(title(item));
                                    title.setVisibility(View.GONE);
                                }
                                return false;
                            }
                        }).into(logo);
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
        boolean categoryOpened;
        String discoveryFilter = "";
        private volatile int revision;
        private volatile int filterRevision;
        private Runnable debounce;
        private boolean fetching;
        private final List<JSONObject> bulk = new ArrayList<>();
        private CatalogueSnapshot base;
        private Cards adapter;
        private RecyclerView results;
        private TextView message;
        private TextView more;
        private TextView filterButton;
        private TextView heading;
        private EditText field;
        private LinearLayout chips;
        private LinearLayout categoryGrid;
        private ScrollView categoryScroll;
        private final Map<String, TextView> coverCounts = new HashMap<>();
        private final List<CoverArt> coverArt = new ArrayList<>();
        private final android.graphics.Rect visibleCover = new android.graphics.Rect();
        private FrameLayout target;

        Browse(String type, boolean search) { this.type = type; this.search = search; }

        void show() {
            if (app.tab(search ? "search" : "browse", this::back)) {
                target = app.body;
                LinearLayout panel = render();
                FrameLayout destination = target;
                observeCatalogue(destination, snapshot -> {
                    if (destination != target) return;
                    base = snapshot;
                    if (panel.getParent() != destination) app.setBody(destination, panel);
                    if (!search) {
                        paintCategoryGrid();
                        loadImportedAnime();
                        loadDiscoverySections(snapshot);
                    }
                    apply(false);
                });
            } else {
                refreshCatalogue();
            }
        }

        private LinearLayout render() {
            LinearLayout panel = ui.column();
            chips = chips(panel);
            paintChips();
            LinearLayout headingRow = ui.row();
            ui.pad(headingRow, 20, 18, 20, 6);
            heading = ui.heading(search ? "Search" : "Explore the catalogue", 23);
            headingRow.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1));
            filterButton = ui.action("Filters", ui.accent(), 0x12ffffff, 21, this::filters);
            headingRow.addView(filterButton);
            panel.addView(headingRow);
            LinearLayout searchBar = ui.column();
            ui.pad(searchBar, 20, 0, 20, 0);
            field = ui.field("Search catalogue", query, 100, false);
            android.graphics.drawable.Drawable magnifier = app.getDrawable(R.drawable.ic_search);
            if (magnifier != null) {
                magnifier.setTint(0xffa5aaa8);
                magnifier.setBounds(0, 0, ui.dp(18), ui.dp(18));
                field.setCompoundDrawables(magnifier, null, null, null);
                field.setCompoundDrawablePadding(ui.dp(13));
            }
            field.setTextSize(16);
            int fieldTop = ui.doom ? 0xff212522 : 0xff232026;
            int fieldBottom = ui.doom ? 0xff121614 : 0xff151218;
            field.setBackground(ui.gradient(fieldTop, fieldBottom, 30, 0x50ffffff));
            field.setOnFocusChangeListener((view, focused) -> field.setBackground(
                    ui.gradient(fieldTop, fieldBottom, 30, focused ? ui.accent() : 0x50ffffff)));
            ui.pad(field, 15, 15, 15, 15);
            field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            ui.add(searchBar, field, 15);
            ui.add(panel, searchBar, 0);
            categoryGrid = ui.column();
            ui.pad(categoryGrid, 20, 0, 20, 26);
            categoryScroll = ui.scroll(categoryGrid);
            categoryScroll.setTag("browseCategories");
            panel.addView(categoryScroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
            categoryScroll.setVisibility(View.GONE);
            categoryScroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> loadCoverArt());
            categoryScroll.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop,
                                                      oldRight, oldBottom) -> loadCoverArt());
            message = ui.paragraph("Loading catalogue…");
            ui.pad(message, 15, 0, 15, 0);
            ui.add(panel, message, 8);
            results = grid(Collections.emptyList(), false, t -> detail(t, this::show));
            results.setItemAnimator(null);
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
            return panel;
        }

        private boolean landing() {
            return !search && !categoryOpened && type.equals("All") && query.trim().isEmpty();
        }

        private void back() {
            if (search || landing()) {
                home();
                return;
            }
            categoryOpened = false;
            type = "All";
            order = "Catalogue order";
            genre = "All genres";
            language = "All languages";
            year = "Any year";
            discoveryFilter = "";
            field.setText("");
            paintChips();
            update(0);
        }

        private void paintCategoryGrid() {
            categoryGrid.removeAllViews();
            coverCounts.clear();
            coverArt.clear();
            int height = app.getResources().getConfiguration().screenWidthDp <= 480 ? 130 : 150;
            for (int first = 0; first < BROWSE_COVERS.length; first += 2) {
                LinearLayout pair = ui.row();
                for (int i = first; i < first + 2; i++) {
                    CategoryCover cover = BROWSE_COVERS[i];
                    JSONObject preferred = base.byId.get(cover.imageId);
                    List<JSONObject> group = cover.filter.equals("Recent") ? base.browseRecent
                            : cover.filter.equals("All") ? base.rows : base.rail(cover.filter);
                    if (preferred == null) {
                        preferred = group.stream().filter(row -> !Json.str(row, "poster_url").isEmpty())
                                .findFirst().orElse(null);
                    }
                    TextView count = ui.text("", 13, Color.WHITE, false);
                    coverCounts.put(cover.filter, count);
                    View tile = cover(cover.label, cover.tint, preferred, count, () -> openCover(cover.filter));
                    LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ui.dp(height), 1);
                    if (i == first + 1) size.leftMargin = ui.dp(12);
                    pair.addView(tile, size);
                }
                ui.add(categoryGrid, pair, first == 0 ? 36 : 12);
            }
            updateCoverCounts();
            categoryScroll.post(this::loadCoverArt);
        }

        private void loadDiscoverySections(CatalogueSnapshot snapshot) {
            app.fetchTab(target, () -> browseDiscovery.build(snapshot.rows), sections -> {
                if (base != snapshot) return;
                for (BrowseDiscovery.Section section : sections) {
                    if (section.tiles().isEmpty() && section.picks().isEmpty()) continue;
                    ui.add(categoryGrid, ui.heading(section.name(), 19), 26);
                    ui.add(categoryGrid, ui.paragraph(section.description()), 6);
                    for (int i = 0; i < section.tiles().size(); i += 2) {
                        LinearLayout pair = ui.row();
                        for (int index = i; index < Math.min(i + 2, section.tiles().size()); index++) {
                            BrowseDiscovery.Tile entry = section.tiles().get(index);
                            BrowseDiscovery.Group group = entry.group;
                            TextView count = ui.text(entry.count + " titles", 12, Color.WHITE, false);
                            View tile = cover(group.label(), group.color(), entry.art, count,
                                    () -> openDiscovery(group.id()));
                            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ui.dp(105), 1);
                            if (index != i) size.leftMargin = ui.dp(12);
                            pair.addView(tile, size);
                        }
                        if (pair.getChildCount() == 1) pair.addView(new View(app), new LinearLayout.LayoutParams(0, 1, 1));
                        ui.add(categoryGrid, pair, 11);
                    }
                    if (!section.picks().isEmpty()) {
                        LinearLayout picks = chips(categoryGrid);
                        for (String name : section.picks()) chip(picks, name, false, () -> searchFrom(name));
                    }
                }
                categoryScroll.post(this::loadCoverArt);
            }, ignored -> {});
        }

        private void searchFrom(String value) {
            if (searching == null) {
                searching = new Browse("All", true);
                searching.query = value;
                searching.show();
            } else {
                searching.show();
                searching.field.setText(value);
            }
        }

        private void openDiscovery(String filter) {
            categoryOpened = true;
            discoveryFilter = filter;
            type = "All";
            order = "Catalogue order";
            paintChips();
            update(0);
        }

        private void loadCoverArt() {
            if (categoryScroll == null || !categoryScroll.isShown() || !categoryScroll.isAttachedToWindow()) return;
            for (CoverArt request : coverArt) {
                if (request.started || !request.image.getGlobalVisibleRect(visibleCover)) continue;
                request.started = true;
                ui.image(request.image, poster(request.title), fallback(request.title), request.width, 150);
            }
        }

        private View cover(String label, int tint, JSONObject cover, TextView count, Runnable open) {
            FrameLayout tile = new FrameLayout(app);
            tile.setBackground(ui.gradient(tint, 0xff101015, 16, 0x44ffffff));
            tile.setClipToOutline(true);
            if (cover != null) {
                int width = Math.max(90, Math.round((app.getResources().getConfiguration().screenWidthDp - 52) * .34f));
                ImageView image = ui.image(0);
                tile.addView(image, ui.frame(width, MATCH, Gravity.END));
                coverArt.add(new CoverArt(image, cover, width));
                View shade = new View(app);
                shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[]{tint, tint & 0x66ffffff, 0x00000000}));
                tile.addView(shade, ui.frame(width, MATCH, Gravity.END));
            }
            View bottom = new View(app);
            bottom.setBackground(ui.vertical(0x00000000, 0xb8101015, 0));
            tile.addView(bottom, ui.frame(MATCH, MATCH, Gravity.FILL));
            if (ui.doom) app.doom.decorateCategory(tile);
            LinearLayout labels = ui.column();
            ui.pad(labels, 12, 0, 8, 12);
            ui.add(labels, ui.text(label, 17, Color.WHITE, true), 0);
            ui.add(labels, count, 3);
            tile.addView(labels, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
            tile.setTag(label);
            tile.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(
                        View view, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(view, info);
                    info.setClassName(android.widget.Button.class.getName());
                    info.setContentDescription(label + (count.length() > 0 ? " · " + count.getText() : ""));
                }
            });
            tile.setOnClickListener(view -> open.run());
            tile.setFocusable(true);
            return tile;
        }

        private void openCover(String category) {
            categoryOpened = true;
            type = category.equals("Recent") ? "All" : category;
            order = category.equals("Recent") ? "Recently added" : "Catalogue order";
            discoveryFilter = category.equals("Recent") ? "recent" : "";
            query = "";
            field.setText("");
            paintChips();
            update(0);
        }

        private void updateCoverCounts() {
            if (base == null || coverCounts.isEmpty()) return;
            for (Map.Entry<String, TextView> cover : coverCounts.entrySet()) {
                String key = cover.getKey();
                int count = key.equals("All") ? base.rows.size() : key.equals("Recent")
                        ? base.browseRecent.size() : base.count(key);
                if (importedAnime != null && (key.equals("All") || key.equals("Anime"))) {
                    cover.getValue().setText(NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"))
                            .format((long) count + importedAnime) + " titles");
                } else cover.getValue().setText(count + " titles");
            }
        }

        private void loadImportedAnime() {
            if (importedAnime != null || countingAnime) return;
            countingAnime = true;
            int version = catalogueVersion;
            app.fetchShared(() -> Json.asObject(app.api.get("bulk-anime", "stats", "1")), result -> {
                if (version != catalogueVersion) return;
                countingAnime = false;
                if (result.has("imported")) importedAnime = result.optInt("imported");
                if (browsing != null) browsing.updateCoverCounts();
            }, error -> {
                if (version == catalogueVersion) countingAnime = false;
            });
        }

        private void paintChips() {
            chips.removeAllViews();
            for (String name : CATEGORIES) chip(chips, name, name.equals(type), () -> {
                type = name;
                categoryOpened = !name.equals("All");
                discoveryFilter = "";
                order = "Catalogue order";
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
            FrameLayout screen = target;
            debounce = () -> {
                if (screen != target || !app.retainsTab(screen)) return;
                if (shouldFetch()) fetchBulk(true);
                apply(true);
            };
            app.main.postDelayed(debounce, delay);
        }

        private boolean shouldFetch() {
            return discoveryFilter.isEmpty() && genre.equals("All genres") && language.equals("All languages")
                    && (type.equals("Anime") || type.equals("All") && (query.trim().length() >= 3
                    || categoryOpened && query.trim().isEmpty()))
                    && (query.trim().isEmpty() || query.trim().length() >= 3);
        }

        private void fetchBulk(boolean initial) {
            if (fetching || !shouldFetch() || !initial && next.isEmpty()) return;
            fetching = true;
            int ticket = revision;
            String term = query.trim();
            String cursor = initial ? "" : next;
            showLoadMore();
            app.fetchTab(target, () -> ticket != revision ? new JSONObject()
                    : Json.asObject(app.api.get("bulk-anime", "q", term, "after", cursor)), result -> {
                if (ticket != revision) return;
                fetching = false;
                bulk.addAll(Json.rows(result.optJSONArray("rows")));
                next = Json.str(result, "next");
                apply(false);
            }, err -> {
                if (ticket != revision) return;
                fetching = false;
                if (adapter.getItemCount() == 0) message.setText(app.explain(err));
                more.setVisibility(View.VISIBLE);
                more.setText("Retry anime catalogue");
                more.setOnClickListener(view -> fetchBulk(initial));
            });
        }

        private void apply(boolean reset) {
            int filterTicket = ++filterRevision;
            boolean landing = landing();
            boolean categoriesVisible = landing && base != null;
            categoryScroll.setVisibility(categoriesVisible ? View.VISIBLE : View.GONE);
            results.setVisibility(landing ? View.GONE : View.VISIBLE);
            message.setVisibility(categoriesVisible ? View.GONE : View.VISIBLE);
            filterButton.setVisibility(landing ? View.GONE : View.VISIBLE);
            heading.setText(search ? "Search" : "Explore the catalogue");
            if (landing) {
                if (categoriesVisible) categoryScroll.post(this::loadCoverArt);
                more.setVisibility(View.GONE);
                if (base == null) message.setText("Loading catalogue…");
                return;
            }
            String term = normalized(query);
            String category = type;
            String requestedGenre = genre;
            String originalLanguage = language;
            String requestedYear = year;
            String sort = order;
            String collection = discoveryFilter;
            List<JSONObject> extra = new ArrayList<>(bulk);
            CatalogueSnapshot snapshot = base;
            List<JSONObject> catalogueRows = snapshot == null ? Collections.emptyList() : snapshot.rows;
            showLoadMore();
            app.filterTab(target, () -> {
                if (filterTicket != filterRevision) return Collections.<JSONObject>emptyList();
                Map<String, Result> matched = new LinkedHashMap<>();
                Set<BrowseDiscovery.Group> groups = new HashSet<>();
                for (List<JSONObject> list : Arrays.asList(catalogueRows, extra)) {
                    for (JSONObject row : list) {
                        if (filterTicket != filterRevision) return Collections.<JSONObject>emptyList();
                        if ((term.isEmpty() && !category(row, category)) || !genre(row, requestedGenre)) continue;
                        if (collection.equals("recent") && (snapshot == null || !snapshot.isBrowseRecent(row))) continue;
                        if (!browseDiscovery.matches(row, collection, groups)) continue;
                        if (!originalLanguage.equals("All languages")
                                && !originalLanguage.equals(Json.str(row, "original_language"))) continue;
                        String release = year(row);
                        if (!requestedYear.equals("Any year") && !requestedYear.equals(release)) continue;
                        String title = snapshot == null ? null : snapshot.normalizedTitles.get(row);
                        if (title == null) title = normalized(title(row));
                        int rank = score(row, title, term);
                        if (rank < 10_000) matched.putIfAbsent(title + "/" + release, new Result(row, rank));
                    }
                }
                List<Result> wanted = new ArrayList<>(matched.values());
                if (!term.isEmpty()) wanted.sort(Comparator.comparingInt(x -> x.score));
                else if (sort.equals("Title A–Z")) wanted.sort(Comparator.comparing(x -> title(x.row).toLowerCase(Locale.ROOT)));
                else if (sort.equals("Recently added")) wanted.sort(Comparator.comparingLong((Result x) -> x.row.optLong("created_at")).reversed());
                else if (sort.equals("Newest release")) wanted.sort(Comparator.comparing((Result x) -> year(x.row)).reversed());
                return wanted.stream().map(x -> x.row).collect(Collectors.toList());
            }, wanted -> {
                if (filterTicket != filterRevision) return;
                if (!adapter.items.equals(wanted)) {
                    adapter.items = wanted;
                    adapter.notifyDataSetChanged();
                }
                if (reset && !wanted.isEmpty()) results.scrollToPosition(0);
                String empty = snapshot == null ? "Loading catalogue…" : fetching ? "Searching anime…" : "No titles match your filters.";
                message.setText(wanted.isEmpty() ? empty : term.isEmpty()
                        ? wanted.size() + (wanted.size() == 1 ? " title" : " titles") : "Closest matches");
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
            List<String> years = base == null ? new ArrayList<>() : new ArrayList<>(base.years);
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

    private static final class CoverArt {
        final ImageView image;
        final JSONObject title;
        final int width;
        boolean started;

        CoverArt(ImageView image, JSONObject title, int width) {
            this.image = image;
            this.title = title;
            this.width = width;
        }
    }

    private record CategoryCover(String label, String filter, String imageId, int tint) {}

    private static final class Result {
        final JSONObject row;
        final int score;

        Result(JSONObject row, int score) {
            this.row = row;
            this.score = score;
        }
    }

    void detail(JSONObject item, Runnable returnTo) {
        TitleDetails.show(app, item, returnTo);
    }
}
