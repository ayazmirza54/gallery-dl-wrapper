# gallery-dl for Android

A Material 3 (Seal-inspired) Android app around [gallery-dl](https://github.com/mikf/gallery-dl). Python runs on the phone through Chaquopy, so there's no Termux and no server involved.

- **Share a link** from Instagram, X, Reddit, Pixiv, a browser, etc. and pick *gallery-dl*. The download starts straight away.
- **Or paste a URL** into the box. Extra options go after the URL, e.g. `https://… --range 1-10`.
- Files go to `Download/gallery-dl/<site>/…`, and new ones are added to the Gallery.
- **Configure before downloading** (toggle in Settings): metadata, info.json, re-download, download archive, range, extra options.
- **Downloads** screen: thumbnail grid of everything in the folder, filterable by site. Tap a file to open it.
- Dynamic color (Android 12+), light/dark/system theme, live gallery-dl output (terminal icon), tap the status line to cancel.
- **Logins and cookies:** if `Download/gallery-dl/config.json` exists, it's passed with `-c`. See the [gallery-dl configuration docs](https://github.com/mikf/gallery-dl/blob/master/docs/configuration.rst). Example:

```json
{ "extractor": { "instagram": { "cookies": "/storage/emulated/0/Download/gallery-dl/cookies.txt" } } }
```

## Instagram

- **Log in once:** Settings → Accounts → Instagram (or the prompt you get when sharing an Instagram link). Your session cookies are saved in the app's private storage, never in the Download folder, and are only sent to instagram.com.
- **If the in-app login won't load** (Instagram sometimes blocks embedded browsers), tap **Paste session** on the login screen. On a computer, open instagram.com logged in, press F12, then Application → Cookies → www.instagram.com, and copy the `sessionid` value. That one cookie is all gallery-dl needs.
- **Posts, carousels, reels, stories, highlights and profiles** all work by sharing the link from the Instagram app.
- **Carousels** keep their order: `instagram/<user>/2024-05-01_<shortcode>_01.jpg`, `_02.mp4`, … The home card shows them as a swipeable carousel.
- **Videos** come as the single-file MP4 (`videos: merged`), so no yt-dlp/ffmpeg is needed.
- Your own `config.json` overrides any of these defaults.
- Instagram rate-limits hard: gallery-dl waits 6–12 s between requests, so big profiles take a while. If downloads start failing with login or 429 errors, log out and back in.

## Build (no PC needed)

1. Push this folder to a GitHub repo. The `build-apk` workflow runs on every push.
2. Download `gallery-dl.apk` from the **Latest build** release (no login needed), or from Actions → Artifacts.
3. Install it on the phone, allowing "install unknown apps" when asked.

To update gallery-dl, run the workflow again with **Run workflow**. The build always pulls the newest gallery-dl.

Locally: open the folder in Android Studio and run `./gradlew assembleDebug`. This needs Python 3.13 on your PATH.

## Stable signing (optional)

Without a key, each CI build is signed with a new throwaway key, so you must uninstall before installing a newer build. To keep updates installable, add two repo secrets (Settings → Secrets and variables → Actions): `KEYSTORE_B64` (base64 of a keystore with alias `gallery-dl`) and `KEYSTORE_PASSWORD`.

## CI screenshots

Every push runs the app in an emulator, downloads `ci/sample.jpg` through gallery-dl and publishes screenshots to the **CI screenshots** pre-release.

## Tests

```bash
pip install gallery-dl && python -m unittest discover -s tests -v
```

## Known limits

- Downloads run one at a time on a background thread. A very long job may be killed if you leave the app for a while.
- Videos that need ffmpeg or yt-dlp (for example some X/YouTube streams) aren't supported yet.
- Android 11+ (arm64; x86_64 is included for the CI emulator).
