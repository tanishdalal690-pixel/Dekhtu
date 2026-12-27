package fun.dekhopur.tv;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import android.net.Uri;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web, playback;
    private TvUpdater updater;
    private FrameLayout root;
    private View video;
    private WebChromeClient chrome;
    private WebChromeClient.CustomViewCallback cb;
    private String remoteScript;
    private String cinemaScript;
    private boolean insidePlayer, waiting;
    private int generation;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        web.setBackgroundColor(0xff101010);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.requestFocus();
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        CookieManager.getInstance().setAcceptCookie(true);
        try (InputStream in = getAssets().open("tv-remote.js")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n=in.read(buf))!=-1) bytes.write(buf,0,n);
            remoteScript = new String(bytes.toByteArray(),StandardCharsets.UTF_8);
        } catch (Exception e) { remoteScript = null; }
        try (InputStream in = getAssets().open("tv-cinema.js")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n=in.read(buf))!=-1) bytes.write(buf,0,n);
            cinemaScript = new String(bytes.toByteArray(),StandardCharsets.UTF_8);
        } catch (Exception ignored) { cinemaScript = null; }
        installFrameControls(web);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { return openPlayback(url); }
            @Override public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return request.isForMainFrame() && openPlayback(request.getUrl().toString());
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon) {
                generation++; waiting=false; insidePlayer=false;
            }
            @Override public void onPageFinished(WebView w,String url) {
                if (trusted(url) && remoteScript!=null) w.evaluateJavascript(remoteScript,null);
                if (trusted(url) && cinemaScript!=null) w.evaluateJavascript(cinemaScript,null);
            }
        });
        chrome = new WebChromeClient() {
            @Override public void onShowCustomView(View v,CustomViewCallback c) {
                if(video!=null) { c.onCustomViewHidden(); return; }
                insidePlayer=false; video=v; cb=c; web.setVisibility(View.GONE);
                root.addView(v,new FrameLayout.LayoutParams(-1,-1));
                getWindow().getDecorView().setSystemUiVisibility(5894);
                v.requestFocus();
            }
            @Override public void onHideCustomView() { hideVideo(); }
        };
        web.setWebChromeClient(chrome);
        web.loadUrl("https://dekhopur.fun/tv?tv=1");
        updater = new TvUpdater(this);
        updater.check();
    }

    @Override protected void onResume() {
        super.onResume();
        if (updater != null) updater.resumeInstall();
    }

    private void installFrameControls(WebView view) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try (InputStream in = getAssets().open("frame-focus.js");
                 java.util.Scanner scanner = new java.util.Scanner(in, "UTF-8")) {
                scanner.useDelimiter("\\A");
                if (scanner.hasNext()) WebViewCompat.addDocumentStartJavaScript(view, scanner.next(), java.util.Collections.singleton("*"));
            } catch (Exception ignored) { /* Native D-pad handling remains available. */ }
        }
    }
    private boolean openPlayback(String url) {
        if (!trusted(url)) return false;
        String path = Uri.parse(url).getPath();
        if (!("/watch/movie".equals(path) || "/watch/endgame".equals(path) ||
              "/nexstream-test".equals(path) || "/watch/series".equals(path))) return false;
        if (playback != null) return false;
        playback = new WebView(this);
        WebSettings settings = playback.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        installFrameControls(playback);
        playback.setBackgroundColor(0xff000000);
        playback.setWebChromeClient(chrome);
        playback.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String address) {
                if (trusted(address) && view == playback)
                    view.evaluateJavascript("(function(){const screen=document.querySelector('#screen,.screen');if(!screen)return;const css=document.createElement('style');css.textContent='.screen#screen,body .screen{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;border:none!important;border-radius:0!important;z-index:2147483000!important}.screen iframe,.screen video{width:100%!important;height:100%!important}html,body{overflow:hidden!important}*{cursor:none!important}';document.head.appendChild(css);const frame=screen.querySelector('iframe,video');if(frame)frame.focus();})()", null);
            }
        });
        root.addView(playback,new FrameLayout.LayoutParams(-1,-1));
        web.setVisibility(View.INVISIBLE);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        playback.requestFocus();
        playback.loadUrl(url);
        return true;
    }

    private void closePlayback() {
        WebView old = playback;
        playback = null;
        root.removeView(old);
        old.destroy();
        web.setVisibility(View.VISIBLE);
        web.requestFocus();
        getWindow().getDecorView().setSystemUiVisibility(0);
    }

    private boolean trusted(String url) {
        if(url==null) return false;
        Uri u=Uri.parse(url); String h=u.getHost();
        return "https".equals(u.getScheme()) && ("dekhopur.fun".equals(h) || "www.dekhopur.fun".equals(h) ||
            "dekhopur.com".equals(h) || "www.dekhopur.com".equals(h));
    }
    private void hideVideo() {
        insidePlayer=false;
        if(video==null) return;
        root.removeView(video); video=null;
        View owner = playback != null ? playback : web;
        owner.setVisibility(View.VISIBLE); owner.requestFocus();
        getWindow().getDecorView().setSystemUiVisibility(playback == null ? 0 : 5894);
        WebChromeClient.CustomViewCallback callback=cb; cb=null;
        if(callback!=null) callback.onCustomViewHidden();
    }
    private static String command(int code) {
        switch(code) {
            case KeyEvent.KEYCODE_DPAD_UP: return "up";
            case KeyEvent.KEYCODE_DPAD_DOWN: return "down";
            case KeyEvent.KEYCODE_DPAD_LEFT: return "left";
            case KeyEvent.KEYCODE_DPAD_RIGHT: return "right";
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A: return "ok";
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return "toggle";
            case KeyEvent.KEYCODE_MEDIA_PLAY: return "play";
            case KeyEvent.KEYCODE_MEDIA_PAUSE: return "pause";
            case KeyEvent.KEYCODE_MEDIA_STOP: return "stop";
            case KeyEvent.KEYCODE_MEDIA_REWIND: return "rewind";
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: return "forward";
            default: return null;
        }
    }
    private static boolean direction(String s) {
        return "left".equals(s)||"right".equals(s)||"up".equals(s)||"down".equals(s);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        String cmd=command(event.getKeyCode());
        if(cmd==null) return super.dispatchKeyEvent(event);
        if(video!=null || playback!=null || direction(cmd) || insidePlayer || !trusted(web.getUrl())) return super.dispatchKeyEvent(event);
        if(event.getAction()!=KeyEvent.ACTION_DOWN) return true;
        if(event.getRepeatCount()>0 && !direction(cmd)) return true;
        if(waiting) return true;
        waiting=true; final int page=generation; final int key=event.getKeyCode();
        String js="(function(){return window.__dpNativeRemote?window.__dpNativeRemote.handle("+JSONObject.quote(cmd)+"):{action:'unhandled'};})()";
        web.evaluateJavascript(js,result -> {
            waiting=false;
            if(page!=generation || isFinishing())return;
            try {
                JSONObject a=new JSONObject(result);
                String type=a.optString("action");
                if("tap".equals(type)) tap(web,(float)a.getDouble("x"),(float)a.getDouble("y"));
                else if("embedded".equals(type)) {
                    insidePlayer=true;
                    forwardKey(web,KeyEvent.KEYCODE_TAB);
                } else if("unhandled".equals(type)) forwardKey(target(),key);
            } catch(Exception ignored) { forwardKey(target(),key); }
        });
        return true;
    }
    private View target() { return video!=null?video:web; }
    private void forwardKey(View view,int key) {
        long now=SystemClock.uptimeMillis();
        view.dispatchKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,key,0));
        view.dispatchKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_UP,key,0));
    }
    // Real Android touchscreen events, not JavaScript click() or mouse events.
    private void tap(View view,float x,float y) {
        if(view.getWidth()<1 || view.getHeight()<1) return;
        long now=SystemClock.uptimeMillis();
        float tx=Math.max(0,Math.min(view.getWidth()-1,x*view.getWidth()));
        float ty=Math.max(0,Math.min(view.getHeight()-1,y*view.getHeight()));
        MotionEvent.PointerProperties prop=new MotionEvent.PointerProperties();
        prop.id=0; prop.toolType=MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords coord=new MotionEvent.PointerCoords();
        coord.x=tx; coord.y=ty; coord.pressure=1; coord.size=.1f;
        MotionEvent.PointerProperties[] props={prop}; MotionEvent.PointerCoords[] coords={coord};
        MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,1,props,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        coord.pressure=0;
        MotionEvent up=MotionEvent.obtain(now,now+45,MotionEvent.ACTION_UP,1,props,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        try { view.dispatchTouchEvent(down); view.dispatchTouchEvent(up); }
        finally { down.recycle(); up.recycle(); }
    }
    @Override public void onBackPressed() {
        if(video!=null) hideVideo();
        else if(playback!=null) closePlayback();
        else if(insidePlayer) {
            insidePlayer=false;
            web.evaluateJavascript("if(document.activeElement instanceof HTMLIFrameElement)document.activeElement.blur()",null);
        }
        else if(web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onDestroy() { if(playback!=null) closePlayback(); if(web!=null){root.removeView(web);web.destroy();} super.onDestroy(); }
}
