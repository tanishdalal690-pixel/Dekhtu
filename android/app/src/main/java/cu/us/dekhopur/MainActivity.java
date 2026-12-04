package cu.us.dekhopur;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static cu.us.dekhopur.Design.MATCH;
import static cu.us.dekhopur.Design.WRAP;

public final class MainActivity extends Activity {
    final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService reads = Executors.newFixedThreadPool(4);
    private final ExecutorService artwork = Executors.newFixedThreadPool(2);
    private final ExecutorService filtering = Executors.newSingleThreadExecutor();
    private final ExecutorService writes = Executors.newSingleThreadExecutor();
    private final Map<String, FrameLayout> tabs = new HashMap<>();
    private FrameLayout tabViewport;
    private LinearLayout tabLayout;
    private FrameLayout tabHost;
    private FrameLayout activeTab;
    Design ui;
    DekhopurApi api;
    SharedPreferences prefs;
    volatile JSONObject identity = new JSONObject();
    FrameLayout viewport;
    LinearLayout layout;
    FrameLayout body;
    String current = "";
    int generation;
    AccountScreens account;
    CatalogueScreens catalogue;
    PlayerScreen player;
    MusicScreen music;
    OwnerScreens owner;
    DoomMode doom;
    Consumer<Uri> imageResult;
    private Runnable back;
    private boolean destroyed;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("dekhopur", MODE_PRIVATE);
        ui = new Design(this);
        ui.doom = prefs.getBoolean("doom", false);
        api = ((DekhopurApplication) getApplication()).api;
        account = new AccountScreens(this);
        catalogue = new CatalogueScreens(this);
        player = new PlayerScreen(this);
        music = new MusicScreen(this);
        owner = new OwnerScreens(this);
        doom = new DoomMode(this);
        restore();
    }

    void restore() {
        if (!api.hasSession()) {
            account.login(false);
            return;
        }
        page("restore", null);
        loading("Connecting to Dekhopur…");
        fetch(() -> Json.asObject(api.get("me")), me -> {
            if (Json.str(me, "username").isEmpty()) {
                api.clearSession();
                account.login(false);
            } else {
                identity = me;
                if (me.optBoolean("profile_selected")) catalogue.home();
                else account.profiles(false);
            }
        }, error -> retry(error, this::restore, account::logout));
    }

    boolean signedIn() { return !Json.str(identity, "username").isEmpty(); }

    boolean isOwner() { return "owner".equals(Json.str(identity, "role")); }

    void page(String name, Runnable onBack) {
        navigate(name, onBack);
        viewport = new FrameLayout(this);
        if (ui.doom && !name.equals("intro") && !name.equals("player")) {
            viewport.setBackground(ui.radial(0xff13291d, ui.background(), .96f, .69f, 490));
        } else viewport.setBackgroundColor(ui.background());
        layout = ui.column();
        body = new FrameLayout(this);
        layout.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1));
        viewport.addView(layout, new FrameLayout.LayoutParams(MATCH, MATCH));
        if (ui.doom && !name.equals("intro") && !name.equals("doom-seal") && !name.equals("player")) {
            doom.addAmbient(viewport);
        }
        getWindow().setStatusBarColor(ui.background());
        getWindow().setNavigationBarColor(ui.background());
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            viewport.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bar = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(bar.left, bar.top, bar.right, bar.bottom);
                return insets;
            });
        }
        setContentView(viewport);
    }

    private void navigate(String name, Runnable onBack) {
        if (current.equals("player") && !name.equals("player")) player.close();
        if (current.equals("intro") && !name.equals("intro")) doom.releaseIntro();
        hideKeyboard();
        generation++;
        current = name;
        back = onBack;
    }

    void setBody(View view) {
        setBody(body, view);
    }

    void setBody(FrameLayout target, View view) {
        target.removeAllViews();
        target.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    boolean tab(String name, Runnable onBack) {
        FrameLayout target = tabs.get(name);
        boolean first = target == null;
        if (tabViewport == null) {
            shell(name, onBack);
            tabViewport = viewport;
            tabLayout = layout;
            tabHost = new FrameLayout(this);
            layout.removeViewAt(1);
            layout.addView(tabHost, 1, new LinearLayout.LayoutParams(MATCH, 0, 1));
            tabHost.addView(body, ui.frame(MATCH, MATCH, Gravity.FILL));
            activeTab = body;
            tabs.put(name, body);
            return true;
        }
        if (!first && viewport == tabViewport && current.equals(name) && body == target) {
            back = onBack;
            return false;
        }
        navigate(name, onBack);
        if (first) {
            target = new FrameLayout(this);
            tabHost.addView(target, ui.frame(MATCH, MATCH, Gravity.FILL));
            tabs.put(name, target);
        }
        boolean reattach = viewport != tabViewport;
        viewport = tabViewport;
        layout = tabLayout;
        body = target;
        if (activeTab != target) {
            if (activeTab != null) activeTab.setVisibility(View.GONE);
            target.setVisibility(View.VISIBLE);
            activeTab = target;
        }
        updateDock((LinearLayout) layout.getChildAt(2), name);
        if (reattach) setContentView(viewport);
        return first;
    }

    void invalidateTab(String name) {
        FrameLayout removed = tabs.remove(name);
        if (removed == null) return;
        tabHost.removeView(removed);
        if (activeTab == removed) activeTab = null;
    }

    void clearTabs() {
        catalogue.clearTabViews();
        tabs.clear();
        if (tabHost != null) tabHost.removeAllViews();
        tabViewport = null;
        tabLayout = null;
        tabHost = null;
        activeTab = null;
    }

    boolean retainsTab(FrameLayout target) { return tabs.containsValue(target); }

    void topBar(String title, Runnable onBack) {
        LinearLayout header = ui.row();
        ui.pad(header, 12, 2, 12, 2);
        header.setBackgroundColor(ui.doom ? 0xff0b120e : 0xff101014);
        if (onBack != null) header.addView(ui.action("‹", Color.WHITE, 0, 12, onBack));
        TextView heading = ui.heading(title, 21);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1));
        layout.addView(header, 0, new LinearLayout.LayoutParams(MATCH, ui.dp(56)));
    }

    void shell(String name, Runnable onBack) {
        page(name, onBack);
        LinearLayout header = ui.row();
        ui.pad(header, 15, 3, 8, 3);
        header.setBackground(ui.gradient(ui.doom ? 0xff1a3024 : 0xff19141d, ui.background(), 0, 0));
        ImageView logo = ui.icon(R.drawable.dekhopur_mark, ui.doom ? 0xffb6d5c3 : 0);
        logo.setContentDescription("Dekhopur Home");
        logo.setFocusable(true);
        logo.setOnClickListener(view -> catalogue.home());
        header.addView(logo, new LinearLayout.LayoutParams(ui.dp(32), ui.dp(32)));
        header.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        header.addView(toolIcon(R.drawable.ic_download, "Download Dekhopur", this::download));
        header.addView(toolIcon(R.drawable.ic_support, "Support", () -> {
            String tab = current;
            SupportScreens.form(this, "", () -> {
                if (tab.equals("music")) music.show();
                else if (!catalogue.restoreSection(tab)) catalogue.home();
            });
        }));
        if (isOwner()) header.addView(toolIcon(R.drawable.ic_studio, "Owner console", owner::menu));
        TextView profile = account.avatar(identity, 32);
        profile.setContentDescription("Profiles and My List");
        profile.setOnClickListener(view -> account.menu());
        profile.setFocusable(true);
        FrameLayout profileButton = new FrameLayout(this);
        profileButton.addView(profile, ui.frame(32, 32, Gravity.CENTER));
        header.addView(profileButton, new LinearLayout.LayoutParams(ui.dp(43), ui.dp(48)));
        header.addView(doomSwitch(() -> toggleDoom(null)));
        layout.addView(header, 0, new LinearLayout.LayoutParams(MATCH, ui.dp(54)));

        LinearLayout nav = ui.row();
        ui.pad(nav, 5, 1, 5, 1);
        nav.setBackground(ui.gradient(ui.doom ? 0xff203528 : 0xff28242f,
                ui.doom ? 0xff111d15 : 0xff17171d, 24, Design.STROKE));
        addNav(nav, "Home", "home", R.drawable.ic_home, catalogue::home);
        addNav(nav, "Browse", "browse", R.drawable.ic_browse, () -> catalogue.openBrowse(false));
        addNav(nav, "Search", "search", R.drawable.ic_search, () -> catalogue.openBrowse(true));
        addNav(nav, "Music", "music", R.drawable.ic_music, music::show);
        updateDock(nav, name);
        LinearLayout.LayoutParams dock = new LinearLayout.LayoutParams(MATCH, ui.dp(58));
        dock.setMargins(ui.dp(14), ui.dp(4), ui.dp(14), ui.dp(8));
        layout.addView(nav, dock);
    }

    private View toolIcon(int resource, String label, Runnable action) {
        FrameLayout target = new FrameLayout(this);
        target.addView(ui.icon(resource, Design.WHITE), ui.frame(23, 23, Gravity.CENTER));
        target.setContentDescription(label);
        int width = getResources().getConfiguration().screenWidthDp < 370 ? 36 : 46;
        target.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(width), ui.dp(48)));
        target.setFocusable(true);
        target.setOnClickListener(view -> action.run());
        return target;
    }

    void titleTools(Runnable restore, Runnable support) {
        LinearLayout header = ui.row();
        ui.pad(header, 14, 5, 18, 5);
        header.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        header.addView(doomSwitch(() -> toggleDoom(restore)));
        header.addView(toolIcon(R.drawable.ic_support, "Support", support));
        layout.addView(header, 0, new LinearLayout.LayoutParams(MATCH, ui.dp(55)));
    }

    private void download() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://github.com/tanishdalal690-pixel/Dekhtu/releases")));
        } catch (android.content.ActivityNotFoundException unavailable) {
            toast("Open the Dekhopur Android releases in a browser.");
        }
    }

    private View doomSwitch(Runnable action) {
        LinearLayout control = ui.row();
        ui.pad(control, 8, 4, 10, 4);
        control.setBackground(ui.gradient(0xff18231c, 0xff102219, 8, 0xff557e65));
        control.addView(ui.icon(R.drawable.ic_doom, 0xffa5d7b3),
                new LinearLayout.LayoutParams(ui.dp(20), ui.dp(20)));
        LinearLayout labels = ui.column();
        ui.pad(labels, 4, 0, 0, 0);
        ui.add(labels, ui.text(ui.doom ? "EXIT DOOM" : "ENTER DOOM", 10, 0xffd8e6dc, true), 0);
        ui.add(labels, ui.text(ui.doom ? "MODE ACTIVE" : "TAKEOVER", 7, 0xff98b6a2, true), 2);
        control.addView(labels);
        control.setContentDescription(ui.doom ? "Exit Doom" : "Enter Doom");
        control.setFocusable(true);
        control.setOnClickListener(view -> action.run());
        control.setLayoutParams(new LinearLayout.LayoutParams(WRAP, ui.dp(36)));
        return control;
    }

    private void addNav(LinearLayout nav, String title, String route, int icon, Runnable action) {
        LinearLayout item = ui.column();
        item.setGravity(Gravity.CENTER);
        item.setTag(route);
        item.setContentDescription(title);
        item.setFocusable(true);
        ui.centered(item, ui.icon(icon, 0), 22, 22, 0);
        TextView caption = ui.text(title, 11, Design.WHITE, true);
        caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ui.centered(item, caption, WRAP, WRAP, 3);
        item.setOnClickListener(view -> action.run());
        nav.addView(item, new LinearLayout.LayoutParams(0, MATCH, 1));
    }

    private void updateDock(LinearLayout nav, String route) {
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            boolean active = route.equals(item.getTag());
            int tint = active ? (ui.doom ? 0xff56ee8d : ui.accent()) : 0xffeeeef1;
            item.setSelected(active);
            item.setBackground(active ? ui.fill(ui.doom ? 0x226bf8a1 : 0x22ff587c, 20) : null);
            ((ImageView) item.getChildAt(0)).setColorFilter(tint);
            TextView caption = (TextView) item.getChildAt(1);
            caption.setTextColor(tint);
            caption.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    void loading(String label) {
        LinearLayout loading = ui.column();
        loading.setGravity(Gravity.CENTER);
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(ui.accent()));
        ui.centered(loading, progress, 35, 35, 0);
        ui.centered(loading, ui.paragraph(label), WRAP, WRAP, 16);
        setBody(loading);
    }

    LinearLayout form() {
        LinearLayout content = ui.column();
        ui.pad(content, 16, 14, 16, 24);
        ScrollView scroll = ui.scroll(content);
        setBody(scroll);
        return content;
    }

    void retry(Exception error, Runnable again, Runnable alternative) {
        LinearLayout content = form();
        ui.add(content, ui.heading("Something went wrong", 24), 8);
        ui.add(content, ui.paragraph(explain(error)), 10);
        ui.add(content, ui.primary("Try again", again), 18);
        if (alternative != null) ui.add(content, ui.button("Sign out", alternative), 8);
    }

    void alert(String title, String detail) {
        if (destroyed || isFinishing()) return;
        new AlertDialog.Builder(this).setTitle(title).setMessage(detail).setPositiveButton("OK", null).show();
    }

    void confirm(String title, String detail, String label, Runnable action) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(detail)
                .setNegativeButton("Cancel", null).setPositiveButton(label, (dialog, which) -> action.run()).show();
    }

    void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    String explain(Exception error) {
        if (error instanceof DekhopurApi.Failure) return error.getMessage();
        if (error instanceof java.net.SocketTimeoutException || error instanceof java.io.InterruptedIOException) {
            return "Dekhopur took too long to respond. Try again.";
        }
        return "Could not complete the request. Check your connection and try again.";
    }

    void expired() {
        owner.clear();
        api.clearSession();
        identity = new JSONObject();
        catalogue.clear();
        music.reset();
        account.login(false);
        toast("Sign in to continue.");
    }

    <T> void fetch(Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(reads, generation, job, success, fail);
    }

    <T> void fetchShared(Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(reads, -1, job, success, fail);
    }

    <T> void fetchTab(FrameLayout target, Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(reads, -1, job, value -> {
            if (retainsTab(target)) success.accept(value);
        }, error -> {
            if (!retainsTab(target)) return;
            if (signedIn() && error instanceof DekhopurApi.Failure
                    && ((DekhopurApi.Failure) error).status == 401) expired();
            else fail.accept(error);
        });
    }

    <T> void fetchArtwork(Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(artwork, -1, job, success, fail);
    }

    <T> void filterTab(FrameLayout target, Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(filtering, -1, job, value -> {
            if (retainsTab(target)) success.accept(value);
        }, error -> {
            if (retainsTab(target)) fail.accept(error);
        });
    }

    <T> void change(Callable<T> job, Consumer<T> success, Consumer<Exception> fail) {
        submit(writes, generation, job, success, fail);
    }

    void background(Callable<?> job) {
        submit(writes, -1, job, ignored -> {}, ignored -> {});
    }

    private <T> void submit(ExecutorService executor, int page, Callable<T> job,
                            Consumer<T> success, Consumer<Exception> fail) {
        if (destroyed) return;
        executor.execute(() -> {
            try {
                T value = job.call();
                main.post(() -> {
                    if (!destroyed && (page < 0 || generation == page)) success.accept(value);
                });
            } catch (Exception error) {
                main.post(() -> {
                    if (destroyed || page >= 0 && generation != page) return;
                    if (page >= 0 && signedIn() && error instanceof DekhopurApi.Failure
                            && ((DekhopurApi.Failure) error).status == 401) expired();
                    else fail.accept(error);
                });
            }
        });
    }

    void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused instanceof EditText) {
            InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
        }
    }

    void chooseImage(Consumer<Uri> result) {
        imageResult = result;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.setType("image/*");
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(picker, 45);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 45) return;
        Consumer<Uri> callback = imageResult;
        imageResult = null;
        if (callback != null && result == RESULT_OK && data != null && data.getData() != null) {
            callback.accept(data.getData());
        }
    }

    private void toggleDoom(Runnable restorePage) {
        String from = current;
        clearTabs();
        ui.doom = !ui.doom;
        prefs.edit().putBoolean("doom", ui.doom).apply();
        doom.transition(() -> {
            if (!signedIn()) account.login(false);
            else if (restorePage != null) restorePage.run();
            else if (from.equals("music")) music.show();
            else if (!catalogue.restoreSection(from)) catalogue.home();
        });
    }

    @Override public void onBackPressed() {
        if (current.equals("player") && player.exitFullscreen()) return;
        if (back != null) back.run();
        else super.onBackPressed();
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        player.configurationChanged(configuration);
        if (tabViewport == null) return;
        boolean visible = viewport == tabViewport;
        String previous = current;
        clearTabs();
        if (!visible) return;
        if (previous.equals("music")) music.show();
        else if (!catalogue.restoreSection(previous)) catalogue.home();
    }

    @Override protected void onStop() {
        player.pause();
        music.pause();
        doom.pause();
        super.onStop();
    }

    @Override protected void onDestroy() {
        player.close();
        music.reset();
        doom.destroy();
        main.removeCallbacksAndMessages(null);
        destroyed = true;
        reads.shutdownNow();
        artwork.shutdownNow();
        filtering.shutdownNow();
        writes.shutdown();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        super.onDestroy();
    }
}
