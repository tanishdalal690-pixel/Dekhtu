package cu.us.dekhopur;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.function.Consumer;

import static cu.us.dekhopur.CatalogueRules.anime;
import static cu.us.dekhopur.CatalogueRules.id;

final class PlaybackServers {
    private final MainActivity app;
    private final Design ui;
    private final JSONObject title;
    private final JSONObject episode;
    private final Consumer<Source> select;
    private final Dialog dialog;
    private final int season;
    private final int number;

    static void show(MainActivity app, JSONObject title, JSONObject episode, Consumer<Source> select) {
        new PlaybackServers(app, title, episode, select).show();
    }

    private PlaybackServers(MainActivity app, JSONObject title, JSONObject episode, Consumer<Source> select) {
        this.app = app;
        this.title = title;
        this.episode = episode;
        this.select = select;
        ui = app.ui;
        dialog = new Dialog(app);
        season = episode.optInt("season");
        number = episode.optInt("episode");
    }

    private void show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = ui.column();
        card.setBackground(ui.gradient(0xff323240, 0xff101016, 26, 0x50ffffff));
        card.setClipToOutline(true);
        ui.pad(card, 22, 22, 22, 22);
        ui.add(card, ui.heading("Choose a server", 23), 0);
        String name = CatalogueRules.title(title);
        boolean episodic = season > 0 && number > 0;
        boolean anime = anime(title);
        boolean tmdb = !anime && id(title).startsWith("tmdb-");
        String subtitle = !episodic ? name : anime ? "Season " + season + " · Episode " + number
                : name + " · S" + season + " E" + number;
        ui.add(card, ui.text(subtitle, 14, 0xffdddddd, false), 12);

        if (episodic && id(title).equals("tmdb-tv-60572") && season >= 23 && season <= 25) {
            Option hindi = new Option(card, "Play · Hindi", "Checking official YouTube episode…", true);
            app.fetch(() -> Json.asObject(app.api.get("pokemon-journeys", "season", String.valueOf(season),
                    "episode", String.valueOf(number))), data -> {
                if (!dialog.isShowing()) return;
                String url = MediaLinks.officialYouTube(Json.str(data, "video"));
                if (data.optBoolean("available") && !url.isEmpty()) {
                    hindi.enable(new Source("Play · Hindi", "Pokémon Asia Official · YouTube", url, true, "hindi", data));
                } else hindi.unavailable("Official Hindi episode unavailable");
            }, error -> hindi.unavailable("Official Hindi episode unavailable"));
        }

        JSONObject primary = episodic ? episode : title;
        String key = id(title);
        String websitePicker = MediaLinks.websiteServerPicker(key, season, number);
        if (tmdb) {
            Option first = new Option(card, "Server 1", "All Languages · 1080p", true);
            first.offerWebsite(websitePicker, "All Languages · 1080p · Open in browser", "primary");
            Option second = new Option(card, "Server 2", "Original Language · Contains Ads", false);
            if (!addPublished(second, primary)) {
                String player = episodic ? MediaLinks.websiteSeriesPlayer(key, season, number)
                        : MediaLinks.websiteMoviePlayer(key);
                second.offerWebsite(player, "Original Language · Contains Ads · Open in browser", "nexstream");
                if (episodic) checkEpisodeServer(second, "Original Language");
            }
        } else {
            Option first = new Option(card, "Server 1", "Original Language", true);
            if (!addPublished(first, primary)) {
                first.offerWebsite(websitePicker, "Original Language · Open in browser", "primary");
            }
            if (episodic) {
                Option alternate = new Option(card, "Server 2", "SUB / DUB · Checking availability…", false);
                checkEpisodeServer(alternate, "SUB / DUB");
            }
        }
        if (id(title).equals("yt-movie-bw-pathaan")) {
            Option alternate = new Option(card, "Server 3", "Checking availability…", false);
            check(alternate, "server-three", "primary", "Original Language", "id", id(title));
        }

