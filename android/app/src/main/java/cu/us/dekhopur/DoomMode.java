package cu.us.dekhopur;

import android.content.ContentResolver;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.Animatable2;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.bumptech.glide.Glide;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

@OptIn(markerClass = UnstableApi.class)
final class DoomMode {
    private static final float[] RING_RADII = {1, .94f, .84f, .64f};
    private static final int[] POSTER_ROOTS = {R.drawable.doom_poster1, R.drawable.doom_poster2,
            R.drawable.doom_poster3, R.drawable.doom_poster4, R.drawable.doom_poster5, R.drawable.doom_poster6};
    private static final long DOOMSDAY = 1797445800000L;
    private final MainActivity app;
    private final Design ui;
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private ExoPlayer intro;
    private PlayerView video;
    private Runnable timeout;

    DoomMode(MainActivity app) {
        this.app = app;
        ui = app.ui;
    }

    void transition(Runnable finish) {
        if (!ui.motion()) { finish.run(); return; }
        app.music.pause();
        if (!ui.doom) { emblem(false, finish); return; }
        app.page("intro", () -> emblem(true, finish));
        final int page = app.generation;
        Runnable onward = () -> {
            if (app.generation == page) emblem(true, finish);
        };
        FrameLayout scene = new FrameLayout(app);
        scene.setBackgroundColor(Color.BLACK);
        video = new PlayerView(app);
        video.setUseController(false);
        boolean landscape = app.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        video.setResizeMode(landscape ? AspectRatioFrameLayout.RESIZE_MODE_FIT : AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        scene.addView(video, ui.frame(MATCH, MATCH, Gravity.FILL));
        TextView skip = ui.button("Tap to skip", onward);
        FrameLayout.LayoutParams skipPosition = ui.frame(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
        skipPosition.bottomMargin = ui.dp(19);
        skipPosition.rightMargin = ui.dp(18);
        scene.addView(skip, skipPosition);
        app.setBody(scene);
        intro = new ExoPlayer.Builder(app).build();
        intro.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true);
        video.setPlayer(intro);
        intro.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_ENDED) app.main.post(onward);
            }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                app.main.post(onward);
            }
        });
        int asset = landscape ? R.raw.doom_intro_landscape : R.raw.doom_intro_portrait;
        intro.setMediaItem(MediaItem.fromUri(Uri.parse(
                ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + app.getPackageName() + "/" + asset)));
        intro.prepare();
        intro.play();
        timeout = onward;
        app.main.postDelayed(timeout, 12_000);
    }

    private void emblem(boolean entering, Runnable done) {
        releaseIntro();
        app.page("doom-seal", done);
        FrameLayout scene = new FrameLayout(app);
        scene.setBackground(ui.radial(0xff244734, ui.background(), .5f, .46f, 335));
        Seal seal = new Seal(true);
        scene.addView(seal, ui.frame(MATCH, MATCH, Gravity.FILL));
        LinearLayout title = ui.column();
        title.setGravity(Gravity.CENTER);
        ui.centered(title, ui.icon(R.drawable.ic_doom, 0xffc6e9ce), 102, 102, 0);
        TextView headline = ui.heading(entering ? "THE AGE OF DOOM" : "DEKHOPUR", 37);
        headline.setGravity(Gravity.CENTER);
        ui.centered(title, headline, WRAP, WRAP, 30);
        TextView small = ui.eyebrow(entering ? "THE MULTIVERSE IS UNDER NEW RULE" : "THE TAKEOVER HAS ENDED");
        ui.centered(title, small, WRAP, WRAP, 11);
        scene.addView(title, ui.frame(MATCH, WRAP, Gravity.CENTER));
        scene.setOnClickListener(view -> done.run());
        app.setBody(scene);
        ui.enter(title, 160);
        int page = app.generation;
        app.main.postDelayed(() -> { if (app.generation == page) done.run(); }, 2400);
    }

    void addEvent(LinearLayout feed) {
        FrameLayout band = new FrameLayout(app);
        band.setBackground(ui.gradient(0xff19352a, 0xff080e0a, 9, 0x77568a70));
        band.setClipToOutline(true);
        art(layer(band, MATCH, 18, Gravity.BOTTOM, .30f), R.drawable.doom_horiz2, 960, 150);
        LinearLayout bandContent = ui.column();
        ui.pad(bandContent, 11, 10, 11, 8);
        LinearLayout top = ui.row();
        top.addView(new Seal(false), new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)));
        LinearLayout words = ui.column();
        ui.pad(words, 9, 0, 2, 0);
        ui.add(words, ui.text("DEKHOPUR • LIMITED EVENT", 7, 0xffa5cbb6, true), 0);
        TextView name = ui.text("THE AGE OF DOOM", 13, 0xffe2f0e5, true);
        name.setLetterSpacing(.05f);
        ui.add(words, name, 3);
        ui.add(words, ui.text("THE MULTIVERSE IS UNDER NEW RULE", 7, 0xffa5cbb6, true), 3);
        top.addView(words, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView explore = ui.action("EXPLORE ›", 0xffd9e9df, 0, 8, () -> app.catalogue.openBrowse(false));
        explore.setTextSize(9);
        explore.setLetterSpacing(.09f);
        ui.pad(explore, 4, 0, 0, 0);
        top.addView(explore, new LinearLayout.LayoutParams(WRAP, ui.dp(32)));
        bandContent.addView(top);
        View divider = new View(app);
        divider.setBackgroundColor(0x3b8ab49e);
        LinearLayout.LayoutParams rule = new LinearLayout.LayoutParams(MATCH, ui.dp(1));
        rule.topMargin = ui.dp(7);
        bandContent.addView(divider, rule);
        LinearLayout clockRow = ui.row();
        clockRow.setGravity(Gravity.CENTER);
        TextView clockLabel = ui.text("DOOMSDAY", 9, 0xffa5cbb6, true);
        clockLabel.setLetterSpacing(.15f);
        clockRow.addView(clockLabel);
        TextView clock = clock("", 14);
        LinearLayout.LayoutParams clockSize = new LinearLayout.LayoutParams(WRAP, WRAP);
        clockSize.leftMargin = ui.dp(11);
        clockRow.addView(clock, clockSize);
        ui.add(bandContent, clockRow, 7);
        band.addView(bandContent, ui.frame(MATCH, WRAP, Gravity.CENTER_VERTICAL));
        addMargins(feed, band, 8, 20);

        LinearLayout teaser = ui.column();
        FrameLayout frame = new FrameLayout(app);
        frame.setBackground(ui.gradient(0xff1d3223, 0xff101810, 8, 0xff37694b));
        frame.setClipToOutline(true);
        ImageView movie = ui.image(8);
        movie.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(movie, ui.frame(MATCH, MATCH, Gravity.FILL));
        Glide.with(movie).load(R.drawable.doom_doomsday).fitCenter().override(1280, 489).into(movie);
        RootsLayers roots = new RootsLayers();
        frame.addView(roots, ui.frame(MATCH, MATCH, Gravity.FILL));
        int posterHeight = Math.max(110, Math.min(300,
                (app.getResources().getConfiguration().screenWidthDp - 72) * 584 / 1530));
        teaser.addView(frame, new LinearLayout.LayoutParams(MATCH, ui.dp(posterHeight)));
        ui.add(teaser, ui.eyebrow("SEALED BY DOOM • COMING SOON"), 5);
        TextView sealMessage = ui.text("", 12, 0xffa5d7b3, false);
        sealMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        sealMessage.setVisibility(View.GONE);
        teaser.setContentDescription("Avengers: Doomsday. Sealed by Doom.");
        teaser.setOnClickListener(view -> {
            if (ui.motion()) frame.animate().scaleX(.98f).scaleY(.98f).setDuration(140)
                    .withEndAction(() -> frame.animate().scaleX(1).scaleY(1).setDuration(240).start()).start();
            roots.replay();
            sealMessage.setText(System.currentTimeMillis() < DOOMSDAY
                    ? "Your time has not yet come. " + countdown()
                    : "Doomsday has arrived. Check the catalogue for availability.");
            sealMessage.setVisibility(View.VISIBLE);
            sealMessage.post(() -> sealMessage.requestRectangleOnScreen(
                    new Rect(0, 0, sealMessage.getWidth(), Math.max(sealMessage.getHeight(), ui.dp(20)))));
        });
        teaser.setFocusable(true);
        LinearLayout feature = ui.column();
        ui.add(feature, teaser, 0);
        ui.add(feature, sealMessage, 4);
        addMargins(feed, feature, 28, 36);
    }

    ImageView posterLayer(FrameLayout parent) {
        return layer(parent, MATCH, MATCH, Gravity.FILL, 1);
    }

    void bindPoster(ImageView image, String key) {
        int resource = POSTER_ROOTS[(key.hashCode() & Integer.MAX_VALUE) % POSTER_ROOTS.length];
        art(image, resource, 360, 540);
    }

    void decoratePoster(FrameLayout parent, String key) {
        bindPoster(posterLayer(parent), key);
    }

    void decorateMediaTile(FrameLayout parent) {
        art(posterLayer(parent), R.drawable.doom_poster3, 360, 540);
    }

    void decorateCategory(FrameLayout parent) {
        ImageView image = layer(parent, MATCH, MATCH, Gravity.FILL, 1);
        image.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRect(Math.round(view.getWidth() * .71f), 0, view.getWidth(), view.getHeight());
            }
        });
        image.setClipToOutline(true);
        art(image, R.drawable.doom_hero1, 1280, 720);
    }

    void decorateHero(FrameLayout parent) {
        ImageView image = lowerFrame(parent);
        image.setAlpha(.9f);
        if (ui.motion()) parent.addView(new RootVein(), ui.frame(MATCH, 23, Gravity.BOTTOM));
    }

    ImageView lowerFrame(FrameLayout parent) {
        ImageView image = layer(parent, MATCH, MATCH, Gravity.FILL, 1);
        int resource = app.getResources().getConfiguration().screenWidthDp >= 650
                ? R.drawable.doom_hero2 : R.drawable.doom_hero1;
        art(image, resource, 1280, 720);
        return image;
    }

    private ImageView layer(FrameLayout parent, int width, int height, int gravity, float opacity) {
        ImageView image = new ImageView(app);
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setAlpha(opacity);
        parent.addView(image, ui.frame(width, height, gravity));
        return image;
    }

    private void art(ImageView image, int resource, int width, int height) {
        if (Integer.valueOf(resource).equals(image.getTag())) return;
        image.setTag(resource);
        Glide.with(image).load(resource).dontTransform().override(width, height).into(image);
    }

    private void addMargins(LinearLayout parent, View view, int top, int side) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        int margin = Math.min(side, Math.round(app.getResources().getConfiguration().screenWidthDp * .085f));
        p.setMargins(ui.dp(margin), ui.dp(top), ui.dp(margin), 0);
        parent.addView(view, p);
    }

    void addCountdownBar(LinearLayout layout) {
        TextView text = clock("DOOMSDAY  •  ", 11);
        text.setLetterSpacing(.06f);
        text.setGravity(Gravity.CENTER);
        text.setBackground(ui.gradient(0xff13251a, 0xff080f0b, 0, 0x51557e65));
        layout.addView(text, new LinearLayout.LayoutParams(MATCH, ui.dp(24)));
    }

    private TextView clock(String prefix, int size) {
        TextView text = ui.text(prefix + countdown(), size, 0xffb4e4c5, true);
        text.setTypeface(android.graphics.Typeface.MONOSPACE);
        Runnable clock = new Runnable() {
            @Override public void run() {
                if (!text.isAttachedToWindow()) return;
                if (text.isShown()) text.setText(prefix + countdown());
                app.main.postDelayed(this, 1000);
            }
        };
        text.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) { app.main.post(clock); }
            @Override public void onViewDetachedFromWindow(View view) { app.main.removeCallbacks(clock); }
        });
        return text;
    }

    static String countdown() {
        long left = Math.max(0, (DOOMSDAY - System.currentTimeMillis()) / 1000);
        if (left == 0) return "DOOMSDAY HAS ARRIVED";
        return String.format(Locale.ROOT, "%02dD : %02dH : %02dM : %02dS",
                left / 86400, left / 3600 % 24, left / 60 % 60, left % 60);
    }

    void addAmbient(FrameLayout parent) {
        int edge = Math.min(132, Math.round(app.getResources().getConfiguration().screenWidthDp * .24f));
        art(layer(parent, edge, MATCH, Gravity.LEFT, .17f), R.drawable.doom_bg_left, 240, 768);
        art(layer(parent, edge, MATCH, Gravity.RIGHT, .17f), R.drawable.doom_bg_right, 240, 768);
        if (!ui.motion()) return;
        View spells = new View(app) {
            final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path shard = new Path();

            @Override protected void onDraw(Canvas canvas) {
                double seconds = SystemClock.uptimeMillis() / 1000.0;
                for (int index = 0; index < 5; index++) {
                    float fraction = (float) ((seconds * (.035 + index * .006) + index * .23) % 1);
                    float x = getWidth() * (index % 2 == 0 ? .07f : .94f)
                            + ui.dp(18) * (float) Math.sin(seconds + index);
                    float y = getHeight() * (1 - fraction);
                    int alpha = (int) ((index < 3 ? 48 : 82) * Math.sin(fraction * Math.PI));
                    glow.setColor(0xff8cebaa);
                    glow.setAlpha(alpha);
                    float size = ui.dp(index < 3 ? 5 : 2);
                    shard.rewind();
                    shard.moveTo(x, y - size);
                    shard.lineTo(x + size / 2, y);
                    shard.lineTo(x, y + size);
                    shard.lineTo(x - size / 2, y);
                    shard.close();
                    canvas.drawPath(shard, glow);
                }
                if (isShown() && hasWindowFocus()) postInvalidateDelayed(48);
            }

            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (focused) invalidate();
            }
        };
        spells.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        parent.addView(spells, ui.frame(MATCH, MATCH, Gravity.FILL));
    }

    void pause() { if (intro != null) intro.pause(); }

    void releaseIntro() {
        if (timeout != null) app.main.removeCallbacks(timeout);
        timeout = null;
        if (video != null) video.setPlayer(null);
        video = null;
        if (intro != null) intro.release();
        intro = null;
    }

    void destroy() {
        releaseIntro();
        decoder.shutdownNow();
    }

    private final class RootsLayers extends FrameLayout {
        private final ImageView still;
        private final ImageView moving;
        private final Rect visible = new Rect();
        private final ViewTreeObserver.OnScrollChangedListener scroll = this::visibility;
        private boolean requested;
        private boolean playOnVisible = ui.motion();

        RootsLayers() {
            super(app);
            still = layer(this, MATCH, MATCH, Gravity.FILL, 1);
            art(still, R.drawable.doom_roots_final, 1152, 440);
            moving = layer(this, MATCH, MATCH, Gravity.FILL, 1);
            moving.setVisibility(INVISIBLE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            getViewTreeObserver().addOnScrollChangedListener(scroll);
            post(this::visibility);
        }

        @Override protected void onDetachedFromWindow() {
            getViewTreeObserver().removeOnScrollChangedListener(scroll);
            if (Build.VERSION.SDK_INT >= 28) stopAnimation();
            super.onDetachedFromWindow();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            post(this::visibility);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            visibility();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (moving != null) visibility();
        }

        void replay() {
            if (!ui.motion()) return;
            playOnVisible = true;
            if (Build.VERSION.SDK_INT >= 28) stopAnimation();
            visibility();
        }

        private void visibility() {
            boolean onScreen = isShown() && hasWindowFocus() && getLocalVisibleRect(visible)
                    && visible.height() >= Math.max(1, getHeight() / 3);
            if (Build.VERSION.SDK_INT >= 28) {
                if (onScreen && playOnVisible) startAnimation();
                else if (!onScreen) stopAnimation();
            } else if (onScreen && playOnVisible) {
                playOnVisible = false;
                still.animate().scaleX(1.025f).scaleY(1.025f).setDuration(460)
                        .withEndAction(() -> still.animate().scaleX(1).scaleY(1).setDuration(460).start()).start();
            }
        }

        @androidx.annotation.RequiresApi(28)
        private void startAnimation() {
            if (moving.getDrawable() instanceof AnimatedImageDrawable) {
                AnimatedImageDrawable animation = (AnimatedImageDrawable) moving.getDrawable();
                playOnVisible = false;
                moving.setVisibility(VISIBLE);
                still.setVisibility(INVISIBLE);
                animation.start();
                return;
            }
            if (requested || decoder.isShutdown()) return;
            requested = true;
            int width = Math.min(960, Math.max(1, getWidth()));
            decoder.execute(() -> {
                try {
                    Drawable drawable = ImageDecoder.decodeDrawable(
                            ImageDecoder.createSource(app.getResources(), R.drawable.doom_roots_animation),
                            (spec, info, source) -> spec.setTargetSize(width, Math.max(1, width * 366 / 960)));
                    if (!(drawable instanceof AnimatedImageDrawable)) return;
                    app.main.post(() -> {
                        AnimatedImageDrawable growing = (AnimatedImageDrawable) drawable;
                        growing.setRepeatCount(0);
                        growing.registerAnimationCallback(new Animatable2.AnimationCallback() {
                            @Override public void onAnimationEnd(Drawable ended) {
                                if (!growing.isRunning()) {
                                    still.setVisibility(VISIBLE);
                                    moving.setVisibility(INVISIBLE);
                                }
                            }
                        });
                        moving.setImageDrawable(growing);
                        visibility();
                    });
                } catch (java.io.IOException | IllegalArgumentException unavailable) {
                    android.util.Log.w("Dekhopur", "Could not decode the bundled Doom roots animation", unavailable);
                }
            });
        }

        @androidx.annotation.RequiresApi(28)
        private void stopAnimation() {
            if (moving.getDrawable() instanceof AnimatedImageDrawable) {
                AnimatedImageDrawable animation = (AnimatedImageDrawable) moving.getDrawable();
                if (animation.isRunning()) animation.stop();
            }
            still.setVisibility(VISIBLE);
            moving.setVisibility(INVISIBLE);
        }
    }

    private final class RootVein extends View {
        private static final int PHASES = 40;
        private final Path root = new Path();
        private final Path branches = new Path();
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final DashPathEffect[] phases = new DashPathEffect[PHASES];

        RootVein() {
            super(app);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            root.moveTo(0, 18);
            root.cubicTo(12, 4, 25, 30, 40, 18);
            root.cubicTo(55, 6, 68, 5, 82, 18);
            root.cubicTo(96, 31, 110, 31, 125, 18);
            root.cubicTo(140, 5, 150, 5, 165, 18);
            root.cubicTo(180, 31, 188, 30, 200, 18);
            for (float[] twig : new float[][]{{40, 30, 8, 22, 2}, {40, 48, 27, 58, 35},
                    {82, 91, 7, 105, 2}, {125, 115, 28, 104, 34}, {165, 175, 8, 185, 2}}) {
                branches.moveTo(twig[0], 18);
                branches.quadTo(twig[1], twig[2], twig[3], twig[4]);
            }
            for (int i = 0; i < PHASES; i++) phases[i] = new DashPathEffect(new float[]{9, 55}, 64f * i / PHASES);
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(getWidth() / 200f, getHeight() / 36f);
            line.setPathEffect(null);
            line.setColor(0xff15291c);
            line.setStrokeWidth(5);
            canvas.drawPath(root, line);
            line.setColor(0xff294d32);
            line.setStrokeWidth(2);
            canvas.drawPath(branches, line);
            line.setColor(0xff4e8057);
            line.setStrokeWidth(1.6f);
            canvas.drawPath(root, line);
            line.setColor(0xe6a4efae);
            line.setStrokeWidth(1.4f);
            line.setPathEffect(phases[PHASES - 1 - (int) ((SystemClock.uptimeMillis() % 5000) * PHASES / 5000)]);
            canvas.drawPath(root, line);
            canvas.restore();
            if (isShown() && hasWindowFocus()) postInvalidateDelayed(42);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (focused) invalidate();
        }
    }

    private final class Seal extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path rings = new Path();
        private final boolean large;
        private final long started = SystemClock.uptimeMillis();

        Seal(boolean large) {
            super(app);
            this.large = large;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float radius = Math.min(getWidth(), getHeight()) * (large ? .38f : .44f);
            canvas.save();
            canvas.translate(getWidth() * .5f, getHeight() * (large ? .47f : .49f));
            boolean motion = ui.motion();
            float elapsed = (SystemClock.uptimeMillis() - started) / 1000f;
            if (motion) canvas.rotate(elapsed * (large ? 15 : 4));
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(large ? 0x9d9deab9 : 0x508dce9e);
            paint.setStrokeWidth(ui.dp(1));
            for (float multiplier : RING_RADII) {
                canvas.drawCircle(0, 0, radius * multiplier, paint);
            }
            for (int tick = 0; tick < 48; tick++) {
                canvas.drawLine(0, -radius, 0, -radius * (tick % 6 == 0 ? .88f : .95f), paint);
                canvas.rotate(360f / 48f);
            }
            for (int triangle = 0; triangle < 2; triangle++) {
                rings.rewind();
                for (int i = 0; i < 3; i++) {
                    double angle = (i * 120 + triangle * 60 - 90) * Math.PI / 180;
                    float x = radius * .82f * (float) Math.cos(angle);
                    float y = radius * .82f * (float) Math.sin(angle);
                    if (i == 0) rings.moveTo(x, y);
                    else rings.lineTo(x, y);
                }
                rings.close();
                canvas.drawPath(rings, paint);
            }
            canvas.restore();
            if (motion && isShown() && hasWindowFocus()) postInvalidateDelayed(38);
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (focused) invalidate();
        }
    }
}
