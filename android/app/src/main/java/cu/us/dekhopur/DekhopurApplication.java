package cu.us.dekhopur;

import android.app.Application;

import com.bumptech.glide.Glide;
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader;
import com.bumptech.glide.load.model.GlideUrl;

import java.io.InputStream;

public final class DekhopurApplication extends Application {
    DekhopurApi api;

    @Override public void onCreate() {
        super.onCreate();
        api = new DekhopurApi(new SecureSessionStore(this));
        // First-party poster fallbacks require a session. OkHttp scopes its cookies to Dekhopur.
        Glide.get(this).getRegistry().replace(GlideUrl.class, InputStream.class,
                new OkHttpUrlLoader.Factory(api.media));
    }
}
