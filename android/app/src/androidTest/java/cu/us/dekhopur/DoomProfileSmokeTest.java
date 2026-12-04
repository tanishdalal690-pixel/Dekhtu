package cu.us.dekhopur;

import android.content.Context;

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
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import static org.junit.Assert.assertFalse;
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
                case "/api/me" -> "{\"username\":\"viewer\",\"display_name\":\"Viewer\",\"role\":\"customer\","
                        + "\"profile_selected\":" + profileSelected.get() + "}";
                case "/api/family-profiles" -> "{\"profiles\":[{\"id\":\"main\",\"name\":\"Viewer\",\"avatar\":\"🎬\"}]}";
                case "/api/family-select" -> {
                    profileSelected.set(true);
                    yield "{\"ok\":true}";
                }
                case "/api/titles", "/api/home-continue" -> "[]";
                case "/api/home-discovery" -> "{}";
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

            scenario.recreate();
            get(phone, By.desc("Exit Doom"));
            get(phone, By.text("THE AGE OF DOOM"));
            get(phone, By.desc("Avengers: Doomsday. Sealed by Doom.")).click();
            get(phone, By.text(Pattern.compile("^(Your time has not yet come|Doomsday has arrived).*")));
            get(phone, By.desc("Exit Doom")).click();
            get(phone, By.desc("Enter Doom"));
            assertFalse(prefs.getBoolean("doom", true));
            assertTrue(profileSelected.get());
        } finally {
            prefs.edit().remove("doom").apply();
            app.api = original;
        }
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
