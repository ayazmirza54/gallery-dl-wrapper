# gallery-dl for Android

A small Android wrapper around [gallery-dl](https://github.com/mikf/gallery-dl). Python runs on the phone through Chaquopy, so there's no Termux and no server involved.

- **Share a link** from Instagram, X, Reddit, Pixiv, a browser, etc. and pick *gallery-dl*. The download starts straight away.
- **Or paste a URL** into the box. Extra options go after the URL, e.g. `https://… --range 1-10`.
- Files go to `Download/gallery-dl/<site>/…`, and new ones are added to the Gallery.
- **Logins and cookies:** if `Download/gallery-dl/config.json` exists, it's passed with `-c`. See the [gallery-dl configuration docs](https://github.com/mikf/gallery-dl/blob/master/docs/configuration.rst). Example:

```json
{ "extractor": { "instagram": { "cookies": "/storage/emulated/0/Download/gallery-dl/cookies.txt" } } }
```

## Build (no PC needed)

1. Push this folder to a GitHub repo. The `build-apk` workflow runs on every push.
2. Download `gallery-dl.apk` from the **Latest build** release (no login needed), or from Actions → Artifacts.
3. Install it on the phone, allowing "install unknown apps" when asked.

To update gallery-dl, run the workflow again with **Run workflow**. The build always pulls the newest gallery-dl.

Locally: open the folder in Android Studio and run `./gradlew assembleDebug`. This needs Python 3.13 on your PATH.

## Tests

```bash
pip install gallery-dl && python -m unittest discover -s tests -v
```

## Known limits

- Downloads run one at a time on a background thread. A very long job may be killed if you leave the app for a while.
- Videos that need ffmpeg or yt-dlp (for example some X/YouTube streams) aren't supported yet.
- arm64 phones only, Android 11+.
