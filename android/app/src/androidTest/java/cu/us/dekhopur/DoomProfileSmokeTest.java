package cu.us.dekhopur;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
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
import androidx.test.uiautomator.Direction;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.json.JSONArray;
import org.json.JSONObject;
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
                assertTrue("The Home view should stay attached while Music is selected", home.get().isAttachedToWindow());
                assertFalse("Only the selected tab should be visible", home.get().isShown());
                assertTrue("The Browse view should stay attached", browse.get().isAttachedToWindow());
                assertFalse("Hidden search should leave the accessibility tree", search.get().isShown());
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

    @Test public void browseOpensWebsiteStyleTitleEpisodesAndServerPicker() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        DekhopurApplication app = (DekhopurApplication) instrumentation.getTargetContext().getApplicationContext();
        DekhopurApi original = app.api;
        var prefs = app.getSharedPreferences("dekhopur", Context.MODE_PRIVATE);
        String username = "layout-viewer-" + System.nanoTime();
        String fixtureSid = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
        JSONObject series = Json.object("id", "tmdb-tv-700001", "title", "A test series",
                "original_language", "en", "episode_count", 2, "release_date", "2025-01-01");
        JSONObject movie = Json.object("id", "tmdb-movie-700002", "title", "A test movie",
                "original_language", "en", "release_date", "2026-01-01", "created_at", System.currentTimeMillis(),
                "video_url", "https://example.invalid/dekhopur.mp4");
        OkHttpClient.Builder offline = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            Response.Builder reply = new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK");
            String body = switch (request.url().encodedPath()) {
                case "/api/login" -> {
                    reply.addHeader("Set-Cookie", "sid=" + fixtureSid + "; Path=/; Secure; HttpOnly; Max-Age=7200");
                    yield "{}";
                }
                case "/api/me" -> Json.object("username", username, "role", "customer",
                        "profile_selected", true).toString();
                case "/api/titles" -> new JSONArray(java.util.Arrays.asList(series, movie)).toString();
                case "/api/title" -> ("tmdb-tv-700001".equals(request.url().queryParameter("id")) ? series : movie).toString();
                case "/api/title-extras" -> Json.object("description", "A description from the website catalogue.",
                        "facts", new JSONArray().put("2026").put("Family"),
                        "cast", new JSONArray().put(Json.object("name", "A cast member", "character", "Lead"))).toString();
                case "/api/anime-metadata" -> Json.object("seasons", new JSONArray()
                        .put(Json.object("number", 1, "name", "Season 1"))
                        .put(Json.object("number", 2, "name", "Season 2"))).toString();
                case "/api/anime-season" -> {
                    int season = "2".equals(request.url().queryParameter("season")) ? 2 : 1;
                    yield new JSONArray().put(Json.object("season", season, "episode", 1,
                            "name", season == 1 ? "The opening" : "The return",
                            "video_url", season == 1 ? "https://example.invalid/episode.mp4" : "",
                            "embed", season == 2)).toString();
                }
                case "/api/home-continue" -> new JSONArray().put(Json.object(
                        "id", "tmdb-tv-700001", "title", "A test series", "season", 2, "episode", 1,
                        "seconds", 0, "updated_at", System.currentTimeMillis())).toString();
                case "/api/episodes", "/api/mylist" -> "[]";
                case "/api/home-art", "/api/home-discovery", "/api/bulk-anime", "/api/resume-sync" -> "{}";
                case "/api/server-two" -> "{\"available\":false}";
                default -> throw new IOException("Unexpected test route " + request.url().encodedPath());
            };
            return reply.body(ResponseBody.create(body, MediaType.get("application/json"))).build();
        });
        DekhopurApi api = new DekhopurApi(HttpUrl.get(DekhopurApi.SITE), new DekhopurApi.Store() {
            @Override public String read() { return ""; }
            @Override public void write(String value) {}
        }, offline);
        api.post("login", Json.object());
        app.api = api;
        prefs.edit().putBoolean("doom", true).commit();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            UiDevice phone = UiDevice.getInstance(instrumentation);
            get(phone, By.desc("Browse")).click();
            get(phone, By.text("Explore the catalogue"));
            get(phone, By.descStartsWith("Marvel · "));
            scenario.onActivity(activity -> {
                View page = activity.body.findViewWithTag("browseCategories");
                assertNotNull("Browse should have a category viewport", page);
                assertTrue("Browse should display the category viewport", page.isShown());
                View category = page.findViewWithTag("Bollywood");
                assertNotNull("Browse should have the website’s Bollywood tile", category);
                assertTrue("The Bollywood tile should have a click action", category.hasOnClickListeners());
            });
            get(phone, By.desc("Search")).click();
            get(phone, By.desc("A test series")).click();
            get(phone, By.text("DEKHOPUR COLLECTION"));
            inScrollPage(phone, By.desc("Select season")).click();
            get(phone, By.text("Season 2")).click();
            openAndCheckWebsite(instrumentation, inScrollPage(phone, By.text("Open series page ↗")),
                    "https://dekhopur.us.ci/title?id=tmdb-tv-700001&season=2#episodes");
            inScrollPage(phone, By.desc("Episode 1 · The return")).click();
            get(phone, By.text("Choose a server"));
            get(phone, By.text("A test series · S2 E1"));
            get(phone, By.descStartsWith("Server 1 · ").enabled(true));
            get(phone, By.descStartsWith("Server 2 · ").enabled(true));
            get(phone, By.text("Cancel")).click();
            get(phone, By.desc("Episode 1 · The return"));
            if (Build.VERSION.SDK_INT >= 26) {
                inScrollPage(phone, By.desc("Episode 1 · The return")).click();
                openAndCheckWebsite(instrumentation, get(phone, By.descStartsWith("Server 1 · ").enabled(true)),
                        "https://dekhopur.us.ci/title?id=tmdb-tv-700001&season=2&episode=1&resume=1&mode=primary#episodes");
                inScrollPage(phone, By.desc("Episode 1 · The return")).click();
                openAndCheckWebsite(instrumentation, get(phone, By.descStartsWith("Server 2 · ").enabled(true)),
                        "https://dekhopur.us.ci/watch/series?id=tmdb-tv-700001&season=2&episode=1");
            }
            scenario.onActivity(activity -> assertEquals("title", activity.current));

            phone.pressBack();
            get(phone, By.desc("A test movie")).click();
            inScrollPage(phone, By.text("▶ Play").enabled(true)).click();
            get(phone, By.text("Choose a server"));
            get(phone, By.desc("Server 2 · Original Language"));
            get(phone, By.text("Cancel")).click();
            inScrollPage(phone, By.text("Cast"));
            scenario.onActivity(activity -> {
                assertEquals("title", activity.current);
                activity.catalogue.saved(true);
            });
            get(phone, By.descStartsWith("A test series, S2")).click();
            get(phone, By.text("DEKHOPUR COLLECTION"));
            inScrollPage(phone, By.desc("Episode 1 · The return"));
            scenario.onActivity(activity -> assertEquals("title", activity.current));
        } finally {
            prefs.edit().remove("doom").apply();
            app.api = original;
        }
    }

    private static void openAndCheckWebsite(Instrumentation instrumentation, UiObject2 button, String expectedUrl) {
        if (Build.VERSION.SDK_INT < 26) return;
        AtomicReference<Intent> opened = new AtomicReference<>();
        Instrumentation.ActivityMonitor monitor = new Instrumentation.ActivityMonitor() {
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent) {
                if (!Intent.ACTION_VIEW.equals(intent.getAction()) || !intent.hasCategory(Intent.CATEGORY_BROWSABLE)) {
                    return null;
                }
                opened.set(intent);
                return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null);
            }
        };
        instrumentation.addMonitor(monitor);
        try {
            button.click();
            instrumentation.waitForIdleSync();
            Intent intent = opened.get();
            assertNotNull("The control should launch the browser", intent);
            assertEquals(expectedUrl, intent.getDataString());
            assertTrue("The browser intent should carry only the web address", intent.getExtras() == null);
        } finally {
            instrumentation.removeMonitor(monitor);
        }
    }

    private static boolean rootsAreAnimated(ActivityScenario<MainActivity> scenario) {
        AtomicBoolean playing = new AtomicBoolean();
        long timeout = SystemClock.uptimeMillis() + 4500;
        do {
            scenario.onActivity(activity -> playing.set(find(activity.body,
                    view -> Build.VERSION.SDK_INT >= 28 && view instanceof ImageView image && image.isShown()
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

    private static UiObject2 inScrollPage(UiDevice phone, BySelector selector) {
        UiObject2 target = phone.wait(Until.findObject(selector), 2500);
        BySelector scrolling = By.clazz(android.widget.ScrollView.class).scrollable(true);
        for (int attempt = 0; target == null && attempt < 4; attempt++) {
            UiObject2 page = phone.findObject(scrolling);
            if (page == null) break;
            page.scroll(Direction.DOWN, .55f);
            target = phone.wait(Until.findObject(selector), 1500);
        }
        return target == null ? get(phone, selector) : target;
    }

    private static String describeHierarchy(String hierarchy) {
        var nodes = Pattern.compile("(text|content-desc)=\"([^\"]+)\"").matcher(hierarchy);
        java.util.List<String> labels = new java.util.ArrayList<>();
        while (nodes.find() && labels.size() < 32) labels.add(nodes.group(2));
        return "Visible items " + String.join(" | ", labels);
    }

    private static UiObject2 get(UiDevice device, BySelector selector) {
        UiObject2 result = device.wait(Until.findObject(selector), 12_000);
        if (result == null) {
            ByteArrayOutputStream hierarchy = new ByteArrayOutputStream();
            try {
                device.dumpWindowHierarchy(hierarchy);
                throw new AssertionError("Missing UI element " + selector
                        + " · " + describeHierarchy(new String(hierarchy.toByteArray(), StandardCharsets.UTF_8)));
            } catch (IOException unavailable) {
                throw new AssertionError("Missing UI element " + selector, unavailable);
            }
        }
        return result;
    }
}
