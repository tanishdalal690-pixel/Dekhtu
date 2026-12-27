package fun.dekhopur.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

final class TvUpdater {
    private static final String HOST = "dekhopur.fun";
    private static final String APK = "https://" + HOST + "/download/Dekhopur-TV.apk";
    private final Activity activity;
    private File awaitingPermission;

    TvUpdater(Activity activity) { this.activity = activity; }

    private HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(20000);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        if (connection.getResponseCode() != 200) {
            connection.disconnect();
            throw new IOException("Release unavailable");
        }
        return connection;
    }

    private PackageInfo installed() throws Exception {
        return activity.getPackageManager().getPackageInfo(activity.getPackageName(), PackageManager.GET_SIGNATURES);
    }

    void check() {
        new Thread(() -> {
            try {
                HttpURLConnection c = open("https://" + HOST + "/api/tv/version");
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] buffer = new byte[1024]; int n;
                    while ((n=in.read(buffer)) != -1) {
                        if (data.size()+n > 8192) return;
                        data.write(buffer,0,n);
                    }
                } finally { c.disconnect(); }
                JSONObject release = new JSONObject(data.toString("UTF-8"));
                int version = release.optInt("versionCode");
                String hash = release.optString("sha256");
                if (!release.optBoolean("configured") || version <= installed().versionCode ||
                    !APK.equals(release.optString("apkUrl")) || !hash.matches("(?i)[0-9a-f]{64}")) return;
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    new AlertDialog.Builder(activity).setTitle("Update Dekhopur TV")
                        .setMessage("Version " + release.optString("versionName") + " is available.")
                        .setPositiveButton("Update", (d,w) -> download(version,hash))
                        .setNegativeButton("Later",null).show();
                });
            } catch (Exception ignored) { /* An offline version check must not interrupt playback. */ }
        }, "tv-version").start();
    }

    private void download(int version, String expectedHash) {
        Toast.makeText(activity,"Downloading update…",Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            File temp = null;
            try {
                File dir = new File(activity.getCacheDir(),"updates");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
                temp = File.createTempFile("candidate-", ".apk",dir);
                MessageDigest hash = MessageDigest.getInstance("SHA-256");
                HttpURLConnection c = open(APK);
                try (InputStream in=c.getInputStream(); OutputStream out=new FileOutputStream(temp)) {
                    byte[] buf = new byte[32768]; int n; long total = 0;
                    while ((n=in.read(buf)) != -1) {
                        total += n;
                        if (total > 64L*1024*1024) throw new IOException();
                        hash.update(buf,0,n); out.write(buf,0,n);
                    }
                } finally { c.disconnect(); }
                StringBuilder hex = new StringBuilder();
                for(byte b:hash.digest()) hex.append(String.format(Locale.US,"%02x",b & 255));
                PackageInfo current = installed();
                PackageInfo next = activity.getPackageManager().getPackageArchiveInfo(temp.getAbsolutePath(),PackageManager.GET_SIGNATURES);
                if (!expectedHash.equalsIgnoreCase(hex.toString()) || next == null ||
                    !current.packageName.equals(next.packageName) || next.versionCode != version ||
                    next.versionCode <= current.versionCode || current.signatures == null ||
                    current.signatures.length == 0 || !Arrays.equals(current.signatures,next.signatures))
                    throw new IOException("Invalid release");
                File ready = temp; temp = null;
                activity.runOnUiThread(() -> install(ready));
            } catch(Exception e) {
                activity.runOnUiThread(() -> Toast.makeText(activity,"Update could not be verified. Try again later.",Toast.LENGTH_LONG).show());
            } finally { if(temp!=null) temp.delete(); }
        }, "tv-download").start();
    }

    private void install(File file) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
                awaitingPermission = file;
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:"+activity.getPackageName())));
                return;
            }
            Uri uri = FileProvider.getUriForFile(activity,activity.getPackageName()+".updates",file);
            activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch(RuntimeException e) {
            Toast.makeText(activity,"The TV could not open its package installer.",Toast.LENGTH_LONG).show();
        }
    }

    void resumeInstall() {
        File file = awaitingPermission;
        awaitingPermission = null;
        if (file!=null && (Build.VERSION.SDK_INT < 26 || activity.getPackageManager().canRequestPackageInstalls())) install(file);
    }
}
