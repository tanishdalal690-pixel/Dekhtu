package cu.us.dekhopur;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class AccountScreens {
    private static final List<String> EMOJI = java.util.Arrays.asList("🎬", "😎", "🐱", "🦊", "🚀", "🌙", "🎮", "🍿");
    private final MainActivity app;
    private final Design ui;

    AccountScreens(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void login(boolean initiallyRegistering) {
        app.page("login", null);
        FrameLayout scene = new FrameLayout(app);
        scene.setBackground(ui.radial(ui.doom ? 0xff243f2e : 0xff58172b, 0xff08080b, .15f, .12f, 480));
        FrameLayout frames = new FrameLayout(app);
        frames.setRotation(-12);
        frames.setAlpha(.52f);
        scene.addView(frames, new FrameLayout.LayoutParams(MATCH, MATCH));
        for (int i = 0; i < 20; i++) {
            View tile = new View(app);
            tile.setBackground(ui.gradient(i % 3 == 0 ? 0xff24394d : 0xff55243a,
                    i % 3 == 0 ? 0xff312321 : 0xff151521, 12, 0x24ffffff));
            FrameLayout.LayoutParams cell = ui.frame(112, 158, Gravity.TOP | Gravity.START);
            cell.leftMargin = ui.dp((i % 4) * 120 - 35);
            cell.topMargin = ui.dp(i / 4 * 165 - 90);
            frames.addView(tile, cell);
        }
        View shade = new View(app);
        shade.setBackground(ui.vertical(0x3308080b, 0xe808080b, 0));
        scene.addView(shade, new FrameLayout.LayoutParams(MATCH, MATCH));
        LinearLayout contents = ui.column();
        ui.pad(contents, 20, 10, 20, 32);
        scene.addView(ui.scroll(contents), new FrameLayout.LayoutParams(MATCH, MATCH));
        app.setBody(scene);
        LinearLayout header = ui.row();
        header.addView(ui.icon(R.drawable.dekhopur_mark, ui.doom ? ui.accent() : 0),
                new LinearLayout.LayoutParams(ui.dp(34), ui.dp(34)));
        TextView brand = ui.heading("Dekhopur", 24);
        ui.pad(brand, 10, 0, 0, 0);
        header.addView(brand, new LinearLayout.LayoutParams(0, WRAP, 1));
        header.addView(ui.action("Need help?", Design.WHITE, 0, 8,
                () -> SupportScreens.form(app, "", () -> login(initiallyRegistering))));
        contents.addView(header);

        boolean[] registering = {initiallyRegistering};
        LinearLayout card = ui.column();
        ui.pad(card, 24, 26, 24, 24);
        card.setBackground(ui.gradient(ui.doom ? 0xff233329 : 0xff25232b, ui.background(), 28, Design.STROKE));
        int width = Math.min(440, app.getResources().getConfiguration().screenWidthDp - 40);
        ui.centered(contents, card, width, WRAP, 32);
        ui.add(card, ui.eyebrow("YOUR NEXT STORY AWAITS"), 0);
        TextView title = ui.heading("", 36);
        ui.add(card, title, 12);
        TextView subtitle = ui.paragraph("");
        ui.add(card, subtitle, 6);
        EditText username = ui.field(card, "Username", "Enter your username", "", 40, false);
        username.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (android.os.Build.VERSION.SDK_INT >= 26) username.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        EditText password = ui.field("Enter your password", "", 128, false);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setTypeface(Typeface.DEFAULT);
        password.setTransformationMethod(PasswordTransformationMethod.getInstance());
        password.setImeOptions(EditorInfo.IME_ACTION_GO);
        TextView caption = ui.text("Password", 13, Design.WHITE, true);
        password.setId(View.generateViewId());
        caption.setLabelFor(password.getId());
        ui.add(card, caption, 17);
        FrameLayout passwordRow = new FrameLayout(app);
        ui.pad(password, 14, 14, 70, 14);
        passwordRow.addView(password, ui.frame(MATCH, WRAP, Gravity.CENTER_VERTICAL));
        TextView visibility = ui.action("Show", Design.MUTED, 0, 8, () -> {});
        visibility.setOnClickListener(view -> {
            boolean show = password.getTransformationMethod() != null;
            password.setTransformationMethod(show ? null : PasswordTransformationMethod.getInstance());
            password.setSelection(password.length());
            visibility.setText(show ? "Hide" : "Show");
        });
        passwordRow.addView(visibility, ui.frame(64, MATCH, Gravity.END));
        ui.add(card, passwordRow, 7);

        TextView submit = ui.primary("", () -> {});
        ui.add(card, submit, 24);
        LinearLayout separator = ui.row();
        View left = new View(app);
        left.setBackgroundColor(Design.STROKE);
        separator.addView(left, new LinearLayout.LayoutParams(0, ui.dp(1), 1));
        TextView prompt = ui.text("", 12, 0xffaaaaaa, false);
        ui.pad(prompt, 12, 0, 12, 0);
        separator.addView(prompt);
        View right = new View(app);
        right.setBackgroundColor(Design.STROKE);
        separator.addView(right, new LinearLayout.LayoutParams(0, ui.dp(1), 1));
        ui.add(card, separator, 17);
        TextView mode = ui.button("", () -> {});
        ui.add(card, mode, 15);
        TextView status = status(card);
        Runnable sync = () -> {
            boolean reg = registering[0];
            title.setText(reg ? "Create your account." : "Welcome back.");
            subtitle.setText(reg ? "Choose a username and a password of 8–128 characters."
                    : "Sign in or create an account to explore Dekhopur.");
            submit.setText(reg ? "Create account" : "Sign in");
            mode.setText(reg ? "Back to sign in" : "Create account");
            prompt.setText(reg ? "Already have an account?" : "New to Dekhopur?");
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                password.setAutofillHints(reg ? "newPassword" : View.AUTOFILL_HINT_PASSWORD);
            }
            status.setText("");
        };
        mode.setOnClickListener(view -> { registering[0] = !registering[0]; sync.run(); });
        Runnable authenticate = () -> {
            if (!submit.isEnabled()) return;
            String name = username.getText().toString().trim();
            String secret = password.getText().toString();
            boolean registration = registering[0];
            if (!name.matches("[a-zA-Z0-9_.-]{3,40}") || secret.isEmpty() || registration && secret.length() < 8) {
                status.setText(registration ? "Use a valid username and password of 8–128 characters."
                        : "Enter a valid username and password.");
                return;
            }
            app.hideKeyboard();
            submit.setEnabled(false);
            mode.setEnabled(false);
            status.setText(registration ? "Creating your account…" : "Signing in…");
            String action = registration ? "register" : name.equalsIgnoreCase("tanish") ? "owner" : "login";
            app.change(() -> {
                JSONObject result = Json.asObject(app.api.post(action, Json.object("username", name, "password", secret)));
                if (!app.api.hasSession()) throw new DekhopurApi.Failure(401, "Dekhopur did not return a valid session.");
                return result;
            }, result -> {
                password.setText("");
                app.catalogue.clear();
                app.music.reset();
                app.identity = Json.object("username", name, "role", Json.str(result, "role"));
                welcome(registration);
            }, error -> {
                submit.setEnabled(true);
                mode.setEnabled(true);
                status.setText(app.explain(error));
            });
        };
        submit.setOnClickListener(view -> authenticate.run());
        password.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            authenticate.run();
            return true;
        });
        sync.run();
        ui.enter(card, 0);
    }

    private void welcome(boolean registration) {
        AtomicBoolean done = new AtomicBoolean();
        Runnable proceed = () -> { if (done.compareAndSet(false, true)) profiles(false); };
        app.page("welcome", proceed);
        boolean owner = app.isOwner();
        int accent = owner ? 0xffffe5a4 : ui.accent();
        FrameLayout scene = new FrameLayout(app);
        scene.setBackground(ui.radial(owner ? 0xff35250c : ui.doom ? 0xff224632 : 0xff430a1e,
                0xff08080c, .5f, .46f, 260));
        LinearLayout mark = ui.column();
        mark.setGravity(Gravity.CENTER);
        ui.pad(mark, 24, 12, 24, 12);
        scene.addView(mark, ui.frame(MATCH, WRAP, Gravity.CENTER));
        FrameLayout seal = new FrameLayout(app);
        seal.setBackground(ui.gradient(Color.TRANSPARENT, Color.TRANSPARENT, 60, accent));
        seal.addView(ui.icon(owner ? R.drawable.ic_crown : R.drawable.dekhopur_mark, accent),
                ui.frame(54, 54, Gravity.CENTER));
        ui.centered(mark, seal, 88, 88, 0);
        TextView kicker = ui.eyebrow(owner ? "OWNER ACCESS GRANTED" : "DEKHOPUR");
        kicker.setTextColor(accent);
        ui.centered(mark, kicker, WRAP, WRAP, 20);
        TextView title = ui.heading(owner ? "Welcome, the Living God"
                : registration ? "Welcome to Dekhopur" : "Welcome back", 40);
        title.setGravity(Gravity.CENTER);
        if (owner) title.setTextColor(accent);
        ui.centered(mark, title, MATCH, WRAP, 15);
        TextView subtitle = ui.paragraph(owner ? "The throne awaits." : "Your next story starts now.");
        ui.centered(mark, subtitle, WRAP, WRAP, 15);
        View line = new View(app);
        line.setBackground(ui.fill(accent, 3));
        ui.centered(mark, line, 104, 2, 23);
        FrameLayout.LayoutParams skip = ui.frame(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
        skip.setMargins(0, 0, ui.dp(20), ui.dp(22));
        scene.addView(ui.button("Continue →", proceed), skip);
        app.setBody(scene);
        if (ui.motion()) {
            ui.enter(seal, 0);
            ui.enter(kicker, 230);
            ui.enter(title, 370);
            ui.enter(subtitle, 530);
            line.setScaleX(0f);
            line.animate().scaleX(1).setDuration(1750).setStartDelay(150).start();
        }
        int page = app.generation;
        app.main.postDelayed(() -> { if (page == app.generation) proceed.run(); }, ui.motion() ? 2250 : 650);
    }

    void profiles(boolean editing) {
        app.page("profiles", app.identity.optBoolean("profile_selected") ? app.catalogue::home : null);
        LinearLayout frame = ui.column();
        ui.pad(frame, 20, 12, 20, 24);
        frame.setBackground(ui.radial(ui.doom ? 0xff1a3221 : 0xff241521, ui.background(), .5f, .38f, 470));
        app.setBody(ui.scroll(frame));
        LinearLayout header = ui.row();
        TextView logo = ui.eyebrow("DEKHOPUR");
        header.addView(logo, new LinearLayout.LayoutParams(0, WRAP, 1));
        header.addView(ui.action("Need help?", Design.WHITE, 0, 8,
                () -> SupportScreens.form(app, "", () -> profiles(editing))));
        frame.addView(header);
        TextView title = ui.heading("Who’s watching?", 36);
        title.setGravity(Gravity.CENTER);
        ui.add(frame, title, 54);
        TextView subtitle = ui.paragraph("Choose your profile. Your list and watch history stay separate.");
        subtitle.setGravity(Gravity.CENTER);
        ui.add(frame, subtitle, 10);
        GridLayout grid = new GridLayout(app);
        int columns = app.getResources().getConfiguration().screenWidthDp >= 550 ? 3 : 2;
        grid.setColumnCount(columns);
        ui.centered(frame, grid, WRAP, WRAP, 24);
        TextView status = status(frame);
        status.setGravity(Gravity.CENTER);
        status.setText("Loading profiles…");
        LinearLayout controls = ui.row();
        controls.setGravity(Gravity.CENTER);
        controls.addView(ui.button(editing ? "Done" : "Manage profiles", () -> profiles(!editing)));
        controls.addView(ui.action("Sign out", Design.WHITE, 0, 8, this::logout));
        ui.add(frame, controls, 20);
        app.fetch(() -> Json.rows(Json.asObject(app.api.get("family-profiles")).optJSONArray("profiles")), profiles -> {
            status.setText(profiles.size() + " of 5 profiles");
            for (JSONObject profile : profiles) addTile(grid, profile, editing, status);
            if (profiles.size() < 5 && !editing) addTile(grid, null, false, status);
        }, error -> {
            if (error instanceof DekhopurApi.Failure && ((DekhopurApi.Failure) error).status == 401) {
                app.expired();
                return;
            }
            status.setText(app.explain(error));
            ui.add(frame, ui.button("Try again", () -> profiles(editing)), 8);
        });
    }

    private void addTile(GridLayout grid, JSONObject profile, boolean editing, TextView status) {
        LinearLayout tile = ui.column();
        tile.setGravity(Gravity.CENTER);
        ui.pad(tile, 5, 7, 5, 9);
        String name = profile == null ? "Add profile" : Json.str(profile, "name");
        String label = editing ? "Edit " + name : name;
        TextView face = avatar(profile == null ? Json.object("name", "+", "avatar", "+") : profile, 96);
        if (profile == null) face.setBackground(ui.gradient(ui.panel(), ui.background(), 18, Design.STROKE));
        ui.centered(tile, face, 96, 96, 0);
        TextView caption = ui.text(label, 14, Design.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        ui.centered(tile, caption, MATCH, WRAP, 10);
        tile.setContentDescription(label);
        tile.setFocusable(true);
        tile.setOnClickListener(view -> {
            if (profile == null) { addProfile(); return; }
            if (!grid.isEnabled()) return;
            grid.setEnabled(false);
            status.setText("Opening " + name + "…");
            app.change(() -> {
                app.api.post("family-select", Json.object("id", Json.str(profile, "id")));
                return Json.asObject(app.api.get("me"));
            }, me -> {
                app.identity = me;
                app.music.reset();
                app.catalogue.clearProfileViews();
                if (editing) new ProfileEditor(app).show();
                else app.catalogue.home();
            }, error -> {
                grid.setEnabled(true);
                status.setText(app.explain(error));
            });
        });
        grid.addView(tile, new GridLayout.LayoutParams());
        tile.getLayoutParams().width = ui.dp(127);
    }

    TextView avatar(JSONObject profile, int size) {
        String visual = Json.str(profile, "avatar");
        String name = Json.first(Json.str(profile, "display_name"), Json.str(profile, "name"),
                Json.str(profile, "username"), "D");
        String initials = new String(Character.toChars(name.codePointAt(0))).toUpperCase(java.util.Locale.ROOT);
        TextView face = ui.text(visual.isEmpty() || visual.equals("🎬") || visual.startsWith("data:")
                ? initials : visual, size / 2, Design.WHITE, true);
        face.setGravity(Gravity.CENTER);
        int accent = color(Json.str(profile, "accent"), ui.doom ? 0xff34573e : 0xffa72659);
        face.setBackground(ui.gradient(accent, ui.background(), size < 40 ? size / 2 : 18, Design.STROKE));
        if (visual.startsWith("data:image/jpeg;base64,")) {
            try {
                byte[] data = android.util.Base64.decode(visual.substring(23), android.util.Base64.DEFAULT);
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bitmap != null) {
                    android.graphics.drawable.BitmapDrawable drawable = new android.graphics.drawable.BitmapDrawable(app.getResources(), bitmap);
                    drawable.setGravity(Gravity.FILL);
                    face.setBackground(drawable);
                    face.setText("");
                }
            } catch (IllegalArgumentException ignored) {}
        }
        return face;
    }

    private void addProfile() {
        LinearLayout content = ui.column();
        ui.pad(content, 20, 4, 20, 6);
        EditText name = ui.field(content, "Profile name", "e.g. Mom, Dad, Alex", "", 40, false);
        ui.add(content, ui.text("Avatar", 13, Design.WHITE, true), 12);
        Spinner avatar = ui.selector(EMOJI);
        ui.add(content, avatar, 6);
        TextView status = status(content);
        AlertDialog dialog = new AlertDialog.Builder(app).setTitle("Add profile").setView(content)
                .setNegativeButton("Cancel", null).setPositiveButton("Create profile", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            String label = name.getText().toString().trim();
            if (label.isEmpty()) { status.setText("Enter a profile name."); return; }
            view.setEnabled(false);
            status.setText("Creating profile…");
            app.change(() -> app.api.post("add-profile", Json.object("name", label, "avatar", avatar.getSelectedItem())),
                    result -> { dialog.dismiss(); profiles(false); },
                    error -> { view.setEnabled(true); status.setText(app.explain(error)); });
        }));
        dialog.show();
    }

    void menu() {
        String[] choices = {"My List", "Continue Watching", "Switch profile", "Customize profile", "Support", "Sign out"};
        new AlertDialog.Builder(app).setTitle(Json.first(Json.str(app.identity, "display_name"), "Your profile"))
                .setItems(choices, (dialog, index) -> {
                    switch (index) {
                        case 0: app.catalogue.saved(false); break;
                        case 1: app.catalogue.saved(true); break;
                        case 2: profiles(false); break;
                        case 3: new ProfileEditor(app).show(); break;
                        case 4: SupportScreens.form(app, "", app.catalogue::home); break;
                        case 5: logout(); break;
                        default: break;
                    }
                }).show();
    }

    void logout() {
        app.page("logout", null);
        app.loading("Signing out…");
        app.music.reset();
        app.change(() -> {
            try {
                if (app.api.hasSession()) app.api.post("logout", Json.object());
            } finally {
                app.api.clearSession();
            }
            return true;
        }, result -> finishLogout(), error -> {
            finishLogout();
            app.toast("Signed out on this device. The server could not be reached.");
        });
    }

    private void finishLogout() {
        app.owner.clear();
        app.identity = new JSONObject();
        app.catalogue.clear();
        login(false);
    }

    private TextView status(LinearLayout target) {
        TextView status = ui.text("", 13, ui.accent(), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(target, status, 12);
        return status;
    }

    static int color(String text, int fallback) {
        if (text == null || !text.matches("#[0-9a-fA-F]{6}")) return fallback;
        return 0xff000000 | Integer.parseInt(text.substring(1), 16);
    }
}
