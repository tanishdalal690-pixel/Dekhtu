package cu.us.dekhopur;

import android.content.ContentResolver;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.AnimatedImageDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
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

import java.util.Locale;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

@OptIn(markerClass = UnstableApi.class)
final class DoomMode {
    private static final float[] RING_RADII = {1, .94f, .84f, .64f};
    private static final long DOOMSDAY = 1797445800000L;
    private final MainActivity app;
    private final Design ui;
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
        band.setBackground(ui.gradient(0xff263e2c, 0xff080e0a, 11, 0xff41634e));
        band.setClipToOutline(true);
        Seal circle = new Seal(false);
        band.addView(circle, ui.frame(240, 240, Gravity.CENTER_VERTICAL | Gravity.END));
        LinearLayout words = ui.column();
        ui.pad(words, 15, 15, 12, 12);
        ui.add(words, ui.eyebrow("DEKHOPUR • LIMITED EVENT"), 0);
        ui.add(words, ui.heading("THE AGE OF DOOM", 23), 4);
        ui.add(words, ui.text("THE MULTIVERSE IS UNDER NEW RULE", 10, 0xffb6d5c3, true), 5);
        TextView countdown = ui.text(countdown(), 15, 0xff9deab9, true);
        countdown.setTypeface(android.graphics.Typeface.MONOSPACE);
        ui.add(words, countdown, 8);
        TextView explore = ui.action("EXPLORE ›", 0xffc5efd3, 0, 8, () -> app.catalogue.browse("All", false));
        explore.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        ui.pad(explore, 0, 5, 0, 0);
        ui.add(words, explore, 0);
        band.addView(words, ui.frame(MATCH, WRAP, Gravity.CENTER_VERTICAL));
        addMargins(feed, band, 8);
        Runnable clock = new Runnable() {
            @Override public void run() {
                if (!band.isAttachedToWindow()) return;
                countdown.setText(countdown());
                app.main.postDelayed(this, 1000);
            }
        };
        band.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) { app.main.post(clock); }
            @Override public void onViewDetachedFromWindow(View view) { app.main.removeCallbacks(clock); }
        });

        LinearLayout teaser = ui.column();
        FrameLayout frame = new FrameLayout(app);
        frame.setBackground(ui.gradient(0xff1d3223, 0xff101810, 8, 0xff37694b));
        frame.setClipToOutline(true);
        ImageView movie = ui.image(8);
        movie.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(movie, ui.frame(MATCH, MATCH, Gravity.FILL));
        com.bumptech.glide.Glide.with(movie).load(R.drawable.doom_doomsday).fitCenter().into(movie);
        ImageView roots = ui.image(0);
        roots.setBackground(null);
        roots.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(roots, ui.frame(MATCH, MATCH, Gravity.FILL));
        com.bumptech.glide.Glide.with(roots).load(R.drawable.doom_roots_final).fitCenter().into(roots);
        if (Build.VERSION.SDK_INT >= 28 && ui.motion()) animateRoots(roots);
        int posterHeight = Math.max(110, Math.min(300,
                (app.getResources().getConfiguration().screenWidthDp - 30) * 584 / 1530));
        teaser.addView(frame, new LinearLayout.LayoutParams(MATCH, ui.dp(posterHeight)));
        ui.add(teaser, ui.eyebrow("SEALED BY DOOM • COMING SOON"), 5);
        TextView sealMessage = ui.text("", 12, 0xffa5d7b3, false);
        sealMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        sealMessage.setVisibility(View.GONE);
        teaser.setContentDescription("Avengers: Doomsday. Sealed by Doom.");
        teaser.setOnClickListener(view -> {
            if (ui.motion()) frame.animate().scaleX(.98f).scaleY(.98f).setDuration(140)
                    .withEndAction(() -> frame.animate().scaleX(1).scaleY(1).setDuration(240).start()).start();
            if (roots.getDrawable() instanceof Animatable) {
                Animatable growing = (Animatable) roots.getDrawable();
                growing.stop();
                growing.start();
            }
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
        addMargins(feed, feature, 10);
    }

    @androidx.annotation.RequiresApi(28)
    private void animateRoots(ImageView image) {
        int width = Math.min(1920, app.getResources().getDisplayMetrics().widthPixels);
        app.fetch(() -> ImageDecoder.decodeDrawable(
                ImageDecoder.createSource(app.getResources(), R.drawable.doom_roots_animation),
                (decoder, info, source) -> decoder.setTargetSize(width, Math.max(1, width * 733 / 1920))), drawable -> {
            if (!image.isAttachedToWindow()) return;
            com.bumptech.glide.Glide.with(image).clear(image);
            image.setImageDrawable(drawable);
            if (drawable instanceof AnimatedImageDrawable) {
                AnimatedImageDrawable animation = (AnimatedImageDrawable) drawable;
                animation.setRepeatCount(0);
                animation.start();
                image.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                    @Override public void onViewAttachedToWindow(View view) {}
                    @Override public void onViewDetachedFromWindow(View view) { animation.stop(); }
                });
            }
        }, ignored -> {});
    }

    private void addMargins(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.setMargins(ui.dp(15), ui.dp(top), ui.dp(15), 0);
        parent.addView(view, p);
    }

    static String countdown() {
        long left = Math.max(0, (DOOMSDAY - System.currentTimeMillis()) / 1000);
        if (left == 0) return "DOOMSDAY HAS ARRIVED";
        return String.format(Locale.ROOT, "%02dD : %02dH : %02dM : %02dS",
                left / 86400, left / 3600 % 24, left / 60 % 60, left % 60);
    }

    void addAmbient(FrameLayout parent) {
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
