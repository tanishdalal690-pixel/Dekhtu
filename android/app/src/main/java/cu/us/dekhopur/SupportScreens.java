package cu.us.dekhopur;

import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Arrays;

final class SupportScreens {
    private static final String[] CODES = {"suggestion", "playback", "catalogue", "account", "other"};
    private static final String[] CATEGORIES = {"Suggestion / feature request", "Playback / episode problem",
            "Missing title / wrong information", "Account / app issue", "Other"};
    private static final String[] STATES = {"all", "open", "reviewing", "resolved"};
    private static final String[] STATE_LABELS = {"All reports", "Open", "Reviewing", "Resolved"};

    static void form(MainActivity app, String title, Runnable back) {
        Design ui = app.ui;
        app.page("support", back);
        app.topBar("Dekhopur", back);
        LinearLayout content = app.form();
        content.setBackground(ui.radial(ui.doom ? 0xff234431 : 0xff39202e, ui.background(), .95f, 0, 420));
        ui.add(content, ui.eyebrow("WE ARE LISTENING"), 13);
        ui.add(content, ui.heading("How can we help?", 36), 7);
        ui.add(content, ui.paragraph("Report an issue, request a title or tell us how Dekhopur could be better."), 12);
        LinearLayout form = ui.column();
        ui.pad(form, 16, 9, 16, 17);
        form.setBackground(ui.gradient(ui.panel(), ui.background(), 19, Design.STROKE));
        ui.add(content, form, 20);
        ui.add(form, ui.text("What is this about?", 13, Design.WHITE, true), 9);
        Spinner category = ui.selector(Arrays.asList(CATEGORIES));
        category.setSelection(title.isEmpty() ? 0 : 1);
        ui.add(form, category, 7);
        EditText subject = ui.field(form, "Subject", "A short summary", "", 120, false);
        EditText item = ui.field(form, "Title or episode (optional)", "Anime / movie, season and episode", title, 160, false);
        EditText message = ui.field(form, "Tell us more", "What happened, or what would you like us to improve?", "", 2000, true);
        message.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ui.add(form, ui.text("Please do not include passwords, payment details or other sensitive information.",
                12, Design.MUTED, false), 10);
        TextView send = ui.primary("Send feedback", () -> {});
        ui.add(form, send, 13);
        TextView status = ui.text("", 13, ui.accent(), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(form, status, 10);
        ui.add(content, ui.text("Your report is visible to Dekhopur’s owner. You can submit up to five reports per day.",
                12, Design.MUTED, false), 12);
        send.setOnClickListener(view -> {
            String summary = subject.getText().toString().trim();
            String detail = message.getText().toString().trim();
            if (summary.length() < 3 || detail.length() < 10) {
                status.setText("Enter a subject and a message of at least 10 characters.");
                return;
            }
            JSONObject payload = Json.object("category", CODES[category.getSelectedItemPosition()],
                    "subject", summary, "title", item.getText().toString().trim(), "message", detail, "website", "");
            app.hideKeyboard();
            status.setText("Sending…");
            send.setEnabled(false);
            app.change(() -> Json.asObject(app.api.post("support", payload)), response -> {
                send.setEnabled(true);
                status.setText("Thank you! Your feedback has been received. Reference " + Json.str(response, "reference"));
                category.setSelection(0);
                subject.setText("");
                item.setText("");
                message.setText("");
            }, error -> {
                send.setEnabled(true);
                status.setText(app.explain(error));
            });
        });
    }

    static void inbox(MainActivity app, int state) {
        Design ui = app.ui;
        app.page("support-inbox", app.owner::menu);
        app.topBar("Support inbox", app.owner::menu);
        LinearLayout content = app.form();
        ui.add(content, ui.heading("Support reports", 31), 3);
        Spinner filter = ui.selector(Arrays.asList(STATE_LABELS));
        filter.setSelection(state);
        ui.add(content, filter, 13);
        filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> view, View row, int index, long id) {
                if (index != state) inbox(app, index);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> view) {}
        });
        LinearLayout list = ui.column();
        ui.add(content, list, 13);
        loadReports(app, list, state, "");
    }

    private static void loadReports(MainActivity app, LinearLayout list, int state, String before) {
        Design ui = app.ui;
        TextView status = ui.paragraph("Loading reports…");
        ui.add(list, status, 5);
        app.fetch(() -> Json.asObject(app.api.get("support-inbox", "status", STATES[state], "before", before)), result -> {
            list.removeView(status);
            var reports = Json.rows(result.optJSONArray("items"));
            if (reports.isEmpty()) ui.add(list, ui.paragraph("No reports match this filter."), 5);
            for (JSONObject report : reports) {
                LinearLayout card = ui.column();
                ui.pad(card, 14, 12, 14, 12);
                card.setBackground(ui.gradient(ui.panel(), ui.background(), 12, Design.STROKE));
                ui.add(card, ui.eyebrow(Json.str(report, "category").toUpperCase(java.util.Locale.ROOT)
                        + "  •  " + Json.str(report, "status").toUpperCase(java.util.Locale.ROOT)), 0);
                ui.add(card, ui.heading(Json.str(report, "subject"), 19), 7);
                ui.add(card, ui.paragraph(Json.first(Json.str(report, "username"), "Guest") + "  •  " + date(Json.str(report, "created_at"))), 6);
                String title = Json.str(report, "title");
                if (!title.isEmpty()) ui.add(card, ui.text(title, 14, Design.WHITE, true), 9);
                ui.add(card, ui.paragraph(Json.str(report, "message")), 9);
                ui.add(card, ui.button("Change status", () -> {
                    new android.app.AlertDialog.Builder(app).setTitle("Change report status")
                            .setItems(new String[]{"Open", "Reviewing", "Resolved"}, (dialog, index) ->
                                    app.change(() -> app.api.post("support-inbox",
                                                    Json.object("id", Json.str(report, "id"), "status", STATES[index + 1])),
                                            response -> inbox(app, state), error -> app.alert("Could not update report", app.explain(error))))
                            .show();
                }), 10);
                ui.add(list, card, 8);
            }
            String next = Json.str(result, "next");
            if (!next.isEmpty()) {
                TextView more = ui.button("Load more reports", () -> {});
                more.setOnClickListener(view -> {
                    list.removeView(more);
                    loadReports(app, list, state, next);
                });
                ui.add(list, more, 10);
            }
        }, error -> {
            status.setText(app.explain(error));
            TextView retry = ui.button("Try again", () -> {});
            retry.setOnClickListener(view -> {
                list.removeView(status);
                list.removeView(retry);
                loadReports(app, list, state, before);
            });
            ui.add(list, retry, 6);
        });
    }

    private static String date(String value) {
        if (value.length() >= 10) return value.substring(0, 10);
        return value;
    }

    private SupportScreens() {}
}
