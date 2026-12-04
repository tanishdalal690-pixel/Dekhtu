package cu.us.dekhopur;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.IOException;
import java.net.ProtocolException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

final class DekhopurApi {
    static final String SITE = "https://dekhopur.us.ci";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private final HttpUrl base;
    private final SessionCookies session;
    private final OkHttpClient client;
    final OkHttpClient media;

    interface Store {
        String read();
        void write(String value);
    }

    static final class Failure extends IOException {
        final int status;

        Failure(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    DekhopurApi(Store store) {
        this(HttpUrl.get(SITE), store);
    }

    DekhopurApi(HttpUrl base, Store store) {
        this(base, store, new OkHttpClient.Builder());
    }

    DekhopurApi(HttpUrl base, Store store, OkHttpClient.Builder transport) {
        this.base = base;
        session = new SessionCookies(base, store);
        client = transport
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(18, TimeUnit.SECONDS)
                .callTimeout(55, TimeUnit.SECONDS)
                .followRedirects(false)
                .retryOnConnectionFailure(false)
                .build();
        media = client.newBuilder()
                .cache(null)
                .callTimeout(0, TimeUnit.SECONDS)
                .followRedirects(true)
                .retryOnConnectionFailure(true)
                .followSslRedirects(false)
                .cookieJar(new CookieJar() {
                    @Override public List<Cookie> loadForRequest(HttpUrl url) {
                        return session.load(url);
                    }
                    @Override public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {}
                })
                .addNetworkInterceptor(chain -> {
                    if (!chain.request().url().isHttps()) {
                        throw new ProtocolException("Playback requires HTTPS.");
                    }
                    return chain.proceed(chain.request());
                })
                .build();
    }

    boolean hasSession() {
        return session.load(base).stream().anyMatch(cookie -> cookie.name().equals("sid"));
    }

    void clearSession() {
        session.clear();
    }

    Object get(String endpoint, String... parameters) throws IOException {
        return request(endpoint, null, false, parameters);
    }

    Object artwork(String endpoint, String... parameters) throws IOException {
        return request(endpoint, null, true, parameters);
    }

    Object post(String endpoint, JSONObject body) throws IOException {
        return request(endpoint, body, false);
    }

    private Object request(String endpoint, JSONObject body, boolean artwork, String... parameters) throws IOException {
        if (!endpoint.matches("[a-z0-9-]+")) throw new IllegalArgumentException("Invalid API path");
        HttpUrl.Builder url = base.newBuilder().addPathSegments("api/" + endpoint);
        for (int i = 0; i < parameters.length; i += 2) {
            url.addQueryParameter(parameters[i], parameters[i + 1]);
        }
        HttpUrl target = url.build();
        SessionCookies.Snapshot snapshot = session.snapshot(target);
        Request.Builder request = new Request.Builder().url(target)
                .header("Accept", "application/json")
                .header("User-Agent", "Dekhopur-Android/1.0");
        if (!snapshot.cookies.isEmpty()) {
            List<String> values = new ArrayList<>();
            for (Cookie cookie : snapshot.cookies) values.add(cookie.name() + "=" + cookie.value());
            request.header("Cookie", String.join("; ", values));
        }
        if (body != null) {
            request.header("Origin", base.scheme() + "://" + base.host()
                    + (base.port() == HttpUrl.defaultPort(base.scheme()) ? "" : ":" + base.port()));
            request.post(RequestBody.create(body.toString(), JSON));
        }
        okhttp3.Call call = client.newCall(request.build());
        if (artwork) call.timeout().timeout(8, TimeUnit.SECONDS);
        try (Response response = call.execute()) {
            ResponseBody responseBody = response.body();
            Object result = null;
            if (responseBody != null) {
                try {
                    result = new JSONTokener(responseBody.string()).nextValue();
                } catch (JSONException ignored) {
                    if (response.isSuccessful()) throw new IOException("Invalid response from Dekhopur.");
                }
            }
            if (!response.isSuccessful()) {
                String error = Json.str(Json.asObject(result), "error");
                throw new Failure(response.code(), Json.first(error, "Request failed (HTTP " + response.code() + ")."));
            }
            if (result == null) throw new IOException("Empty response from Dekhopur.");
            if (endpoint.equals("me") || endpoint.equals("login") || endpoint.equals("register")
                    || endpoint.equals("owner") || endpoint.equals("logout") || endpoint.equals("family-select")) {
                session.accept(snapshot, Cookie.parseAll(target, response.headers()), endpoint);
            }
            return result;
        }
    }

    private static final class SessionCookies {
        final HttpUrl base;
        final Store store;
        final List<Cookie> state = new ArrayList<>(2);
        long generation;

        SessionCookies(HttpUrl base, Store store) {
            this.base = base;
            this.store = store;
            String saved = store.read();
            if (saved != null) {
                for (String value : saved.split("\n")) {
                    Cookie cookie = Cookie.parse(base, value);
                    if (usable(cookie)) state.add(cookie);
                }
            }
        }

        synchronized List<Cookie> load(HttpUrl url) {
            if (!url.scheme().equals(base.scheme()) || !url.host().equals(base.host())
                    || url.port() != base.port()) return Collections.emptyList();
            List<Cookie> result = new ArrayList<>(2);
            for (Cookie cookie : state) if (usable(cookie) && cookie.matches(url)) result.add(cookie);
            return result;
        }

        synchronized Snapshot snapshot(HttpUrl url) {
            return new Snapshot(generation, load(url));
        }

        synchronized void accept(Snapshot snapshot, List<Cookie> updates, String endpoint) {
            if (snapshot.generation != generation) return;
            if (endpoint.equals("logout")) {
                clear();
                return;
            }
            if (updates.isEmpty()) return;
            if (endpoint.equals("login") || endpoint.equals("register") || endpoint.equals("owner")) {
                state.clear();
                generation++;
            }
            for (Cookie cookie : updates) {
                if (!validName(cookie) || !cookie.domain().equals(base.host())) continue;
                state.removeIf(old -> old.name().equals(cookie.name()));
                if (usable(cookie)) state.add(cookie);
            }
            if (endpoint.equals("family-select")) generation++;
            persist();
        }

        synchronized void clear() {
            generation++;
            state.clear();
            store.write("");
        }

        void persist() {
            List<String> values = new ArrayList<>(2);
            for (Cookie cookie : state) if (usable(cookie)) values.add(cookie.toString());
            store.write(String.join("\n", values));
        }

        static boolean validName(Cookie cookie) {
            return cookie.name().equals("sid") || cookie.name().equals("dp_view");
        }

        boolean usable(Cookie cookie) {
            return cookie != null && validName(cookie) && cookie.domain().equals(base.host())
                    && cookie.expiresAt() > System.currentTimeMillis()
                    && (cookie.name().equals("sid") ? cookie.value().matches("[0-9a-f]{64}")
                    : cookie.value().matches("main|[0-9a-f-]{36}"));
        }

        static final class Snapshot {
            final long generation;
            final List<Cookie> cookies;

            Snapshot(long generation, List<Cookie> cookies) {
                this.generation = generation;
                this.cookies = cookies;
            }
        }
    }
}
