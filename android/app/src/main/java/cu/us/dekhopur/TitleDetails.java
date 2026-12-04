package cu.us.dekhopur;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import static cu.us.dekhopur.CatalogueRules.*;
import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class TitleDetails {
    private final MainActivity app;
    private final Design ui;
    private final JSONObject summary;
    private final Runnable back;
    private final Dialog dialog;
    private final boolean bulk;
    private JSONObject title;
    private ImageView backdrop;
    private TextView description;
    private TextView facts;
    private TextView save;
    private TextView watch;
    private TextView status;
    private LinearLayout extras;
    private boolean saved;
    private boolean listChanged;

    static void show(MainActivity app, JSONObject item, Runnable back) {
        new TitleDetails(app, item, back).show();
    }

    private TitleDetails(MainActivity app, JSONObject item, Runnable back) {
        this.app = app;
        ui = app.ui;
        summary = item;
        title = item;
        this.back = back;
        bulk = id(item).startsWith("mal-anime-");
        dialog = new Dialog(app);
    }

    private void show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = ui.column();
        card.setBackground(ui.gradient(ui.panel(), ui.background(), 23, Design.STROKE));
        card.setClipToOutline(true);
        FrameLayout header = new FrameLayout(app);
        backdrop = ui.image(0);
        header.addView(backdrop, ui.frame(MATCH, MATCH, Gravity.FILL));
        ui.image(backdrop, CatalogueScreens.poster(title), CatalogueScreens.fallback(title), 700, 300);
        View shade = new View(app);
        shade.setBackground(ui.vertical(0x33000000, ui.background(), 0));
        header.addView(shade, ui.frame(MATCH, MATCH, Gravity.FILL));
        if (ui.doom) app.doom.lowerFrame(header);
        LinearLayout banner = ui.column();
        ui.pad(banner, 18, 7, 16, 13);
        ui.add(banner, ui.eyebrow("DEKHOPUR COLLECTION"), 0);
        ui.add(banner, ui.heading(CatalogueRules.title(title), 32), 6);
        facts = ui.text(CatalogueRules.year(title), 13, Design.MUTED, true);
        ui.add(banner, facts, 7);
        header.addView(banner, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
        TextView close = ui.action("✕", Color.WHITE, 0x99000000, 40, dialog::dismiss);
        close.setContentDescription("Close title details");
        FrameLayout.LayoutParams closeSize = ui.frame(44, 44, Gravity.TOP | Gravity.END);
        closeSize.topMargin = ui.dp(10);
        closeSize.rightMargin = ui.dp(10);
        header.addView(close, closeSize);
        card.addView(header, new LinearLayout.LayoutParams(MATCH, ui.dp(240)));
        LinearLayout body = ui.column();
        ui.pad(body, 16, 0, 16, 19);
        description = ui.paragraph(Json.str(title, "description"));
        description.setVisibility(description.length() == 0 ? View.GONE : View.VISIBLE);
        ui.add(body, description, 4);
        LinearLayout actions = ui.row();
        watch = ui.primary(episodic(title) ? "Episodes" : "▶ Play", () -> {
            dialog.dismiss();
            app.player.open(title, new JSONObject(), back);
        });
        actions.addView(watch, new LinearLayout.LayoutParams(0, WRAP, 1));
        save = ui.button("+ My List", this::toggleSave);
        LinearLayout.LayoutParams saveSize = new LinearLayout.LayoutParams(0, WRAP, 1);
        saveSize.leftMargin = ui.dp(8);
        actions.addView(save, saveSize);
        save.setVisibility(bulk ? View.GONE : View.VISIBLE);
        save.setEnabled(false);
        watch.setVisibility(bulk ? View.GONE : View.VISIBLE);
        ui.add(body, actions, 12);
        status = ui.text(bulk ? "Loading catalogue details…" : "", 13, ui.accent(), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 9);
        extras = ui.column();
        ui.add(body, extras, 0);
        ui.add(body, ui.action("Report an issue", ui.accent(), 0, 8, () -> {
            dialog.dismiss();
            SupportScreens.form(app, CatalogueRules.title(title), back);
        }), 12);
        ui.add(card, body, 0);
        dialog.setContentView(ui.scroll(card));
        int page = app.generation;
        dialog.setOnDismissListener(ignored -> {
            if (listChanged && page == app.generation && app.current.equals("saved")) app.catalogue.saved(false);
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            int width = Math.min(app.getResources().getDisplayMetrics().widthPixels - ui.dp(16), ui.dp(650));
            int height = Math.min((int) (app.getResources().getDisplayMetrics().heightPixels * .83), ui.dp(820));
            window.setLayout(width, height);
        }
        if (bulk) loadBulk();
        else loadTitle();
    }

    private void loadTitle() {
        String id = id(summary);
        app.fetch(() -> Json.asObject(app.api.get("title", "id", id)), item -> {
            if (!dialog.isShowing()) return;
            title = item;
            if (description.length() == 0) describe(Json.str(item, "description"));
            watch.setText(episodic(summary) || episodic(item) ? "Episodes" : "▶ Play");
            if (episodic(summary) && !episodic(item)) title = summary;
        }, ignored -> {});
        app.fetch(() -> Json.asObject(app.api.get("title-extras", "id", id)), item -> {
            if (!dialog.isShowing()) return;
            describe(Json.str(item, "description"));
            String art = Json.str(item, "backdrop");
            if (!art.isEmpty()) ui.image(backdrop, art, CatalogueScreens.poster(summary), 740, 360);
            showFacts(item.optJSONArray("facts"));
            showCast(Json.rows(item.optJSONArray("cast")));
            showRelated(Json.rows(item.optJSONArray("related")));
        }, ignored -> {});
        checkSaved();
    }

    private void checkSaved() {
        String selected = id(title);
        app.fetch(() -> Json.rows(app.api.get("mylist")).stream().anyMatch(item -> id(item).equals(selected)), exists -> {
            if (!dialog.isShowing()) return;
            saved = exists;
            save.setText(saved ? "✓ My List" : "+ My List");
            save.setEnabled(true);
        }, error -> {
            if (!dialog.isShowing()) return;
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
            if (!dialog.isShowing()) return;
            saved = !remove;
            listChanged = true;
            save.setText(saved ? "✓ My List" : "+ My List");
            save.setEnabled(true);
            status.setText(saved ? "Added to My List." : "Removed from My List.");
        }, error -> {
            if (!dialog.isShowing()) return;
            save.setEnabled(true);
            status.setText(app.explain(error));
        });
    }

    private void loadBulk() {
        app.fetch(() -> Json.asObject(app.api.get("bulk-anime-details", "id", id(summary))), item -> {
            if (!dialog.isShowing()) return;
            describe(Json.str(item, "synopsis"));
            showFacts(item.optJSONArray("genres"));
            String art = Json.first(Json.str(item, "banner"), Json.str(item, "poster"));
            if (!art.isEmpty()) ui.image(backdrop, art, CatalogueScreens.poster(summary), 700, 340);
            status.setText("Catalogue listing");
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
                    if (!dialog.isShowing()) return;
                    title = Json.asObject(published);
                    watch.setText(episodic(candidate) ? "Episodes" : "▶ Play");
                    watch.setVisibility(View.VISIBLE);
                    save.setVisibility(View.VISIBLE);
                    checkSaved();
                    status.setText("");
                }, ignored -> {});
            }
            if (item.optInt("episodes") > 0 && !Json.str(summary, "kind").equalsIgnoreCase("movie")) showListingEpisodes(1);
        }, error -> {
            if (!dialog.isShowing()) return;
            status.setText(app.explain(error));
            ui.add(extras, ui.button("Try again", this::loadBulk), 8);
        });
    }

    private void showListingEpisodes(int page) {
        app.fetch(() -> Json.asObject(app.api.get("bulk-anime-details", "id", id(summary), "page", String.valueOf(page))), response -> {
            if (!dialog.isShowing()) return;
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
        facts.setText(String.join("  •  ", data));
    }

    private void showCast(List<JSONObject> people) {
        if (people.isEmpty()) return;
        LinearLayout row = section("Cast");
        for (JSONObject person : people) {
            LinearLayout cell = ui.column();
            ui.pad(cell, 0, 0, 8, 0);
            ImageView photo = ui.image(8);
            cell.addView(photo, new LinearLayout.LayoutParams(MATCH, ui.dp(102)));
            ui.image(photo, Json.str(person, "photo"), "", 74, 102);
            ui.add(cell, ui.text(Json.str(person, "name"), 12, Design.WHITE, true), 5);
            ui.add(cell, ui.text(Json.str(person, "character"), 11, Design.MUTED, false), 4);
            row.addView(cell, new LinearLayout.LayoutParams(ui.dp(84), WRAP));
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
            cell.setOnClickListener(view -> { dialog.dismiss(); show(app, item, back); });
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
