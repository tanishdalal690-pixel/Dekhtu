package cu.us.dekhopur;

import android.content.Context;
import android.graphics.drawable.AnimatedImageDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class DoomProfileSmokeTest {
    @Test public void selectFamilyProfileAndKeepDoomActiveAcrossRestart() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        DekhopurApplication app = (DekhopurApplication) instrumentation.getTargetContext().getApplicationContext();
        DekhopurApi original = app.api;
        var prefs = app.getSharedPreferences("dekhopur", Context.MODE_PRIVATE);
        String fixtureSid = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        AtomicBoolean profileSelected = new AtomicBoolean(false);
        AtomicInteger titlesRequests = new AtomicInteger();
        AtomicInteger musicRequests = new AtomicInteger();
        String username = "viewer-" + System.nanoTime();
        OkHttpClient.Builder offline = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            String path = request.url().encodedPath();
            Response.Builder reply = new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK");
            String json = switch (path) {
                case "/api/login" -> {
                    reply.addHeader("Set-Cookie", "sid=" + fixtureSid + "; Path=/; Secure; HttpOnly; Max-Age=7200");
                    yield "{\"role\":\"customer\"}";
                }
                case "/api/me" -> "{\"username\":\"" + username + "\",\"display_name\":\"Viewer\",\"role\":\"customer\","
                        + "\"profile_selected\":" + profileSelected.get() + "}";
                case "/api/family-profiles" -> "{\"profiles\":[{\"id\":\"main\",\"name\":\"Viewer\",\"avatar\":\"🎬\"}]}";
                case "/api/family-select" -> {
                    profileSelected.set(true);
                    yield "{\"ok\":true}";
                }
                case "/api/titles" -> {
                    titlesRequests.incrementAndGet();
                    yield "[]";
                }
                case "/api/music-tracks" -> {
                    musicRequests.incrementAndGet();
                    yield "[]";
                }
                case "/api/home-continue" -> "[]";
                case "/api/home-discovery", "/api/bulk-anime", "/api/music-home-art" -> "{}";
                default -> throw new java.io.IOException("Unexpected test route " + path);
            };
            return reply.body(ResponseBody.create(json, MediaType.get("application/json"))).build();
        });
        DekhopurApi api = new DekhopurApi(HttpUrl.get(DekhopurApi.SITE), new DekhopurApi.Store() {
            @Override public String read() { return ""; }
            @Override public void write(String value) {}
        }, offline);
        api.post("login", Json.object());
        app.api = api;
        prefs.edit().remove("doom").commit();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            UiDevice phone = UiDevice.getInstance(instrumentation);
            get(phone, By.text("Who’s watching?"));
            get(phone, By.desc("Viewer")).click();
            get(phone, By.desc("Enter Doom")).click();
            UiObject2 skip = phone.wait(Until.findObject(By.text("Tap to skip")), 3000);
            if (skip != null) skip.click();
            get(phone, By.text("THE AGE OF DOOM"));
            get(phone, By.desc("Exit Doom"));
            assertTrue(prefs.getBoolean("doom", false));

            String teaser = "Avengers: Doomsday. Sealed by Doom.";
            get(phone, By.desc(teaser));
            scenario.onActivity(activity -> {
                View seal = find(activity.body, view -> teaser.contentEquals(
                        view.getContentDescription() == null ? "" : view.getContentDescription()));
                assertNotNull(seal);
                seal.performClick();
            });
            if (Build.VERSION.SDK_INT >= 28) {
                AtomicBoolean shouldAnimate = new AtomicBoolean();
                scenario.onActivity(activity -> shouldAnimate.set(activity.ui.motion()));
                if (shouldAnimate.get()) assertTrue("Bundled roots should replay", rootsAreAnimated(scenario));
            }

            AtomicReference<View> home = new AtomicReference<>();
            AtomicReference<View> browse = new AtomicReference<>();
            AtomicReference<View> search = new AtomicReference<>();
            AtomicReference<View> music = new AtomicReference<>();
            AtomicReference<View> shell = new AtomicReference<>();
            scenario.onActivity(activity -> {
                home.set(activity.body.getChildAt(0));
                shell.set(activity.viewport);
                activity.viewport.findViewWithTag("browse").performClick();
                browse.set(activity.body.getChildAt(0));
                activity.viewport.findViewWithTag("search").performClick();
                search.set(activity.body.getChildAt(0));
                EditText field = (EditText) find(activity.body, view -> view instanceof EditText);
                field.setText("Doom");
                activity.viewport.findViewWithTag("music").performClick();
                music.set(activity.body.getChildAt(0));
            });
            get(phone, By.text("Featured for you"));
            scenario.onActivity(activity -> {
                activity.viewport.findViewWithTag("home").performClick();
                assertSame(home.get(), activity.body.getChildAt(0));
                activity.viewport.findViewWithTag("browse").performClick();
                assertSame(browse.get(), activity.body.getChildAt(0));
                activity.viewport.findViewWithTag("search").performClick();
                assertSame(search.get(), activity.body.getChildAt(0));
                EditText field = (EditText) find(activity.body, view -> view instanceof EditText);
                assertEquals("Doom", field.getText().toString());
                activity.viewport.findViewWithTag("music").performClick();
                assertSame(music.get(), activity.body.getChildAt(0));
                assertSame(shell.get(), activity.viewport);
                activity.viewport.findViewWithTag("home").performClick();
            });
            assertEquals("Tabs should share one catalogue request", 1, titlesRequests.get());
            assertEquals("Music library should be reused", 1, musicRequests.get());

            scenario.recreate();
            get(phone, By.desc("Exit Doom"));
            get(phone, By.text("THE AGE OF DOOM"));
            get(phone, By.desc(teaser)).click();
            get(phone, By.text(Pattern.compile("^(Your time has not yet come|Doomsday has arrived).*")));
            get(phone, By.desc("Exit Doom")).click();
            get(phone, By.desc("Enter Doom"));
            assertFalse(prefs.getBoolean("doom", true));
            assertTrue(profileSelected.get());
            assertEquals("Recreation should read the fresh on-disk catalogue", 1, titlesRequests.get());
        } finally {
            prefs.edit().remove("doom").apply();
            app.api = original;
        }
    }

    @androidx.annotation.RequiresApi(28)
    private static boolean rootsAreAnimated(ActivityScenario<MainActivity> scenario) {
        AtomicBoolean playing = new AtomicBoolean();
        long timeout = SystemClock.uptimeMillis() + 4500;
        do {
            scenario.onActivity(activity -> playing.set(find(activity.body,
                    view -> view instanceof ImageView image && image.isShown()
                            && image.getDrawable() instanceof AnimatedImageDrawable roots && roots.isRunning()) != null));
            if (playing.get()) return true;
            SystemClock.sleep(40);
        } while (SystemClock.uptimeMillis() < timeout);
        return false;
    }

    private static View find(View root, java.util.function.Predicate<View> filter) {
        if (filter.test(root)) return root;
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = find(group.getChildAt(i), filter);
                if (child != null) return child;
            }
        }
        return null;
    }

    private static UiObject2 get(UiDevice device, BySelector selector) {
        UiObject2 result = device.wait(Until.findObject(selector), 12_000);
        if (result == null) {
            ByteArrayOutputStream hierarchy = new ByteArrayOutputStream();
            try {
                device.dumpWindowHierarchy(hierarchy);
                throw new AssertionError("Missing UI element " + selector + "\n"
                        + new String(hierarchy.toByteArray(), StandardCharsets.UTF_8));
            } catch (IOException unavailable) {
                throw new AssertionError("Missing UI element " + selector, unavailable);
            }
        }
        return result;
    }
}
