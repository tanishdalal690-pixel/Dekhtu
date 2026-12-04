package cu.us.dekhopur;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;

import static cu.us.dekhopur.CatalogueRules.*;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class TitleDetails {
    private final MainActivity app;
    private final Design ui;
    private final JSONObject summary;
    private final Runnable back;
    private final boolean bulk;
    private JSONObject title;
    private ImageView poster;
    private ScrollView scroll;
    private LinearLayout episodePanel;
    private LinearLayout episodeRows;
    private EpisodeCatalogue episodeCatalogue;
    private final Map<Integer, List<JSONObject>> loadedSeasons = new HashMap<>();
    private List<JSONObject> seasonEpisodes = Collections.emptyList();
    private JSONObject selectedEpisode;
    private int displayedSeason;
    private int renderedEpisodes;
    private boolean loadingEpisodes;
    private int page;
    private TextView description;
    private TextView facts;
    private TextView save;
    private TextView watch;
    private TextView status;
    private LinearLayout extras;
    private boolean saved;
    private boolean titleLoaded;
    private JSONObject titleExtras;

    static void show(MainActivity app, JSONObject item, Runnable back) {
        show(app, item, new JSONObject(), back);
    }

    static void show(MainActivity app, JSONObject item, JSONObject resume, Runnable back) {
        new TitleDetails(app, item, resume, back).show();
    }

    private TitleDetails(MainActivity app, JSONObject item, JSONObject resume, Runnable back) {
        this.app = app;
        ui = app.ui;
        summary = item;
        title = item;
        displayedSeason = resume.optInt("season");
        selectedEpisode = resume;
        this.back = back;
        bulk = id(item).startsWith("mal-anime-");
    }

    private void show() {
        app.page("title", back);
        page = app.generation;
        app.titleTools(() -> {
            scroll = null;
            episodeCatalogue = null;
            episodeRows = null;
            loadedSeasons.clear();
            seasonEpisodes = Collections.emptyList();
            loadingEpisodes = false;
            show();
        }, () -> SupportScreens.form(app, CatalogueRules.title(title), this::show));
        if (ui.doom) app.doom.addCountdownBar(app.layout);
        if (scroll != null) {
            if (scroll.getParent() instanceof android.view.ViewGroup previous) previous.removeView(scroll);
            app.setBody(scroll);
            if (bulk) {
                if (save.getVisibility() == View.VISIBLE) checkSaved();
            } else {
                loadingEpisodes = false;
                loadTitle();
            }
            if (episodeCatalogue != null && displayedSeason > 0 && !loadedSeasons.containsKey(displayedSeason)) {
                loadSeason(displayedSeason);
            }
            return;
        }
        LinearLayout body = ui.column();
        ui.pad(body, 16, 6, 16, 35);
        TextView backAction = ui.action("← Dekhopur", Color.WHITE, Color.TRANSPARENT, 8, back);
        backAction.setTextSize(16);
        backAction.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        ui.pad(backAction, 0, 0, 0, 0);
        ui.add(body, backAction, 0);

        int posterWidth = Math.max(92, Math.min(126,
                Math.round(app.getResources().getConfiguration().screenWidthDp * .29f)));
        FrameLayout artwork = new FrameLayout(app);
        poster = ui.image(8);
        artwork.addView(poster, ui.frame(MATCH, MATCH, Gravity.FILL));
        ui.image(poster, CatalogueScreens.poster(title), CatalogueScreens.fallback(title), posterWidth,
                Math.round(posterWidth * 1.5f));
        if (ui.doom) app.doom.decorateMediaTile(artwork);
        LinearLayout.LayoutParams artSize = new LinearLayout.LayoutParams(ui.dp(posterWidth),
                ui.dp(posterWidth * 1.5f));
        artSize.topMargin = ui.dp(10);
        body.addView(artwork, artSize);
        ui.add(body, ui.eyebrow("DEKHOPUR COLLECTION"), 9);
        ui.add(body, ui.heading(CatalogueRules.title(title), 26), 14);
        facts = ui.text(CatalogueRules.year(title), 11, ui.accent(), false);
        ui.add(body, facts, 10);
        description = ui.text(Json.str(title, "description"), 13, 0xffcccccf, false);
        description.setLineSpacing(ui.dp(5), 1f);
        description.setVisibility(description.length() == 0 ? View.GONE : View.VISIBLE);
        ui.add(body, description, 13);

        episodePanel = ui.column();
        episodePanel.setVisibility(View.GONE);
        ui.add(body, episodePanel, 0);
        watch = ui.action("▶ Play", Color.BLACK, 0xffececec, 28, () -> openServers(selectedEpisode));
        watch.setTextSize(14);
        watch.setVisibility(bulk || episodic(title) || displayedSeason > 0 ? View.GONE : View.VISIBLE);
        watch.setEnabled(titleLoaded || !Json.str(title, "video_url").isEmpty());
        LinearLayout.LayoutParams watchSize = new LinearLayout.LayoutParams(WRAP, ui.dp(46));
        watchSize.topMargin = ui.dp(18);
        body.addView(watch, watchSize);

        status = ui.text(bulk ? "Loading catalogue details…" : "", 13, ui.accent(), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 8);
        extras = ui.column();
        ui.add(body, extras, 0);
        save = ui.button("+ My List", this::toggleSave);
        save.setVisibility(bulk ? View.GONE : View.VISIBLE);
        save.setEnabled(false);
        ui.add(body, save, 20);
        scroll = ui.scroll(body);
        app.setBody(scroll);
        scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> {
            if (episodeRows != null && renderedEpisodes < seasonEpisodes.size()
                    && y + scroll.getHeight() >= episodePanel.getTop() + episodePanel.getHeight() - ui.dp(400)) {
                appendEpisodeRows();
            }
        });
        if (bulk) loadBulk();
        else loadTitle();
    }

    private boolean visible() { return app.generation == page && app.current.equals("title"); }

    private void loadTitle() {
        String key = id(summary);
        if (!titleLoaded) {
            app.fetch(() -> Json.asObject(app.api.get("title", "id", key)), item -> {
                if (!visible()) return;
                titleLoaded = true;
                title = EpisodeCatalogue.merge(summary, item);
                watch.setEnabled(true);
                if (description.length() == 0) describe(Json.str(item, "description"));
                if (episodic(title) && episodeCatalogue == null) {
                    watch.setVisibility(View.GONE);
                    loadEpisodes();
                }
            }, error -> {
                if (episodic(summary)) loadEpisodes();
                else status.setText(app.explain(error));
            });
        }
        if (titleExtras == null) {
            app.fetch(() -> Json.asObject(app.api.get("title-extras", "id", key)), item -> {
                if (!visible()) return;
                titleExtras = item;
                paintExtras(item);
            }, ignored -> {});
        } else if (extras.getChildCount() == 0) paintExtras(titleExtras);
        if (episodic(title) || displayedSeason > 0) loadEpisodes();
        checkSaved();
    }

    private void paintExtras(JSONObject item) {
        describe(Json.str(item, "description"));
        showFacts(item.optJSONArray("facts"));
        showCast(Json.rows(item.optJSONArray("cast")));
        showRelated(Json.rows(item.optJSONArray("related")));
    }

    private void openServers(JSONObject episode) {
        JSONObject item = title;
        PlaybackServers.show(app, item, episode,
                source -> app.player.openSelection(item, episode, source, this::show));
    }

    private void loadEpisodes() {
        if (loadingEpisodes || episodeCatalogue != null) return;
        loadingEpisodes = true;
        episodePanel.setVisibility(View.VISIBLE);
        episodePanel.removeAllViews();
        LinearLayout episodeHeader = ui.row();
        episodeHeader.addView(ui.heading("Episodes", 21), new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView website = ui.action("Open series page ↗", ui.accent(), 0, 8,
                () -> app.player.openExternal(MediaLinks.websiteSeriesPage(id(title), displayedSeason)));
        episodeHeader.addView(website);
        ui.add(episodePanel, episodeHeader, 12);
        TextView loading = ui.paragraph("Loading episodes…");
        ui.add(episodePanel, loading, 12);
        String key = id(title);
        EpisodeCatalogue.load(app, key, result -> {
            loadingEpisodes = false;
            episodeCatalogue = result;
            if (result.seasons.isEmpty()) {
                loading.setText("No episodes available");
                if (!Json.str(title, "video_url").isEmpty()) {
                    watch.setText("▶ Play");
                    watch.setVisibility(View.VISIBLE);
                }
                return;
            }
            episodePanel.removeView(loading);
            List<Integer> numbers = new ArrayList<>(result.seasons.keySet());
            Spinner selector = ui.seasonSelector(new ArrayList<>(result.seasons.values()));
            selector.setContentDescription("Select season");
            ui.add(episodePanel, selector, 10);
            episodeRows = ui.column();
            ui.add(episodePanel, episodeRows, 3);
            int initial = displayedSeason == 0 && id(title).equals("tmdb-tv-60572") ? 23 : displayedSeason;
            int index = Math.max(0, numbers.indexOf(initial));
            selector.setSelection(index);
            selector.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                                     int position, long id) {
                    int season = numbers.get(position);
                    if (season != displayedSeason) loadSeason(season);
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
            loadSeason(numbers.get(index));
        }, error -> {
            loadingEpisodes = false;
            loading.setText(app.explain(error));
            ui.add(episodePanel, ui.button("Retry episodes", this::loadEpisodes), 8);
        });
    }

    private void loadSeason(int season) {
        displayedSeason = season;
        watch.setVisibility(View.GONE);
        episodeRows.removeAllViews();
        renderedEpisodes = 0;
        seasonEpisodes = Collections.emptyList();
        if (loadedSeasons.containsKey(season)) {
            paintEpisodes(loadedSeasons.get(season));
            return;
        }
        TextView loading = ui.paragraph("Loading episodes…");
        ui.add(episodeRows, loading, 8);
        EpisodeCatalogue catalogue = episodeCatalogue;
        app.fetch(() -> catalogue.episodes(season), rows -> {
            loadedSeasons.put(season, rows);
            if (displayedSeason == season) paintEpisodes(rows);
        }, error -> {
            if (displayedSeason != season) return;
            loading.setText(app.explain(error));
            ui.add(episodeRows, ui.button("Retry episodes", () -> loadSeason(season)), 8);
        });
    }

    private void paintEpisodes(List<JSONObject> rows) {
        episodeRows.removeAllViews();
        seasonEpisodes = rows;
        if (rows.isEmpty()) {
            ui.add(episodeRows, ui.paragraph("No episodes available"), 8);
            return;
        }
        JSONObject first = rows.get(0);
        if (selectedEpisode.optInt("season") == displayedSeason) {
            for (JSONObject row : rows) {
                if (row.optInt("episode") == selectedEpisode.optInt("episode")) {
                    first = row;
                    break;
                }
            }
        }
        chooseEpisode(first);
        appendEpisodeRows();
    }

    private void chooseEpisode(JSONObject episode) {
        selectedEpisode = episode;
        watch.setEnabled(true);
        watch.setText("▶ Play S" + episode.optInt("season") + " E" + episode.optInt("episode"));
        watch.setVisibility(View.VISIBLE);
    }

    private void appendEpisodeRows() {
        int until = Math.min(renderedEpisodes + 24, seasonEpisodes.size());
        while (renderedEpisodes < until) {
            JSONObject episode = seasonEpisodes.get(renderedEpisodes++);
            LinearLayout row = ui.row();
            row.setBackground(ui.fill(0xff202026, 12));
            row.setMinimumHeight(ui.dp(64));
            ui.pad(row, 8, 7, 8, 7);
            ImageView thumbnail = ui.image(7);
            row.addView(thumbnail, new LinearLayout.LayoutParams(ui.dp(88), ui.dp(49.5f)));
            ui.image(thumbnail, Json.str(episode, "thumbnail"), CatalogueScreens.poster(title), 88, 50);
            TextView label = ui.text(EpisodeCatalogue.label(episode), 13, Color.WHITE, false);
            label.setMaxLines(2);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams labelSize = new LinearLayout.LayoutParams(0, WRAP, 1);
            labelSize.leftMargin = ui.dp(10);
            row.addView(label, labelSize);
            row.setContentDescription(EpisodeCatalogue.label(episode));
            row.setFocusable(true);
            row.setOnClickListener(view -> {
                chooseEpisode(episode);
                openServers(episode);
            });
            ui.add(episodeRows, row, 7);
        }
    }

    private void checkSaved() {
        String selected = id(title);
        app.fetch(() -> Json.rows(app.api.get("mylist")).stream().anyMatch(item -> id(item).equals(selected)), exists -> {
            if (!visible()) return;
            saved = exists;
            save.setText(saved ? "✓ My List" : "+ My List");
            save.setEnabled(true);
        }, error -> {
            if (!visible()) return;
            save.setText("Retry My List");
            save.setEnabled(true);
            save.setOnClickListener(view -> {
                save.setOnClickListener(clicked -> toggleSave());
                checkSaved();
            });
        });
    }

    private void toggleSave() {
        save.setEnabled(false);
        boolean remove = saved;
        app.change(() -> app.api.post("save-title", Json.object("id", id(title), "remove", remove)), result -> {
            if (!visible()) return;
            saved = !remove;
            save.setText(saved ? "✓ My List" : "+ My List");
            save.setEnabled(true);
            status.setText(saved ? "Added to My List." : "Removed from My List.");
        }, error -> {
            if (!visible()) return;
            save.setEnabled(true);
            status.setText(app.explain(error));
        });
    }

    private void loadBulk() {
        app.fetch(() -> Json.asObject(app.api.get("bulk-anime-details", "id", id(summary))), item -> {
            if (!visible()) return;
            describe(Json.str(item, "synopsis"));
            showFacts(item.optJSONArray("genres"));
            String art = Json.str(item, "poster");
            if (!art.isEmpty()) ui.image(poster, art, CatalogueScreens.poster(summary), 126, 189);
            status.setText("");
            JSONObject mapped = null;
            String mappedId = Json.str(item, "id");
            String kind = Json.str(item, "kind");
            if (mappedId.matches("[0-9]+") && kind.matches("tv|movie")) {
                mapped = Json.object("id", "tmdb-" + kind + "-" + mappedId,
                        "title", CatalogueRules.title(summary), "poster_url", CatalogueScreens.poster(summary));
            }
            if (mapped != null) {
                JSONObject candidate = mapped;
                app.fetch(() -> app.api.get("title", "id", id(candidate)), published -> {
                    if (!visible()) return;
                    title = Json.asObject(published);
                    if (episodic(candidate)) loadEpisodes();
                    else {
                        watch.setVisibility(View.VISIBLE);
                        watch.setEnabled(true);
                    }
                    save.setVisibility(View.VISIBLE);
                    checkSaved();
                    status.setText("");
                }, ignored -> {});
            }
            if (item.optInt("episodes") > 0 && !Json.str(summary, "kind").equalsIgnoreCase("movie")) showListingEpisodes(1);
        }, error -> {
            if (!visible()) return;
            status.setText(app.explain(error));
            ui.add(extras, ui.button("Try again", this::loadBulk), 8);
        });
    }

    private void showListingEpisodes(int page) {
        app.fetch(() -> Json.asObject(app.api.get("bulk-anime-details", "id", id(summary), "page", String.valueOf(page))), response -> {
            if (!visible()) return;
            List<JSONObject> episodes = Json.rows(response.optJSONArray("episodes"));
            if (page == 1 && !episodes.isEmpty()) ui.add(extras, ui.heading("Episodes", 21), 16);
            for (JSONObject episode : episodes) {
                ui.add(extras, ui.paragraph(episode.optInt("number") + "  " + Json.str(episode, "title")), 7);
            }
            if (response.optBoolean("more")) {
                TextView more = ui.button("More episodes", () -> {});
                more.setOnClickListener(view -> {
                    extras.removeView(more);
                    showListingEpisodes(page + 1);
                });
                ui.add(extras, more, 8);
            }
        }, ignored -> {});
    }

    private void describe(String value) {
        if (value.isEmpty()) return;
        description.setText(value);
        description.setVisibility(View.VISIBLE);
    }

    private void showFacts(JSONArray values) {
        if (values == null || values.length() == 0) return;
        List<String> data = new ArrayList<>();
        for (int i = 0; i < Math.min(7, values.length()); i++) data.add(values.optString(i));
        facts.setText(String.join(" · ", data));
    }

    private void showCast(List<JSONObject> people) {
        if (people.isEmpty()) return;
        LinearLayout row = section("Cast");
        for (JSONObject person : people) {
            LinearLayout cell = ui.column();
            ui.pad(cell, 0, 0, 8, 0);
            ImageView photo = ui.image(42);
            cell.addView(photo, new LinearLayout.LayoutParams(ui.dp(76), ui.dp(76)));
            ui.image(photo, Json.str(person, "photo"), "", 76, 76);
            ui.add(cell, ui.text(Json.str(person, "name"), 12, Design.WHITE, false), 8);
            ui.add(cell, ui.text(Json.str(person, "character"), 11, Design.MUTED, false), 4);
            row.addView(cell, new LinearLayout.LayoutParams(ui.dp(102), WRAP));
        }
    }

    private void showRelated(List<JSONObject> items) {
        if (items.isEmpty()) return;
        LinearLayout row = section("More Like This");
        for (JSONObject item : items) {
            LinearLayout cell = ui.column();
            ui.pad(cell, 0, 0, 8, 0);
            ImageView photo = ui.image(8);
            FrameLayout artwork = new FrameLayout(app);
            artwork.addView(photo, ui.frame(MATCH, MATCH, Gravity.FILL));
            if (ui.doom) app.doom.decoratePoster(artwork, id(item));
            cell.addView(artwork, new LinearLayout.LayoutParams(MATCH, ui.dp(126)));
            ui.image(photo, CatalogueScreens.poster(item), CatalogueScreens.fallback(item), 88, 126);
            ui.add(cell, ui.text(CatalogueRules.title(item), 12, Design.WHITE, true), 5);
            cell.setFocusable(true);
            cell.setOnClickListener(view -> show(app, item, this::show));
            row.addView(cell, new LinearLayout.LayoutParams(ui.dp(96), WRAP));
        }
    }

    private LinearLayout section(String label) {
        ui.add(extras, ui.heading(label, 20), 17);
        HorizontalScrollView scroll = new HorizontalScrollView(app);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = ui.row();
        row.setGravity(Gravity.TOP);
        scroll.addView(row, new HorizontalScrollView.LayoutParams(WRAP, WRAP));
        ui.add(extras, scroll, 9);
        return row;
    }
}
