# مساعد البحث الإسلامي

An Arabic, right-to-left Islamic search assistant. You ask a question in Arabic, it searches
Islamic sources and answers with references. It runs as a web app and as an Android app built
from the same single page.

## What is in this repo

- `index.html` — the whole web app: one self-contained file, no external assets, no CDN.
- `manifest.webmanifest`, `sw.js`, `icon.svg` — what makes the site installable as an app in Chrome.
- `android/` — the Android project that wraps the same page in a WebView.
- Releases — the signed APK, one release per version.

## Keys: each person uses their own

The app talks to two services, and both are free to start:

- **OpenRouter** for the answers — create a key at <https://openrouter.ai/keys>.
- **Tavily** for the web search step — create a key at <https://tavily.com>.

Open the app, go to the settings screen, paste your own keys, and press حفظ. The keys stay on
your device: in the browser they live in `localStorage`, in the Android app they live in the
app's private storage through a small native bridge. They are never sent anywhere except to the
service that owns them. There is no shared key and nothing to pay to use this repo.

## Building the Android APK

Two ways, both from the same sources.

**Android Studio / Gradle** (the usual way):

1. JDK 17 and the Android SDK with platform 33 installed.
2. Open the `android/` folder in Android Studio, or from a terminal:
   ```
   cd android
   ./gradlew assembleDebug      # debug APK
   ./gradlew assembleRelease    # release APK, needs your own signing config
   ```
3. The APK lands in `android/build/outputs/apk/`.

**The plain toolchain** (`android/build.sh`), which is what built the released APK:

```
cd android
./build.sh
```

It uses only `aapt2`, `javac`, `d8`, `zipalign` and `apksigner` from the Android SDK, plus a JDK,
with no Gradle and no network. It reads `ANDROID_SDK` paths from the top of the script. The
first run creates a keystore if one is missing; keep that keystore safe, because an update can
only install over the existing app if it is signed with the same key.

## How the app is put together

`MainActivity` is a deliberately small shell:

- the page is read from `assets/index.html` and loaded with `loadDataWithBaseURL` on
  `https://appassets.androidplatform.net/`, so it has a normal https origin and its `fetch`
  calls behave exactly as they do in a browser;
- a `JavascriptInterface` class named `AndroidStore` gives the page a synchronous
  `getItem`/`setItem` backed by `SharedPreferences`, so keys survive the app being closed;
- `INTERNET` is the only permission; no analytics, no ads, no third-party libraries;
- portrait, RTL, back button handled, external links open in the system browser, file chooser wired.

## Licence and content

The app is a personal project. The religious content it surfaces comes from the sources it
cites: the Qur'an API for verses and tafsir, and the pages Tavily returns. Check anything
important with a qualified scholar.
