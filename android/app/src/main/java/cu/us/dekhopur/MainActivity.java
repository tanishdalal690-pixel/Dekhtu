package cu.us.dekhopur;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.view.*;
import android.widget.FrameLayout;
import android.net.Uri;

public class MainActivity extends Activity {
 private WebView web; private FrameLayout root; private View full; private WebChromeClient.CustomViewCallback callback;
 @Override public void onCreate(Bundle state) {
 super.onCreate(state);
 root=new FrameLayout(this); web=new WebView(this); root.addView(web,new FrameLayout.LayoutParams(-1,-1)); setContentView(root);
 web.setBackgroundColor(0xff101010);
 WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
 web.setWebViewClient(new WebViewClient(){
 @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){ if(!r.isForMainFrame()) return false; Uri u=r.getUrl(); return !("https".equals(u.getScheme()) && "dekhopur.us.cu".equalsIgnoreCase(u.getHost())); }
 });
 web.setWebChromeClient(new WebChromeClient(){
 @Override public void onShowCustomView(View v, CustomViewCallback c){ if(full!=null){c.onCustomViewHidden();return;} full=v;callback=c;web.setVisibility(View.GONE);root.addView(v,new FrameLayout.LayoutParams(-1,-1));getWindow().getDecorView().setSystemUiVisibility(5894); }
 @Override public void onHideCustomView(){ exitFull(); }
 });
 web.setFocusable(true);web.setFocusableInTouchMode(true);web.requestFocus();
 if(state==null)web.loadUrl("https://dekhopur.us.cu");else web.restoreState(state);
 }
 private void exitFull(){if(full==null)return;root.removeView(full);full=null;web.setVisibility(View.VISIBLE);getWindow().getDecorView().setSystemUiVisibility(0);if(callback!=null){callback.onCustomViewHidden();callback=null;}}
 @Override public void onBackPressed(){if(full!=null)exitFull();else if(web.canGoBack())web.goBack();else super.onBackPressed();}
 @Override protected void onSaveInstanceState(Bundle b){web.saveState(b);super.onSaveInstanceState(b);}
 @Override protected void onPause(){web.onPause();super.onPause();}
 @Override protected void onResume(){super.onResume();web.onResume();}
 @Override protected void onDestroy(){root.removeView(web);web.destroy();super.onDestroy();}
}
