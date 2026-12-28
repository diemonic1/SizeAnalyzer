# Discat

A storage analyzer and cleaner for Android. Shows what takes up the space on your phone and helps to free it, no root needed.

## Screenshots

| ![Free space and categories](./screenshots/SK1.png) | ![Recent files and duplicates](./screenshots/SK2.png) | ![Folder contents by size](./screenshots/SK3.png) |
|---|---|---|
| ![Duplicate files](./screenshots/SK4.png) | ![Installed apps](./screenshots/SK5.png) | ![Storage history](./screenshots/SK6.png) |

## Highlights

* **Everything on one page:** free space, categories, the biggest and the newest files, duplicates, apps and trash.
* **Duplicates:** finds identical files and similar photos, and selects the extra copies for you.
* **Apps:** size, cache and last launch of every app. The ones you haven't opened for two weeks are marked.
* **Your own categories:** group files by extension or by folder.
* **Real distribution:** every file is counted once, so the parts add up to the used space.
* **History:** see how the storage changed from scan to scan.
* **And more:** excluded folders, 13 accent colors, English and Russian.

## Getting Started

1. Download the APK from [Releases](https://github.com/diemonic1/SizeAnalyzer/releases) or build it from source. Android 8.0 or newer is required.
2. Allow access to all files and to usage data when the app asks: it needs them to measure files and apps.

## Building

Install the [Android SDK](https://developer.android.com/studio) and any recent Java, then run:

```
gradlew.bat assembleDebug
```

On Linux and macOS use `./gradlew`. Gradle and JDK 17 are downloaded automatically. If the SDK isn't found, set `ANDROID_HOME` or open the project in Android Studio once.
The APK appears in `app/build/outputs/apk/debug`. To sign it with your own key, copy `keystore.properties.example` to `keystore.properties`.

To update the screenshots, connect a phone over adb and run `tools\screenshots\make-screenshots.bat` (needs Python).
A separate demo app with invented data is installed for that and removed right after.

## Credits

Fonts: [DM Sans](licenses/DMSans-OFL.txt) and [DM Mono](licenses/DMMono-OFL.txt) (OFL). Icons: [Lucide](https://lucide.dev) (ISC).
