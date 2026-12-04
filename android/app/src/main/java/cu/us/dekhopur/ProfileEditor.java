package cu.us.dekhopur;

import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

final class ProfileEditor {
    private static final String JPEG = "data:image/jpeg;base64,";
    private static final String[] PRESETS = {"Moon Ronin", "Crimson Shinobi", "Cyber Spirit", "Sakura Dream"};
    private static final String[] EFFECTS = {"none", "balance", "elements", "water", "fire", "lightning", "aura", "stars", "pulse"};
    private static final String[] LABELS = {"Classic", "Balance", "Elemental awakening", "Water breathing",
            "Flame breathing", "Thunder strike", "Neon aura", "Stardust", "Crimson pulse"};
    private final MainActivity app;
    private final Design ui;
    private String avatar;
    private String banner;
    private String accent;
    private String username;
    private FrameLayout portrait;
    private FrameLayout hero;
    private ImageView bannerImage;
    private EditText displayName;
    private EditText bio;
    private EditText accentInput;
    private Spinner effect;
    private TextView namePreview;
    private TextView bioPreview;
    private TextView status;

    ProfileEditor(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void show() {
        app.page("profile-editor", () -> app.account.profiles(false));
        app.topBar("Customize profile", () -> app.account.profiles(false));
        JSONObject user = app.identity;
        avatar = Json.str(user, "avatar");
        banner = Json.str(user, "banner");
        accent = Json.first(Json.str(user, "accent"), "#a72659");
        username = Json.str(user, "username");
        LinearLayout content = app.form();
        hero = new FrameLayout(app);
        hero.setClipToOutline(true);
        bannerImage = ui.image(17);
        hero.addView(bannerImage, ui.frame(MATCH, MATCH, Gravity.FILL));
        View shade = new View(app);
        shade.setBackground(ui.vertical(0x00000000, 0xe709090d, 17));
        hero.addView(shade, ui.frame(MATCH, MATCH, Gravity.FILL));
        LinearLayout detail = ui.column();
        ui.pad(detail, 19, 12, 19, 18);
        portrait = new FrameLayout(app);
        detail.addView(portrait, new LinearLayout.LayoutParams(ui.dp(94), ui.dp(94)));
        namePreview = ui.heading("", 26);
        ui.add(detail, namePreview, 9);
        ui.add(detail, ui.paragraph("@" + username), 5);
        bioPreview = ui.paragraph("");
        bioPreview.setMaxLines(3);
        ui.add(detail, bioPreview, 7);
        hero.addView(detail, ui.frame(MATCH, WRAP, Gravity.BOTTOM));
        content.addView(hero, new LinearLayout.LayoutParams(MATCH, ui.dp(248)));
        pair(content, ui.button("Change avatar", () -> importPhoto(true)), ui.button("Change banner", () -> importPhoto(false)));
        pair(content, ui.action("Use initials", ui.accent(), 0, 8, () -> { avatar = ""; preview(); }),
                ui.action("Reset banner", ui.accent(), 0, 8, () -> { banner = ""; preview(); }));
        ui.add(content, ui.heading("Profile collection", 21), 19);
        ui.add(content, ui.paragraph("Choose an illustrated avatar or matching banner"), 6);
        for (int index = 0; index < PRESETS.length; index++) {
            int id = index;
            LinearLayout tile = ui.row();
            ImageView thumbnail = ui.image(8);
            tile.addView(thumbnail, new LinearLayout.LayoutParams(ui.dp(68), ui.dp(48)));
            ui.image(thumbnail, "file:///android_asset/profile_" + index + "_banner.jpg", "", 68, 48);
            TextView label = ui.text(PRESETS[index], 15, Design.WHITE, true);
            ui.pad(label, 10, 0, 4, 0);
            tile.addView(label, new LinearLayout.LayoutParams(0, WRAP, 1));
            tile.addView(ui.action("Use", ui.accent(), 0, 8, () -> new AlertDialog.Builder(app)
                    .setTitle(PRESETS[id]).setItems(new String[]{"Use avatar", "Use banner"}, (dialog, option) -> {
                        boolean face = option == 0;
                        app.fetch(() -> asset(id, face), value -> {
                            if (face) avatar = value;
                            else banner = value;
                            preview();
                        }, error -> app.toast(app.explain(error)));
                    }).show()));
            ui.add(content, tile, 8);
        }
        ui.add(content, ui.text("Profile effect", 13, Design.WHITE, true), 19);
        effect = ui.selector(Arrays.asList(LABELS));
        effect.setSelection(Math.max(0, Arrays.asList(EFFECTS).indexOf(Json.str(user, "effect"))));
        ui.add(content, effect, 6);
        displayName = ui.field(content, "Display name", "", Json.str(user, "display_name"), 40, false);
        bio = ui.field(content, "About me", "", Json.str(user, "bio"), 190, true);
        accentInput = ui.field(content, "Profile accent", "#a72659", accent, 7, false);
        LinearLayout swatches = ui.row();
        for (String color : new String[]{"#a72659", "#ff587c", "#6754bb", "#195b9c", "#167b72", "#2c8351", "#c27837"}) {
            TextView swatch = ui.action("●", colorFor(color), 0, 8, () -> accentInput.setText(color));
            swatch.setContentDescription("Accent " + color);
            ui.pad(swatch, 0, 0, 0, 0);
            swatches.addView(swatch, new LinearLayout.LayoutParams(0, ui.dp(42), 1));
        }
        ui.add(content, swatches, 4);
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) { preview(); }
            @Override public void afterTextChanged(Editable text) {}
        };
        for (EditText input : new EditText[]{displayName, bio, accentInput}) input.addTextChangedListener(watcher);
        effect.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> view, View row, int position, long id) { preview(); }
            @Override public void onNothingSelected(AdapterView<?> view) {}
        });
        ui.add(content, ui.button("Replay profile effect", this::replay), 9);
        TextView save = ui.primary("Save changes", () -> {});
        ui.add(content, save, 10);
        ui.add(content, ui.button("Sign out", app.account::logout), 8);
        status = ui.text("", 13, ui.accent(), false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(content, status, 8);
        save.setOnClickListener(view -> save(save));
        preview();
    }

    private int colorFor(String value) { return AccountScreens.color(value, ui.primary()); }

    private void pair(LinearLayout parent, TextView left, TextView right) {
        LinearLayout row = ui.row();
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, WRAP, 1);
        first.rightMargin = ui.dp(7);
        row.addView(left, first);
        row.addView(right, new LinearLayout.LayoutParams(0, WRAP, 1));
        ui.add(parent, row, 8);
    }

    private String name() { return displayName.getText().toString().trim(); }
    private String effect() { return EFFECTS[Math.max(0, effect.getSelectedItemPosition())]; }

    private void preview() {
        String color = accentInput.getText().toString();
        if (color.matches("#[0-9a-fA-F]{6}")) accent = color;
        namePreview.setText(Json.first(name(), username));
        bioPreview.setText(bio.getText());
        hero.setBackground(ui.gradient(colorFor(accent), ui.background(), 17, Design.STROKE));
        if (!banner.equals(bannerImage.getTag())) {
            bannerImage.setTag(banner);
            if (banner.isEmpty()) {
                com.bumptech.glide.Glide.with(bannerImage).clear(bannerImage);
                bannerImage.setImageDrawable(null);
            } else {
                ui.image(bannerImage, banner, "", 680, 248);
            }
            bannerImage.setVisibility(banner.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        }
        portrait.removeAllViews();
        TextView face = app.account.avatar(Json.object("display_name", Json.first(name(), username),
                "avatar", avatar, "accent", accent), 76);
        portrait.addView(face, ui.frame(76, 76, Gravity.CENTER));
        if (!effect().equals("none")) {
            portrait.addView(new EffectView(effect(), false), ui.frame(MATCH, MATCH, Gravity.CENTER));
        }
    }

    private void replay() {
        if (effect().equals("none")) {
            app.toast("Choose a profile effect first.");
            return;
        }
        preview();
        if (!ui.motion()) return;
        FrameLayout scene = app.viewport;
        EffectView animation = new EffectView(effect(), true);
        scene.addView(animation, ui.frame(MATCH, MATCH, Gravity.FILL));
        animation.animate().alpha(0).setStartDelay(3500).setDuration(850)
                .withEndAction(() -> scene.removeView(animation)).start();
    }

    private void importPhoto(boolean face) {
        app.chooseImage(uri -> app.fetch(() -> encode(uri, face), data -> {
            if (face) avatar = data;
            else banner = data;
            status.setText("");
            preview();
        }, error -> status.setText("Could not read this image. Choose a JPEG, PNG or WebP.")));
    }

    private String asset(int index, boolean face) throws IOException {
        try (InputStream in = app.getAssets().open("profile_" + index + (face ? "_avatar.jpg" : "_banner.jpg"))) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int count;
            while ((count = in.read(chunk)) != -1) bytes.write(chunk, 0, count);
            return JPEG + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
        }
    }

    private String encode(Uri uri, boolean face) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = app.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        int max = face ? 320 : 960;
        int dimension = Math.max(options.outWidth, options.outHeight);
        if (dimension <= 0) throw new IOException("Invalid image");
        options.inSampleSize = 1;
        while (dimension / options.inSampleSize > max * 2) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        try (InputStream stream = app.getContentResolver().openInputStream(uri)) {
            Bitmap original = BitmapFactory.decodeStream(stream, null, options);
            if (original == null) throw new IOException("Invalid image");
            float scale = Math.min(1f, max / (float) Math.max(original.getWidth(), original.getHeight()));
            Bitmap resized = Bitmap.createScaledBitmap(original, Math.max(1, Math.round(original.getWidth() * scale)),
                    Math.max(1, Math.round(original.getHeight() * scale)), true);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            for (int quality = 88; quality >= 40; quality -= 12) {
                bytes.reset();
                resized.compress(Bitmap.CompressFormat.JPEG, quality, bytes);
                if (bytes.size() < 180_000) return JPEG + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
            }
            throw new IOException("Image too large");
        }
    }

    private void save(TextView button) {
        if (name().isEmpty() || !accentInput.getText().toString().matches("#[0-9a-fA-F]{6}")) {
            status.setText("Enter a display name and a six-digit hex accent.");
            return;
        }
        JSONObject update = Json.object("display_name", name(), "avatar", avatar, "banner", banner,
                "bio", bio.getText().toString(), "accent", accent, "effect", effect());
        button.setEnabled(false);
        app.hideKeyboard();
        status.setText("Saving…");
        app.change(() -> {
            app.api.post("profile", update);
            return Json.asObject(app.api.get("me"));
        }, identity -> {
            button.setEnabled(true);
            app.identity = identity;
            app.clearTabs();
            status.setText("Profile saved.");
            replay();
        }, error -> {
            button.setEnabled(true);
            status.setText(app.explain(error));
        });
    }

    private final class EffectView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final String type;
        private final boolean cinematic;
        private final ValueAnimator animator;
        private float phase;

        EffectView(String type, boolean cinematic) {
            super(app);
            this.type = type;
            this.cinematic = cinematic;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            animator.setDuration(cinematic ? 4200 : 2400);
            animator.setRepeatCount(cinematic ? 0 : ValueAnimator.INFINITE);
            animator.addUpdateListener(value -> {
                phase = (float) value.getAnimatedValue();
                invalidate();
            });
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (ui.motion()) animator.start();
        }

        @Override protected void onDetachedFromWindow() {
            animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float centerX = getWidth() * .5f;
            float centerY = getHeight() * .5f;
            float radius = (cinematic ? .22f + .07f * phase : .42f) * Math.min(getWidth(), getHeight());
            int light = switch (type) {
                case "water" -> 0xff7edfff;
                case "fire", "elements" -> 0xffffbd48;
                case "lightning" -> 0xfffbf383;
                case "stars" -> 0xffdec7ff;
                case "balance" -> 0xff78edbe;
                case "pulse" -> 0xffff4965;
                default -> colorFor(accent);
            };
            for (int ring = 0; ring < 4; ring++) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(type.equals("elements") && ring % 2 == 0 ? 0xff5acbff : light);
                paint.setAlpha(190 - ring * 30);
                paint.setStrokeWidth(ui.dp(cinematic ? 8 - ring : 2));
                path.rewind();
                for (int point = 0; point <= 90; point++) {
                    double angle = point * Math.PI / 45;
                    double wave = Math.sin(angle * 3 + phase * (ring + 1)) + .5 * Math.sin(7 * angle - 2 * phase);
                    float distance = radius + ui.dp(2 + ring * 2) + (float) (wave * ui.dp(cinematic ? 9 : 2));
                    float x = centerX + distance * (float) Math.cos(angle);
                    float y = centerY + distance * (float) Math.sin(angle);
                    if (point == 0) path.moveTo(x, y);
                    else path.lineTo(x, y);
                }
                canvas.drawPath(path, paint);
            }
        }
    }
}
