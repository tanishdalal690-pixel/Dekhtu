# Dekhopur for Android

Native Android Views, RecyclerView, Glide and Media3. The app uses the existing Dekhopur Cloudflare Worker at `https://dekhopur.us.ci`. The app package includes the Dekhopur identity and native motion and relies on the same backend catalogue, accounts, family profiles, music providers, and owner permissions as the website.

## Build and install

Use JDK 17 and Android SDK Platform 35 with Build Tools 35.0.0. Install `platform-tools` if you want to use `adb`. Android Studio can open the `android/` folder directly.

From the repository root:

```bash
git switch dekhopur-android
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows, use `gradlew.bat`. The minimum supported Android version is Android 6.0 (API 23). This command produces a debug-signed APK for direct installation. For distribution, use Android Studio's **Generate Signed App Bundle or APK** with an owner-controlled release keystore. Keep the keystore and its credentials outside the repository.

GitHub Actions runs these checks on Android branch updates and publishes **Dekhopur-Android-APK** with the verified APK and its SHA-256 checksum. **Dekhopur-Android-test-results** contains JUnit XML, HTML test results and lint output. **Dekhopur-Android-device-results** contains the emulator tests for family profiles, Doom roots playback, tab reuse, the Browse category grid, the title page, season switching, the server picker, and website playback handoffs. The tests supply their own account and catalogue fixtures.

## Production contracts

| Feature | Worker endpoints used by Android |
| --- | --- |
| Accounts and profiles | `login`, `register`, `owner`, `me`, `logout`, `family-profiles`, `family-select`, `add-profile`, `profile` |
| Catalogue and discovery | `titles`, `title`, `title-extras`, `home-art`, `home-discovery`, `bulk-anime`, `bulk-anime-details` |
| Playback | `episodes`, `anime-metadata`, `anime-season`, `server-two`, `server-three`, `pokemon-journeys` |
| Lists and progress | `mylist`, `save-title`, `home-continue`, `resume-sync` |
| Music | `music-tracks`, `music-home-art`, `music-saavn-search`, `music-audio-search` |
| Owner reporting and support | `owner-public-traffic`, `owner-analytics`, `support`, `support-inbox` |
| Owner Studio | `owner-titles`, `publish`, `edit-title`, `visibility`, `delete`, `tmdb-search`, `episode-save`, `episode-delete`, `import-seasons`, `youtube-preview`, `youtube-import`, `anime-import`, `movie-import`, `hollywood-import`, `franchise-movies`, `catalogue-expansion-status`, `catalogue-expansion-run`, `provider-get`, `provider-save`, `server3-config-get`, `server3-config-save`, `music-add` |

Dekhopur's session and profile cookies are encrypted using Android Keystore and scoped to the Dekhopur HTTPS origin. Media requests may use those cookies only at that origin. Passwords, upstream API keys and Cloudflare tokens are absent from the app configuration.

## Age of Doom

Tap **Enter Doom** in the header. The APK bundles the original portrait and landscape intros, hero and poster roots, side roots, the Avengers: Doomsday poster, and the animated roots lock. Home shows the event banner and countdown. On Android 9 and later, the roots grow when the teaser scrolls into view. Tap the teaser to replay the animation. Reduced-motion mode shows the bundled still. **Exit Doom** restores the standard theme, and the app remembers your selection across restarts.

Home, Browse, Search and Music preserve their views and scroll positions while you switch tabs. Home, Browse and Search share a compact catalogue cache scoped to the signed-in account. The app loads visible poster rows on demand and runs artwork lookups independently of catalogue requests.

The native Browse landing page uses the website’s artwork tiles, category order, and discovery collections. Title pages display the poster, synopsis, episodes and season dropdown, cast and related titles. Play and episode taps open the centered server picker over the title page. The native player has a horizontal episode rail and retains the selected season when reaching the player from a title.

## Playback coverage

- Direct HTTPS HLS, DASH, MP4 and WebM play through Media3. Audio and subtitle menus expose tracks supplied by the current stream. The player gives supported standalone WebVTT, SRT and TTML subtitles to Media3 when the backend supplies them.
- An official YouTube title or Hindi Pokémon Journeys episode opens its official link. A Server 2 source explicitly authorized by the Worker can also open its provider externally when it has no direct media URL.
- The server picker opens Dekhopur’s original website player in the device browser for website-backed servers. The series player link carries the selected season and episode. **Open series page** opens the website’s original episode selector. Website playback uses the browser’s Dekhopur sign-in and profile. The app sends the title and episode address to the browser.
- Bulk anime entries are catalogue listings. Playback is offered when the Worker maps an entry to a published Dekhopur title. The Worker enforces provider availability, report limits, and owner operation permissions.

## Verification scope

The build checks cover the API request origin, cookie persistence and origin isolation, logout, redirect handling, search and category classification, playback URL validation, and profile-scoped progress merging. Public HTTP checks covered the landing, login and support pages plus the authentication gates for private endpoints.

Authenticated production sessions, owner writes, provider playback and visual parity on a physical Android device require authorized test access. The Worker source was inspected read-only. Studio is built against the underlying owner endpoints because the deployed `/studio` route has no active HTML implementation.
