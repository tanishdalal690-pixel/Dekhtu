package cu.us.dekhopur;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.*;

public class DekhopurApiTest {
    private static final String SID = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String PROFILE = "a4473398-3cf6-4404-9897-b4e96812d74e";
    private MockWebServer server;
    private final MemoryStore store = new MemoryStore();
    private DekhopurApi api;

    @Before public void start() throws Exception {
        server = new MockWebServer();
        server.start();
        api = new DekhopurApi(server.url("/"), store);
    }

    @After public void stop() throws Exception { server.shutdown(); }

    @Test public void loginAndProfileCookiesSurviveRelaunchAndAreScoped() throws Exception {
        server.enqueue(json("{\"role\":\"customer\"}")
                .addHeader("Set-Cookie", "sid=" + SID + "; Path=/; Max-Age=1800; HttpOnly"));
        api.post("login", Json.object("username", "viewer", "password", "test-only-password"));
        assertTrue(api.hasSession());
        var login = server.takeRequest(1, TimeUnit.SECONDS);
        assertNotNull(login);
        assertEquals("POST", login.getMethod());
        assertEquals("/api/login", login.getPath());
        assertEquals(server.url("/").toString().replaceFirst("/$", ""), login.getHeader("Origin"));
        assertNull(login.getHeader("Cookie"));

        server.enqueue(json("{\"ok\":true}")
                .addHeader("Set-Cookie", "dp_view=" + PROFILE + "; Path=/; Max-Age=1800; HttpOnly"));
        api.post("family-select", Json.object("id", PROFILE));
        var select = server.takeRequest(1, TimeUnit.SECONDS);
        assertEquals("sid=" + SID, select.getHeader("Cookie"));

        DekhopurApi reopened = new DekhopurApi(server.url("/"), store);
        assertTrue(reopened.hasSession());
        server.enqueue(json("{\"username\":\"viewer\",\"profile_selected\":true}"));
        reopened.get("me");
        var me = server.takeRequest(1, TimeUnit.SECONDS);
        assertTrue(me.getHeader("Cookie").contains("dp_view=" + PROFILE));
        assertEquals(2, reopened.media.cookieJar().loadForRequest(server.url("/image")).size());
        HttpUrl otherPort = server.url("/").newBuilder().port(server.getPort() == 65535 ? 65000 : 65535).build();
        assertTrue(reopened.media.cookieJar().loadForRequest(otherPort).isEmpty());
        assertTrue(reopened.media.cookieJar().loadForRequest(HttpUrl.get("https://media.example/path")).isEmpty());
    }

    @Test public void logoutClearsBothCookiesEvenWhenServerOnlyExpiresSid() throws Exception {
        server.enqueue(json("{}").addHeader("Set-Cookie", "sid=" + SID + "; Path=/; Max-Age=1800"));
        api.post("owner", Json.object());
        server.enqueue(json("{}").addHeader("Set-Cookie", "dp_view=main; Path=/; Max-Age=1800"));
        api.post("family-select", Json.object("id", "main"));
        server.enqueue(json("{}").addHeader("Set-Cookie", "sid=; Path=/; Max-Age=0"));
        api.post("logout", Json.object());
        assertFalse(api.hasSession());
        assertEquals("", store.read());
    }

    @Test public void mapsWorkerErrorsAndPreservesEncodedQuery() throws Exception {
        server.enqueue(json("{\"error\":\"Owner access required\"}").setResponseCode(403));
        try {
            api.get("tmdb-search", "q", "a & b");
            fail("Expected failure from Worker");
        } catch (DekhopurApi.Failure error) {
            assertEquals(403, error.status);
            assertEquals("Owner access required", error.getMessage());
        }
        assertEquals("/api/tmdb-search?q=a%20%26%20b", server.takeRequest(1, TimeUnit.SECONDS).getPath());
    }

    @Test public void apiDoesNotFollowRedirectToWebLoginOrAnotherOrigin() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(302).addHeader("Location", "/login"));
        try {
            api.get("titles");
            fail("Expected HTTP redirect to remain visible");
        } catch (DekhopurApi.Failure error) {
            assertEquals(302, error.status);
        }
        assertEquals(1, server.getRequestCount());
    }

    private MockResponse json(String body) {
        return new MockResponse().setHeader("Content-Type", "application/json").setBody(body);
    }

    private static final class MemoryStore implements DekhopurApi.Store {
        private String text = "";
        @Override public String read() { return text; }
        @Override public void write(String value) { text = value; }
    }
}