        TextView cancel = ui.action("Cancel", 0xffcccccc, Color.TRANSPARENT, 15, dialog::dismiss);
        cancel.setTextSize(18);
        ui.add(card, cancel, 10);
        dialog.setContentView(ui.scroll(card));
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            int width = app.getResources().getDisplayMetrics().widthPixels;
            window.setLayout(Math.min(ui.dp(390), Math.round(width * .92f)), Design.WRAP);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.53f);
            if (Build.VERSION.SDK_INT >= 31) {
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                attrs.setBlurBehindRadius(ui.dp(19));
                window.setAttributes(attrs);
            }
        }
    }

    private boolean addPublished(Option option, JSONObject row) {
        String url = Json.str(row, "video_url");
        if (!row.optBoolean("embed") && !MediaLinks.videoMime(url).isEmpty()) {
            option.enable(new Source(option.name, "Original Language", url, false, "primary", row));
            return true;
        }
        String youtube = MediaLinks.officialYouTube(MediaLinks.youtubeId(url));
        if (youtube.isEmpty()) return false;
        option.enable(new Source(option.name, "Original Language · YouTube", youtube, true, "primary", row));
        return true;
    }

    private void checkEpisodeServer(Option option, String label) {
        check(option, "server-two", "server2", label, "id", id(title),
                "season", String.valueOf(season), "episode", String.valueOf(number));
    }

    private void check(Option option, String route, String mode, String label, String... query) {
        if (!option.button.isEnabled()) option.unavailable(label + " · Checking availability…");
        app.fetch(() -> Json.asObject(app.api.get(route, query)), row -> {
            if (!dialog.isShowing()) return;
            String url = Json.str(row, "url");
            if (!row.optBoolean("available") || MediaLinks.https(url) == null) {
                if (!option.button.isEnabled()) option.unavailable(label + " · Unavailable");
                return;
            }
            boolean external = MediaLinks.videoMime(url).isEmpty();
            option.enable(new Source(option.name, external ? label + " · Opens external provider" : label,
                    url, external, mode, row));
        }, error -> {
            if (dialog.isShowing() && !option.button.isEnabled()) option.unavailable(label + " · Unavailable");
        });
    }

    private final class Option {
        final String name;
        final LinearLayout button;
        final TextView label;

        Option(LinearLayout parent, String name, String note, boolean highlighted) {
            this.name = name;
            button = ui.column();
            ui.pad(button, 15, 13, 15, 13);
            button.setMinimumHeight(ui.dp(69));
            button.setGravity(Gravity.CENTER_VERTICAL);
            button.setBackground(highlighted
                    ? ui.gradient(ui.doom ? 0xff18ce59 : 0xffe82d53, ui.doom ? 0xff0c8536 : 0xffa4193a,
                    15, ui.doom ? 0x8881f69a : 0x88ff8095)
                    : ui.gradient(0xff35353c, 0xff292930, 15, 0x32ffffff));
            ui.add(button, ui.text(name, 18, Color.WHITE, true), 0);
            label = ui.text(note, 12, 0xffe1e1e1, true);
            ui.add(button, label, 5);
            button.setFocusable(true);
            ui.add(parent, button, parent.getChildCount() == 2 ? 19 : 8);
            unavailable(note);
        }

        void unavailable(String note) {
            label.setText(note);
            button.setContentDescription(name + " · " + note);
            button.setEnabled(false);
            button.setAlpha(.61f);
        }

        void offerWebsite(String url, String note, String mode) {
            if (url.isEmpty()) unavailable("Unavailable");
            else enable(new Source(name, note, url, true, mode, new JSONObject()));
        }

        void enable(Source source) {
            label.setText(source.label);
            button.setContentDescription(name + " · " + source.label);
            button.setEnabled(true);
            button.setAlpha(1f);
            button.setOnClickListener(ignored -> {
                dialog.dismiss();
                select.accept(source);
            });
        }
    }

    record Source(String name, String label, String url, boolean external, String mode, JSONObject info) {}
}
