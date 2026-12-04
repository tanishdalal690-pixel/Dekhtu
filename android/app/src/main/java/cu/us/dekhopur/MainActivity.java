package cu.us.dekhopur;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.recyclerview.widget.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.ui.PlayerView;
import com.bumptech.glide.Glide;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final String BASE="https://dekhopur.us.ci";
 final ExecutorService io=Executors.newSingleThreadExecutor();
 final ArrayList<JSONObject> rows=new ArrayList<>(), filtered=new ArrayList<>();
 LinearLayout root; ExoPlayer player; String screen="login";
 final CookieManager cookies=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 @Override public void onCreate(Bundle b){super.onCreate(b);login();}
 void page(String title){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(16),dp(16),dp(12));root.setBackgroundColor(0xff101014);setContentView(root);TextView h=label(title,26);h.setTextColor(0xffff3949);root.addView(h);}
 TextView label(String t,int size){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(Color.WHITE);v.setPadding(0,dp(8),0,dp(8));return v;}
 Button button(String t,Runnable r){Button b=new Button(this);b.setText(t);b.setOnClickListener(v->r.run());return b;}
 String request(String path,JSONObject body)throws Exception{URI uri=URI.create(BASE+path);HttpURLConnection c=(HttpURLConnection)uri.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);try{for(Map.Entry<String,List<String>> e:cookies.get(uri,Collections.emptyMap()).entrySet())for(String v:e.getValue())c.addRequestProperty(e.getKey(),v);c.setRequestProperty("Accept","application/json");if(body!=null){c.setRequestMethod("POST");c.setRequestProperty("Origin",BASE);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes("UTF-8"));}}int status=c.getResponseCode();cookies.put(uri,c.getHeaderFields());if(status<200||status>=300)throw new IOException("Server returned "+status);try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toString("UTF-8");}}finally{c.disconnect();}}
 void login(){screen="login";page("DEKHOPUR");root.addView(label("Sign in to your account",18));EditText u=new EditText(this),p=new EditText(this);u.setHint("Username");p.setHint("Password");u.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffe50924));p.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffe50924));p.setInputType(129);root.addView(u);root.addView(p);CheckBox owner=new CheckBox(this);owner.setText("Owner sign in");root.addView(owner);TextView status=label("",14);Button go=new Button(this);go.setText("Sign in");go.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffe50924));go.setTextColor(Color.WHITE);root.addView(go);root.addView(status);go.setOnClickListener(v->{String name=u.getText().toString().trim(),pass=p.getText().toString();String endpoint=owner.isChecked()?"/api/owner":"/api/login";go.setEnabled(false);status.setText("Signing in…");io.execute(()->{try{JSONObject b=new JSONObject().put("username",name).put("password",pass);JSONObject result=new JSONObject(request(endpoint,b));if(result.has("error"))throw new IOException("Sign in rejected");runOnUiThread(()->{p.setText("");load();});}catch(Exception e){runOnUiThread(()->{go.setEnabled(true);status.setText("Sign in failed: "+(e instanceof IOException?e.getMessage():"Invalid server response"));});}});});}
 void load(){screen="loading";page("DEKHOPUR");root.addView(label("Loading catalogue…",18));io.execute(()->{try{JSONArray a=new JSONArray(request("/api/titles?compact=1&rev=18",null));ArrayList<JSONObject> data=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null)data.add(x);}runOnUiThread(()->{rows.clear();rows.addAll(data);home();});}catch(Exception e){runOnUiThread(()->{page("DEKHOPUR");root.addView(label("Catalogue unavailable. Your account may require profile selection.",16));root.addView(button("Retry",()->load()));root.addView(button("Sign in again",()->login()));});}});}
 void home(){screen="home";page("DEKHOPUR");EditText search=new EditText(this);search.setSingleLine();search.setHint("Search movies, series and anime");root.addView(search);RecyclerView grid=new RecyclerView(this);grid.setLayoutManager(new GridLayoutManager(this,getResources().getConfiguration().screenWidthDp>=600?5:3));root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));filtered.clear();filtered.addAll(rows);Cards adapter=new Cards();grid.setAdapter(adapter);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){filtered.clear();for(JSONObject x:rows)if(x.optString("title").toLowerCase(Locale.ROOT).contains(s.toString().toLowerCase(Locale.ROOT)))filtered.add(x);adapter.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});}
 class Holder extends RecyclerView.ViewHolder{ImageView image;TextView title;Holder(LinearLayout l,ImageView i,TextView t){super(l);image=i;title=t;}}
 class Cards extends RecyclerView.Adapter<Holder>{public int getItemCount(){return filtered.size();}public Holder onCreateViewHolder(ViewGroup parent,int type){LinearLayout l=new LinearLayout(MainActivity.this);l.setOrientation(1);l.setPadding(dp(4),dp(4),dp(4),dp(4));ImageView i=new ImageView(MainActivity.this);i.setScaleType(ImageView.ScaleType.CENTER_CROP);l.addView(i,new LinearLayout.LayoutParams(-1,dp(160)));TextView t=label("",13);t.setMaxLines(2);l.addView(t);return new Holder(l,i,t);}public void onBindViewHolder(Holder h,int pos){JSONObject x=filtered.get(pos);h.title.setText(x.optString("title"));String url=x.optString("poster_url");if(url.startsWith("/"))url=BASE+url;Glide.with(MainActivity.this).load(url).centerCrop().into(h.image);h.itemView.setOnClickListener(v->detail(x));}}
 void detail(JSONObject x){screen="detail";page(x.optString("title"));root.addView(button("Back to catalogue",()->home()));String url=x.optString("video_url");String path="";try{URI u=URI.create(url);if("https".equalsIgnoreCase(u.getScheme()))path=u.getPath().toLowerCase(Locale.ROOT);}catch(Exception ignored){}if(path.endsWith(".mp4")||path.endsWith(".m3u8"))root.addView(button("Play",()->play(url)));else root.addView(label("Native playback is not available for this source yet.",16));}
 void play(String url){screen="player";page("Now playing");PlayerView view=new PlayerView(this);root.addView(view,new LinearLayout.LayoutParams(-1,0,1));player=new ExoPlayer.Builder(this).build();view.setPlayer(player);player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();root.addView(button("Back",()->{release();home();}));}
 void release(){if(player!=null){player.release();player=null;}}
 @Override public void onBackPressed(){if(screen.equals("player")||screen.equals("detail")){release();home();}else super.onBackPressed();}
 @Override protected void onStop(){if(player!=null)player.pause();super.onStop();}
 @Override protected void onDestroy(){release();io.shutdownNow();super.onDestroy();}
}
