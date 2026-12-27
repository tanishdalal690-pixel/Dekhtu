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
    private WebView web;
    private TvUpdater updater;
    private FrameLayout root;
    private View video;
    private WebChromeClient.CustomViewCallback cb;
    private String remoteScript;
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
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try (InputStream in = getAssets().open("frame-focus.js");
                 java.util.Scanner scanner = new java.util.Scanner(in, "UTF-8")) {
                scanner.useDelimiter("\\A");
                if (scanner.hasNext()) WebViewCompat.addDocumentStartJavaScript(web, scanner.next(), java.util.Collections.singleton("*"));
            } catch (Exception ignored) { /* Native D-pad handling remains available. */ }
        }
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon) {
                generation++; waiting=false; insidePlayer=false;
            }
            @Override public void onPageFinished(WebView w,String url) {
                if (trusted(url) && remoteScript!=null) w.evaluateJavascript(remoteScript,null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View v,CustomViewCallback c) {
                if(video!=null) { c.onCustomViewHidden(); return; }
                insidePlayer=false; video=v; cb=c; web.setVisibility(View.GONE);
                root.addView(v,new FrameLayout.LayoutParams(-1,-1));
                getWindow().getDecorView().setSystemUiVisibility(5894);
                v.requestFocus();
            }
            @Override public void onHideCustomView() { hideVideo(); }
        });
        web.loadUrl("https://dekhopur.fun/tv?tv=1");
        updater = new TvUpdater(this);
        updater.check();
    }

    @Override protected void onResume() {
        super.onResume();
        if (updater != null) updater.resumeInstall();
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
        web.setVisibility(View.VISIBLE); web.requestFocus();
        getWindow().getDecorView().setSystemUiVisibility(0);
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
        if(video!=null || insidePlayer || !trusted(web.getUrl())) return super.dispatchKeyEvent(event);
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
        else if(insidePlayer) {
            insidePlayer=false;
            web.evaluateJavascript("if(document.activeElement instanceof HTMLIFrameElement)document.activeElement.blur()",null);
        }
        else if(web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onDestroy() { if(web!=null){root.removeView(web);web.destroy();} super.onDestroy(); }
}
