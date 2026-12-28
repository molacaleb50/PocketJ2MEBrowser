# PocketJ2ME Browser

Lightweight touch-screen J2ME web browser MIDlet (CLDC-1.1 / MIDP-2.0) designed for **Android J2ME Loader**, **JL-Mod**, and classic touch Java phones.

## Features Included
- Touch-friendly `TouchBrowserCanvas` with drag scrolling, scrollbar thumb, and tap hit-testing
- URL / address bar input, Go button, Back & Forward history stack, and Refresh
- Lightweight `HtmlParser` for headings, paragraphs, links, bullets, images, and video tags
- Optional gateway proxy routing (`https://ais-dev-gpp2mr2wsxpwd7cvfpu4jg-215287473170.europe-west2.run.app`) so older J2ME runtimes can load modern HTTPS sites
- Video support via MMAPI (enabled) and Android `platformRequest()` fallback
- Persistent bookmarks via MIDP RMS (`RecordStore`)

## How to Compile the Executable `.jar`
Because this bundle contains ready-to-compile Java source files, compile them into CLDC-1.1 bytecode using either option below:

### Option A — Automated GitHub Build (Zero Local Setup)
1. Push this folder to a GitHub repository.
2. Open **Actions → Build J2ME MIDlet JAR → Run workflow**.
3. Download the compiled `PocketJ2MEBrowser.jar` and `PocketJ2MEBrowser.jad` artifact.

### Option B — Local JDK 8 Build
1. Place `cldcapi11.jar` and `midpapi20.jar` (e.g., from MicroEmulator 2.0.4 or WTK 2.5.2) in `./lib/`.
2. Run `chmod +x build.sh && ./build.sh` (Linux/macOS) or `build.bat` (Windows).
3. Copy `dist/PocketJ2MEBrowser.jar` to your Android device.

## Running in Android J2ME Loader
1. Install **J2ME Loader** on Android.
2. Tap **+** and select `PocketJ2MEBrowser.jar`.
3. Recommended settings: enable **Touch input**, set screen size to `360×640` or `480×800`, and turn off virtual keypad for maximum browsing area.
