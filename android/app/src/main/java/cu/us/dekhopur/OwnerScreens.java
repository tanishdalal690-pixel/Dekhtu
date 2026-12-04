package cu.us.dekhopur;

import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static cu.us.dekhopur.CatalogueRules.id;
import static cu.us.dekhopur.CatalogueRules.title;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class OwnerScreens {
    private final MainActivity app;
    private final Design ui;
    private int days = 15;
    private List<JSONObject> titles;

    OwnerScreens(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void menu() {
        if (!app.isOwner()) return;
        app.page("owner", app.catalogue::home);
        app.topBar("Owner console", app.catalogue::home);
        LinearLayout page = app.form();
        page.setBackground(ui.radial(0xff352439, ui.background(), .89f, 0f, 430));
        ui.add(page, ui.eyebrow("OWNER CONSOLE"), 9);
        ui.add(page, ui.heading("Dekhopur", 34), 6);
        menuCard(page, "Owner Dashboard", "Traffic overview and Worker analytics", this::dashboard);
        menuCard(page, "Owner Studio", "Catalogue, publishing, episodes, providers and music", this::studio);
        menuCard(page, "Support inbox", "Review and resolve feedback", () -> SupportScreens.inbox(app, 0));
    }

    void clear() {
        titles = null;
    }

    private void studio() {
        LinearLayout content = screen("studio", "Owner Studio", this::menu);
        ui.add(content, ui.heading("Owner Studio", 31), 5);
        menuCard(content, "Catalogue", "Find, edit, publish, hide or delete titles", () -> catalogue(""));
        menuCard(content, "Publish a title", "Add an authorized source and pick metadata", () -> edit(null));
        menuCard(content, "Catalogue imports", "Movies, anime, franchise titles and expansion", this::imports);
        menuCard(content, "Playback providers", "Series template and Server 3 settings", this::providers);
        menuCard(content, "Music library", "Add authorized audio to Dekhopur", this::musicAdd);
        menuCard(content, "Support inbox", "Review and resolve feedback", () -> SupportScreens.inbox(app, 0));
    }

    private LinearLayout screen(String route, String heading, Runnable back) {
        app.page(route, back);
        app.topBar(heading, back);
        return app.form();
    }

    private void menuCard(LinearLayout content, String title, String subtitle, Runnable action) {
        LinearLayout card = card();
        ui.add(card, ui.heading(title, 19), 0);
        if (!subtitle.isEmpty()) ui.add(card, ui.paragraph(subtitle), 6);
        card.setContentDescription(title + ", " + subtitle);
        card.setFocusable(true);
        card.setOnClickListener(view -> action.run());
        ui.add(content, card, 10);
    }

    private LinearLayout card() {
        LinearLayout panel = ui.column();
        ui.pad(panel, 14, 12, 14, 12);
        panel.setBackground(ui.gradient(ui.panel(), ui.background(), 14, Design.STROKE));
        return panel;
    }

    private void dashboard() {
        LinearLayout content = screen("dashboard", "Owner Dashboard", this::menu);
        ui.add(content, ui.eyebrow("AUDIENCE INTELLIGENCE"), 8);
        ui.add(content, ui.heading("Traffic overview", 34), 7);
        ui.add(content, ui.paragraph("Public website activity · India time (IST)"), 8);
        LinearLayout controls = ui.row();
        for (int range : new int[]{1, 7, 15}) {
            String label = range == 1 ? "Today" : range + " days";
            addButton(controls, range == days ? ui.primary(label, this::dashboard)
                    : ui.button(label, () -> { days = range; dashboard(); }));
        }
        addButton(controls, ui.action("↻", ui.accent(), 0, 9, this::dashboard));
        controls.getChildAt(3).setContentDescription("Refresh analytics");
        ui.add(content, controls, 12);
        LinearLayout audience = ui.column();
        ui.add(content, audience, 7);
        LinearLayout worker = ui.column();
        ui.add(content, worker, 9);
        int page = app.generation;
        loadDashboard(audience, worker);
        Runnable refresh = new Runnable() {
            @Override public void run() {
                if (page != app.generation) return;
                if (app.hasWindowFocus()) loadDashboard(audience, worker);
                app.main.postDelayed(this, 60_000);
            }
        };
        app.main.postDelayed(refresh, 60_000);
    }

    private void loadDashboard(LinearLayout audience, LinearLayout worker) {
        if (audience.getChildCount() == 0) ui.add(audience, ui.paragraph("Checking owner access…"), 7);
        if (worker.getChildCount() == 0) ui.add(worker, ui.paragraph("Checking Cloudflare analytics…"), 7);
        int range = days;
        app.fetch(() -> Json.asObject(app.api.get("owner-public-traffic", "days", String.valueOf(range))), result -> {
            audience.removeAllViews();
            JSONObject totals = Json.asObject(result.optJSONObject("range"));
            JSONObject today = Json.asObject(result.optJSONObject("today"));
            ui.add(audience, ui.heading("Audience totals", 23), 7);
            ui.add(audience, ui.paragraph(Json.str(totals, "from") + " – " + Json.str(totals, "to") + " · IST"), 6);
            metrics(audience, new String[]{"Total unique visitors", "Total visits", "Active now", "Unique visitors today",
                            "Visits today", "Returning visits today"},
                    new String[]{number(totals.optLong("visitors")), number(totals.optLong("visits")),
                            number(today.optLong("active")), number(today.optLong("visitors")),
                            number(today.optLong("visits")), number(Math.max(0, today.optLong("visits") - today.optLong("visitors")))});
            chart(audience, "Audience today", "New visitors by hour · IST", Json.rows(result.optJSONArray("hourly")),
                    "visitors", ui.accent());
            List<JSONObject> daily = Json.rows(result.optJSONArray("daily"));
            chart(audience, "Audience trend", "Daily unique browsers · " + range + " days", daily, "visitors", 0xffb3a1ff);
            LinearLayout table = card();
            ui.add(table, ui.heading("Daily breakdown", 20), 0);
            ui.add(table, ui.paragraph("Date (IST)                         Visitors           Visits"), 8);
            List<JSONObject> reverse = new ArrayList<>(daily);
            Collections.reverse(reverse);
            String coverage = Json.str(result, "measurementStart");
            for (JSONObject row : reverse) {
                LinearLayout bar = ui.row();
                String date = Json.str(row, "date");
                boolean tracked = date.compareTo(coverage) >= 0;
                for (String cell : new String[]{date, tracked ? number(row.optLong("visitors")) : "Not tracked",
                        tracked ? number(row.optLong("visits")) : "—"}) {
                    TextView text = ui.text(cell, 13, Design.WHITE, false);
                    bar.addView(text, new LinearLayout.LayoutParams(0, WRAP, 1));
                }
                ui.add(table, bar, 7);
            }
            if (!coverage.isEmpty()) ui.add(table, ui.paragraph("Measurement began " + coverage + "."), 10);
            ui.add(audience, table, 10);
        }, error -> showError(audience, error, () -> loadDashboard(audience, worker)));

        app.fetch(() -> Json.asObject(app.api.get("owner-analytics")), result -> {
            worker.removeAllViews();
            JSONObject payload = Json.asObject(result.optJSONObject("data"));
            List<JSONObject> hourly = Json.rows(payload.optJSONArray("hourly"));
            List<JSONObject> daily = Json.rows(payload.optJSONArray("daily"));
            hourly.sort(Comparator.comparing(row -> Json.str(Json.asObject(row.optJSONObject("dimensions")), "datetimeHour")));
            long requests = sum(hourly, "requests");
            long errors = sum(hourly, "errors");
            ui.add(worker, ui.heading("Worker traffic", 23), 7);
            ui.add(worker, ui.paragraph(Json.str(result, "mode").equals("live")
                    ? "Cloudflare live source" : "Saved Cloudflare snapshot"), 6);
            metrics(worker, new String[]{"Requests · 24h", "Requests · 7 days", "Error rate · 24h", "Worker errors"},
                    new String[]{number(requests), number(sum(daily, "requests")),
                            requests == 0 ? "—" : String.format(Locale.ROOT, "%.2f%%", 100.0 * errors / requests),
                            number(errors)});
            List<JSONObject> series = new ArrayList<>();
            for (JSONObject row : hourly) {
                series.add(Json.object("requests", Json.asObject(row.optJSONObject("sum")).optLong("requests")));
            }
            chart(worker, "Worker requests by hour", "Last available 24-hour dataset", series, "requests", 0xff69dfa7);
        }, error -> showError(worker, error, () -> loadDashboard(audience, worker)));
    }

    private String number(long value) { return NumberFormat.getIntegerInstance(new Locale("en", "IN")).format(value); }

    private long sum(List<JSONObject> rows, String key) {
        long value = 0;
        for (JSONObject row : rows) value += Json.asObject(row.optJSONObject("sum")).optLong(key);
        return value;
    }

    private void metrics(LinearLayout target, String[] titles, String[] values) {
        for (int i = 0; i < titles.length; i += 2) {
            LinearLayout row = ui.row();
            for (int cell = i; cell < Math.min(i + 2, titles.length); cell++) {
                LinearLayout metric = card();
                ui.add(metric, ui.paragraph(titles[cell]), 0);
                ui.add(metric, ui.heading(values[cell], 26), 8);
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, WRAP, 1);
                size.rightMargin = ui.dp(cell == i ? 7 : 0);
                row.addView(metric, size);
            }
            ui.add(target, row, 7);
        }
    }

    private void chart(LinearLayout parent, String heading, String note, List<JSONObject> rows, String key, int color) {
        LinearLayout panel = card();
        ui.add(panel, ui.heading(heading, 20), 0);
        ui.add(panel, ui.paragraph(note), 5);
        long[] values = new long[rows.size()];
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            JSONObject row = rows.get(i);
            values[i] = row.optLong(key);
            if (i > 0) summary.append(", ");
            String date = Json.first(Json.str(row, "date"), Json.str(row, "hour"), String.valueOf(i + 1));
            summary.append(date).append(" ").append(number(values[i]));
        }
        BarChart graph = new BarChart(values, color);
        graph.setContentDescription(heading + ". " + summary);
        panel.addView(graph, new LinearLayout.LayoutParams(MATCH, ui.dp(117)));
        ui.add(parent, panel, 9);
    }

    private final class BarChart extends View {
        final long[] values;
        final int color;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BarChart(long[] values, int color) {
            super(app);
            this.values = values;
            this.color = color;
        }

        @Override protected void onDraw(Canvas canvas) {
            long peak = 1;
            for (long count : values) peak = Math.max(peak, count);
            float edge = getHeight() - ui.dp(5);
            paint.setColor(0x35ffffff);
            canvas.drawLine(0, edge, getWidth(), edge, paint);
            if (values.length == 0) return;
            float width = (float) getWidth() / values.length;
            paint.setColor(color);
            for (int i = 0; i < values.length; i++) {
                float height = (float) values[i] / peak * (edge - ui.dp(10));
                float left = i * width + width * .18f;
                canvas.drawRoundRect(left, edge - height, left + width * .64f, edge,
                        ui.dp(3), ui.dp(3), paint);
            }
        }
    }

    private void catalogue(String initial) {
        LinearLayout content = screen("studio-catalogue", "Catalogue", this::studio);
        LinearLayout filters = ui.row();
        addButton(filters, ui.primary("Publish title", () -> edit(null)));
        addButton(filters, ui.button("Refresh", () -> { titles = null; catalogue(initial); }));
        ui.add(content, filters, 7);
        EditText query = ui.field(content, "Find a title", "Search title or ID", initial, 150, false);
        LinearLayout results = ui.column();
        ui.add(content, results, 6);
        Runnable render = () -> {
            results.removeAllViews();
            String value = query.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (titles == null) return;
            List<JSONObject> visible = new ArrayList<>();
            for (JSONObject row : titles) {
                if ((title(row) + " " + id(row)).toLowerCase(Locale.ROOT).contains(value)) visible.add(row);
            }
            ui.add(results, ui.paragraph(visible.size() + " titles"), 3);
            ownerResults(results, visible, 0, value);
        };
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { render.run(); }
            @Override public void afterTextChanged(Editable text) {}
        });
        if (titles != null) render.run();
        else {
            ui.add(results, ui.paragraph("Loading owner catalogue…"), 7);
            app.fetch(() -> Json.rows(app.api.get("owner-titles")), rows -> {
                titles = rows;
                render.run();
            }, error -> showError(results, error, () -> catalogue(initial)));
        }
    }

    private void ownerResults(LinearLayout view, List<JSONObject> found, int offset, String filter) {
        int end = Math.min(offset + 30, found.size());
        for (int i = offset; i < end; i++) {
            JSONObject item = found.get(i);
            menuCard(view, title(item), (isPublished(item) ? "Published" : "Hidden") + " · " + id(item),
                    () -> titleActions(item, filter));
        }
        if (end < found.size()) {
            TextView more = ui.button("Load more titles", () -> {});
            more.setOnClickListener(clicked -> { view.removeView(more); ownerResults(view, found, end, filter); });
            ui.add(view, more, 10);
        }
    }

    private boolean isPublished(JSONObject item) {
        return item.optBoolean("published") || item.optInt("published") == 1;
    }

    private void titleActions(JSONObject item, String filter) {
        boolean visible = isPublished(item);
        new AlertDialog.Builder(app).setTitle(title(item)).setItems(
                new String[]{"Edit title", "Manage episodes", "Import YouTube playlist",
                        visible ? "Hide title" : "Publish title", "Delete title"},
                (dialog, option) -> {
                    switch (option) {
                        case 0: edit(item); break;
                        case 1: episodes(item); break;
                        case 2: playlist(item); break;
                        case 3: app.confirm(visible ? "Hide title" : "Publish title", title(item),
                                visible ? "Hide" : "Publish", () -> mutate("visibility",
                                        Json.object("id", id(item), "published", !visible),
                                        response -> { clearCatalogue(); catalogue(filter); })); break;
                        case 4: app.confirm("Delete title", title(item) + " and its saved episodes will be deleted.",
                                "Delete", () -> mutate("delete", Json.object("id", id(item)),
                                        response -> { clearCatalogue(); catalogue(filter); })); break;
                        default: break;
                    }
                }).show();
    }

    private void edit(JSONObject item) {
        boolean newTitle = item == null;
        JSONObject existing = item == null ? new JSONObject() : item;
        Runnable goBack = newTitle ? this::studio : () -> catalogue(title(existing));
        LinearLayout form = screen("studio-edit", newTitle ? "Publish title" : "Edit title", goBack);
        EditText name = ui.field(form, "Title", "", title(existing), 200, false);
        EditText description = ui.field(form, "Description", "", Json.str(existing, "description"), 2000, true);
        EditText video = url(form, "Authorized playback URL", Json.str(existing, "video_url"));
        EditText poster = url(form, "Poster URL", Json.str(existing, "poster_url"));
        ui.add(form, ui.button("Find TMDB metadata", () -> tmdb(name, description, poster)), 12);
        TextView save = ui.primary(newTitle ? "Publish title" : "Save changes", () -> {});
        ui.add(form, save, 11);
        TextView status = status(form);
        save.setOnClickListener(view -> {
            if (value(name).isEmpty() || MediaLinks.https(value(video)) == null
                    || !value(poster).isEmpty() && MediaLinks.https(value(poster)) == null) {
                status.setText("Enter a title, an authorized HTTPS playback URL, and an HTTPS poster URL if available.");
                return;
            }
            JSONObject body = Json.object("id", id(existing), "title", value(name), "description", value(description),
                    "poster", value(poster), "url", value(video));
            if (newTitle) app.confirm("Publish title", "Publish " + value(name) + " to the catalogue?", "Publish",
                    () -> post(save, status, "publish", body, response -> { clearCatalogue(); catalogue(value(name)); }));
            else post(save, status, "edit-title", body, response -> { clearCatalogue(); status.setText("Title saved."); });
        });
    }

    private void tmdb(EditText name, EditText desc, EditText poster) {
        String query = value(name);
        if (query.length() < 2) { app.toast("Enter a title to find metadata."); return; }
        app.hideKeyboard();
        app.fetch(() -> Json.rows(app.api.get("tmdb-search", "q", query)), results -> {
            if (results.isEmpty()) { app.toast("No TMDB titles found."); return; }
            String[] labels = results.stream().map(row -> title(row) + "  " + Json.str(row, "year")).toArray(String[]::new);
            new AlertDialog.Builder(app).setTitle("TMDB results").setItems(labels, (dialog, selected) -> {
                JSONObject row = results.get(selected);
                name.setText(title(row));
                desc.setText(Json.str(row, "description"));
                poster.setText(Json.first(Json.str(row, "poster"), Json.str(row, "poster_url")));
            }).show();
        }, error -> app.alert("TMDB lookup", app.explain(error)));
    }

    private void episodes(JSONObject item) {
        LinearLayout content = screen("studio-episodes", "Manage episodes", () -> catalogue(title(item)));
        ui.add(content, ui.heading(title(item), 26), 8);
        ui.add(content, ui.primary("Add episode", () -> episode(item, null)), 10);
        ui.add(content, ui.button("Import YouTube playlist", () -> playlist(item)), 8);
        LinearLayout list = ui.column();
        ui.add(content, list, 7);
        ui.add(list, ui.paragraph("Loading episodes…"), 7);
        app.fetch(() -> Json.rows(app.api.get("episodes", "id", id(item))), rows -> {
            list.removeAllViews();
            if (rows.isEmpty()) ui.add(list, ui.paragraph("No manually managed episodes."), 8);
            renderEpisodePage(list, item, rows, 0);
        }, error -> showError(list, error, () -> episodes(item)));
    }

    private void renderEpisodePage(LinearLayout list, JSONObject item, List<JSONObject> rows, int from) {
        int end = Math.min(rows.size(), from + 40);
        for (int i = from; i < end; i++) {
            JSONObject episode = rows.get(i);
            String label = "S" + episode.optInt("season") + " E" + episode.optInt("episode") + " · " + Json.str(episode, "name");
            menuCard(list, label, "", () -> new AlertDialog.Builder(app).setTitle(label)
                    .setItems(new String[]{"Edit episode", "Delete episode"}, (dialog, option) -> {
                        if (option == 0) episode(item, episode);
                        else app.confirm("Delete episode", label, "Delete",
                                () -> mutate("episode-delete", Json.object("id", id(episode)),
                                        response -> { clearCatalogue(); episodes(item); }));
                    }).show());
        }
        if (end < rows.size()) {
            TextView more = ui.button("More episodes", () -> {});
            more.setOnClickListener(view -> { list.removeView(more); renderEpisodePage(list, item, rows, end); });
            ui.add(list, more, 8);
        }
    }

    private void episode(JSONObject title, JSONObject episode) {
        JSONObject existing = episode == null ? new JSONObject() : episode;
        LinearLayout form = screen("studio-episode", episode == null ? "Add episode" : "Edit episode", () -> episodes(title));
        ui.add(form, ui.heading(CatalogueRules.title(title), 24), 4);
        EditText season = integer(form, "Season", existing.optInt("season", 1), 3);
        EditText number = integer(form, "Episode", existing.optInt("episode", 1), 4);
        if (episode != null) {
            season.setEnabled(false);
            number.setEnabled(false);
        }
        EditText name = ui.field(form, "Episode name", "", Json.str(existing, "name"), 200, false);
        EditText url = url(form, "Authorized episode URL", Json.str(existing, "video_url"));
        TextView save = ui.primary("Save episode", () -> {});
        ui.add(form, save, 13);
        TextView status = status(form);
        save.setOnClickListener(view -> {
            if (number(season) < 1 || number(number) < 1 || value(name).isEmpty() || MediaLinks.https(value(url)) == null) {
                status.setText("Enter season, episode, name and an authorized HTTPS source.");
                return;
            }
            post(save, status, "episode-save", Json.object("id", id(title), "season", number(season),
                    "episode", number(number), "name", value(name), "url", value(url)),
                    response -> { clearCatalogue(); episodes(title); });
        });
    }

    private void playlist(JSONObject item) {
        LinearLayout form = screen("studio-playlist", "Import YouTube playlist", () -> episodes(item));
        ui.add(form, ui.heading(title(item), 24), 4);
        EditText playlist = ui.field(form, "Playlist ID or URL", "", "", 350, false);
        EditText season = integer(form, "Season", 1, 3);
        EditText start = integer(form, "Starting episode", 1, 4);
        CheckBox journeys = new CheckBox(app);
        journeys.setText("Match official Hindi Pokémon Journeys episodes");
        journeys.setVisibility(id(item).equals("tmdb-tv-60572") ? View.VISIBLE : View.GONE);
        ui.add(form, journeys, 8);
        ui.add(form, ui.button("Find seasons", () -> app.fetch(
                () -> Json.asObject(app.api.post("import-seasons", Json.object("id", id(item)))), response -> {
                    List<JSONObject> options = Json.rows(response.optJSONArray("seasons"));
                    if (options.isEmpty()) { app.toast("No known seasons for this title."); return; }
                    new AlertDialog.Builder(app).setTitle("Choose season").setItems(options.stream()
                            .map(row -> Json.str(row, "name") + " · " + row.optInt("count") + " episodes").toArray(String[]::new),
                            (dialog, index) -> season.setText(String.valueOf(options.get(index).optInt("number")))).show();
                }, error -> app.alert("Season lookup", app.explain(error)))), 7);
        TextView preview = ui.primary("Preview playlist", () -> {});
        ui.add(form, preview, 9);
        TextView status = status(form);
        LinearLayout list = ui.column();
        ui.add(form, list, 5);
        preview.setOnClickListener(view -> {
            if (value(playlist).isEmpty() || number(season) < 1 || number(start) < 1) {
                status.setText("Enter the playlist, season and starting episode.");
                return;
            }
            String playlistValue = value(playlist);
            int seasonValue = number(season);
            int startValue = number(start);
            boolean match = journeys.isChecked();
            list.removeAllViews();
            post(preview, status, "youtube-preview", Json.object("playlist", playlistValue, "journeys", match), result -> {
                List<JSONObject> rows = Json.rows(Json.asObject(result).optJSONArray("rows"));
                if (rows.isEmpty()) { status.setText("No videos in this preview."); return; }
                JSONArray ids = new JSONArray();
                int available = 0;
                for (JSONObject row : rows) {
                    ids.put(id(row));
                    if (row.optBoolean("available")) available++;
                }
                status.setText(available + " of " + rows.size() + " videos available.");
                TextView commit = ui.primary("Import " + available + " available episodes", () -> {});
                commit.setEnabled(available > 0);
                commit.setOnClickListener(click -> app.confirm("Import these episodes",
                        "Import the previewed playlist into " + title(item) + "?", "Import", () ->
                                post(commit, status, "youtube-import", Json.object("playlist", playlistValue,
                                                "journeys", match, "season", seasonValue, "start", startValue, "title", id(item),
                                                "ids", ids, "confirmed", true),
                                        resultImport -> {
                                            clearCatalogue();
                                            commit.setEnabled(false);
                                            status.setText(describe(resultImport));
                                        })));
                ui.add(list, commit, 8);
                showPreviewRows(list, rows, 0, startValue);
            });
        });
    }

    private void showPreviewRows(LinearLayout list, List<JSONObject> rows, int offset, int start) {
        int end = Math.min(offset + 35, rows.size());
        for (int i = offset; i < end; i++) {
            JSONObject row = rows.get(i);
            String episode = row.optInt("season") > 0 ? "S" + row.optInt("season") + " E" + row.optInt("episode")
                    : String.valueOf(i + start);
            ui.add(list, ui.paragraph(episode + "  " + title(row) + (row.optBoolean("available") ? "" : "  ·  Unavailable")), 7);
        }
        if (end < rows.size()) {
            TextView more = ui.button("More preview results", () -> {});
            more.setOnClickListener(view -> { list.removeView(more); showPreviewRows(list, rows, end, start); });
            ui.add(list, more, 8);
        }
    }

    private void imports() {
        LinearLayout content = screen("studio-imports", "Catalogue imports", this::studio);
        ui.add(content, ui.heading("Catalogue imports", 28), 4);
        menuCard(content, "Anime from TMDB", "Import one page of series or movies", this::animeImport);
        menuCard(content, "Movies from official channels", "Run the configured YouTube movie import", () ->
                importAction("Import official movies", "movie-import", Json.object()));
        menuCard(content, "Hollywood catalogue", "Continue the configured Hollywood import", () -> hollywood());
        menuCard(content, "Anime franchise movies", "Doraemon, Pokémon and Crayon Shin-chan metadata", () ->
                importAction("Import anime franchise movies", "franchise-movies", Json.object()));
        menuCard(content, "Catalogue expansion", "Review import progress and run the next available batch", this::expansion);
    }

    private void animeImport() {
        LinearLayout content = screen("studio-anime", "Anime import", this::imports);
        ui.add(content, ui.text("Import type", 13, Design.WHITE, true), 8);
        Spinner kind = ui.selector(Arrays.asList("Series", "Movies"));
        ui.add(content, kind, 6);
        EditText page = integer(content, "TMDB page", 1, 3);
        TextView start = ui.primary("Import page", () -> {});
        ui.add(content, start, 12);
        TextView status = status(content);
        start.setOnClickListener(view -> {
            int p = number(page);
            if (p < 1 || p > 500) { status.setText("Enter a page from 1 to 500."); return; }
            JSONObject payload = Json.object("kind", kind.getSelectedItemPosition() == 0 ? "tv" : "movie", "page", p);
            app.confirm("Import anime metadata", "Add eligible titles from page " + p + "?", "Import",
                    () -> post(start, status, "anime-import", payload, result -> {
                        clearCatalogue();
                        status.setText(describe(result));
                    }));
        });
    }

    private void hollywood() {
        LinearLayout content = screen("studio-hollywood", "Hollywood catalogue", this::imports);
        TextView result = status(content);
        for (boolean more : new boolean[]{false, true}) {
            String label = more ? "Increase target and import" : "Run next import";
            TextView button = ui.button(label, () -> {});
            button.setOnClickListener(view -> app.confirm("Hollywood catalogue", label + "?", "Run", () ->
                    post(button, result, "hollywood-import", Json.object("more", more), data -> {
                        clearCatalogue();
                        result.setText(describe(data));
                    })));
            ui.add(content, button, 10);
        }
    }

    private void expansion() {
        LinearLayout content = screen("studio-expansion", "Catalogue expansion", this::imports);
        ui.add(content, ui.heading("Catalogue expansion", 26), 5);
        LinearLayout states = ui.column();
        TextView run = ui.primary("Run next batch", () -> {});
        ui.add(content, run, 10);
        ui.add(content, ui.button("Refresh status", () -> loadExpansion(states)), 8);
        TextView status = status(content);
        ui.add(content, states, 10);
        run.setOnClickListener(view -> app.confirm("Run a catalogue batch",
                "Start the next batch if the Worker’s import window is open?", "Run batch", () ->
                        post(run, status, "catalogue-expansion-run", Json.object(), response -> {
                            clearCatalogue();
                            status.setText(Json.rows(response).isEmpty()
                                    ? "The Worker returned no eligible expansion work." : "Batch completed.");
                            loadExpansion(states);
                        })));
        loadExpansion(states);
    }

    private void loadExpansion(LinearLayout states) {
        states.removeAllViews();
        ui.add(states, ui.paragraph("Loading expansion status…"), 7);
        app.fetch(() -> Json.rows(app.api.post("catalogue-expansion-status", Json.object())), rows -> {
            states.removeAllViews();
            if (rows.isEmpty()) ui.add(states, ui.paragraph("No expansion jobs configured."), 7);
            for (JSONObject row : rows) {
                LinearLayout info = card();
                ui.add(info, ui.heading(Json.str(row, "category"), 17), 0);
                ui.add(info, ui.paragraph(number(row.optLong("added")) + " / " + number(row.optLong("target"))
                        + " · page " + row.optInt("page") + " · " + Json.str(row, "status")), 6);
                ui.add(states, info, 8);
            }
        }, error -> showError(states, error, () -> loadExpansion(states)));
    }

    private void importAction(String label, String route, JSONObject payload) {
        LinearLayout content = screen("studio-import-task", label, this::imports);
        ui.add(content, ui.heading(label, 26), 8);
        TextView start = ui.primary("Run import", () -> {});
        ui.add(content, start, 12);
        TextView status = status(content);
        start.setOnClickListener(view -> app.confirm(label, "Run this import against the Dekhopur catalogue?", "Run import",
                () -> post(start, status, route, payload, result -> {
                    clearCatalogue();
                    status.setText(describe(result));
                })));
    }

    private void providers() {
        LinearLayout content = screen("studio-providers", "Playback providers", this::studio);
        menuCard(content, "Series playback template", "Authorized native or embedded provider", () -> provider(false));
        menuCard(content, "Server 3 · Pathaan", "Authorized direct stream or source API", () -> provider(true));
    }

    private void provider(boolean third) {
        String heading = third ? "Server 3 · Pathaan" : "Series playback template";
        LinearLayout form = screen("studio-provider", heading, this::providers);
        ui.add(form, ui.heading(heading, 25), 5);
        ui.add(form, ui.paragraph(third
                ? "Use an authorized HTTPS MP4, WebM or HLS stream, or an HTTPS source API ending in /stream/subject_id."
                : "Use an authorized HTTPS template with {id}, {season} and {episode}. Only direct native sources play in the app."), 8);
        Spinner mode = ui.selector(third ? Arrays.asList("Direct media", "Authorized source API")
                : Arrays.asList("Native direct media", "Embedded provider"));
        ui.add(form, mode, 9);
        EditText url = url(form, third ? "Source URL" : "URL template", "");
        CheckBox permission = new CheckBox(app);
        permission.setText("I have permission to use this playback source.");
        ui.add(form, permission, 8);
        TextView save = ui.primary("Save provider", () -> {});
        ui.add(form, save, 11);
        TextView status = status(form);
        status.setText("Loading current configuration…");
        save.setEnabled(false);
        String get = third ? "server3-config-get" : "provider-get";
        app.fetch(() -> Json.asObject(app.api.post(get, Json.object())), value -> {
            String current = Json.str(value, third ? "url" : "template");
            url.setHint(current.isEmpty() ? "https://" : "Configured · enter a replacement");
            mode.setSelection(Json.str(value, "mode").matches("api|embed") ? 1 : 0);
            status.setText(current.isEmpty() ? "No custom source configured." : "A custom source is configured.");
            save.setEnabled(true);
        }, error -> {
            status.setText(app.explain(error));
            ui.add(form, ui.button("Try again", () -> provider(third)), 7);
        });
        save.setOnClickListener(view -> {
            String input = value(url);
            if (!input.isEmpty() && !permission.isChecked()) {
                status.setText("Confirm permission to use this source.");
                return;
            }
            if (third && !input.isEmpty() && MediaLinks.https(input) == null) {
                status.setText("Enter an authorized HTTPS source.");
                return;
            }
            if (!third && !input.isEmpty() && (!input.startsWith("https://") || !input.contains("{id}")
                    || !input.contains("{season}") || !input.contains("{episode}"))) {
                status.setText("Use an HTTPS template containing {id}, {season} and {episode}.");
                return;
            }
            boolean other = mode.getSelectedItemPosition() == 1;
            JSONObject body = third ? Json.object("url", input, "mode", other ? "api" : "direct", "authorized", permission.isChecked())
                    : Json.object("template", input, "mode", other ? "embed" : "native");
            app.confirm("Save playback provider", input.isEmpty() ? "Clear this provider configuration?"
                    : "Apply this source to the Dekhopur backend?", "Save",
                    () -> post(save, status, third ? "server3-config-save" : "provider-save", body,
                            response -> { status.setText("Provider saved."); clearCatalogue(); }));
        });
    }

    private void musicAdd() {
        LinearLayout form = screen("studio-music", "Music library", this::studio);
        ui.add(form, ui.heading("Add a track", 27), 6);
        EditText track = ui.field(form, "Track title", "", "", 200, false);
        EditText artist = ui.field(form, "Artist", "", "", 200, false);
        EditText album = ui.field(form, "Album (optional)", "", "", 200, false);
        EditText url = url(form, "Authorized audio URL", "");
        CheckBox permission = new CheckBox(app);
        permission.setText("I have permission to stream this recording.");
        ui.add(form, permission, 9);
        TextView add = ui.primary("Add track", () -> {});
        ui.add(form, add, 11);
        TextView status = status(form);
        add.setOnClickListener(view -> {
            if (value(track).isEmpty() || value(artist).isEmpty() || MediaLinks.https(value(url)) == null || !permission.isChecked()) {
                status.setText("Enter track details and an authorized HTTPS audio source and confirm permission.");
                return;
            }
            post(add, status, "music-add",
                    Json.object("title", value(track), "artist", value(artist), "album", value(album), "url", value(url), "permission", "on"),
                    response -> {
                        app.music.reset();
                        track.setText("");
                        artist.setText("");
                        album.setText("");
                        url.setText("");
                        permission.setChecked(false);
                        status.setText("Track added to the music library.");
                    });
        });
    }

    private void clearCatalogue() {
        titles = null;
        app.catalogue.invalidateCatalogue();
    }

    private void mutate(String route, JSONObject body, Consumer<Object> success) {
        app.change(() -> app.api.post(route, body), success, error -> app.alert("Owner Studio", app.explain(error)));
    }

    private void post(TextView button, TextView status, String route, JSONObject body, Consumer<Object> done) {
        if (!button.isEnabled()) return;
        button.setEnabled(false);
        app.hideKeyboard();
        status.setText("Working…");
        app.change(() -> app.api.post(route, body), result -> {
            button.setEnabled(true);
            done.accept(result);
        }, error -> {
            button.setEnabled(true);
            status.setText(app.explain(error));
        });
    }

    private String describe(Object result) {
        JSONObject value = Json.asObject(result);
        List<String> stats = new ArrayList<>();
        for (String field : Arrays.asList("added", "duplicates", "unavailable", "conflicts", "scanned", "page")) {
            if (value.has(field)) stats.add(Character.toUpperCase(field.charAt(0)) + field.substring(1) + " " + value.optInt(field));
        }
        return stats.isEmpty() ? "Request completed." : String.join("  •  ", stats);
    }

    private void showError(LinearLayout panel, Exception error, Runnable retry) {
        panel.removeAllViews();
        ui.add(panel, ui.paragraph(app.explain(error)), 8);
        ui.add(panel, ui.button("Try again", retry), 8);
    }

    private EditText url(LinearLayout content, String label, String value) {
        EditText field = ui.field(content, label, "https://", value, 4096, false);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        return field;
    }

    private EditText integer(LinearLayout content, String label, int value, int maxLength) {
        EditText field = ui.field(content, label, "", String.valueOf(value), maxLength, false);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        return field;
    }

    private String value(EditText input) { return input.getText().toString().trim(); }

    private int number(EditText input) {
        try { return Integer.parseInt(value(input)); }
        catch (NumberFormatException invalid) { return 0; }
    }

    private TextView status(LinearLayout view) {
        TextView response = ui.text("", 13, ui.accent(), false);
        response.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(view, response, 9);
        return response;
    }

    private void addButton(LinearLayout row, TextView button) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
        p.rightMargin = ui.dp(6);
        row.addView(button, p);
    }
}
