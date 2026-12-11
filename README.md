# Instander Reborn (Instagram 458.0.0.58.163)

> **In memory of Dmitry Gavrilov (`the_dise` / Tovarisch DISE)**  
> Unofficial open-source bytecode-patching continuation bringing classic Instander features to modern split-APK Instagram builds without requiring root.

---

## Build Information

| Property | Value |
| :--- | :--- |
| **Package Name** | `com.instagram.android` (Unclone) |
| **Target Base Version** | `458.0.0.58.163` (`versionCode=386421837`) |
| **Min SDK / Target SDK** | `28` (Android 9.0+) / `37` |
| **Patch Architecture** | `smali-dexlib2 3.0.10` bytecode hooks + injected `classes32.dex` runtime |
| **Signing** | APK Signature Scheme v3 (`v1` disabled, `v2/v3` enabled, `--min-sdk-version 28`) |

---

## Implemented Features

Long-press the **Home / Feed** tab in the bottom navigation bar to open **Instander Mod Settings** (programmatically constructed UI; zero `resources.arsc` edits required):

1. **Ghost Mode**
   - **Hide Story View** (`ghost_story_seen`) — intercepts `media/seen` telemetry at `TigonServiceLayer`.
   - **Hide DM Read Receipts** (`ghost_dm_seen`) — guards `LX/0869.A0A` passively while letting explicit notification actions send seen state.
   - **Hide Typing Status** (`ghost_typing`) — guards `LX/0Fox.A00` and typing activity requests.
   - **Anonymous Live Viewer** (`ghost_live`) — blocks `heartbeat_and_get_viewer_count` requests.
2. **Media Downloader & Notifications**
   - **Feed Posts & Carousels** (`Download Media`) — injected into `LX/03z9.A07` using `LX/0gIt.A04(...)` with a themed `Activity` context and `instagram_download_pano_outline_24` drawable.
   - **Reels** — unlocks `MediaOption$Option.DOWNLOAD` (`LX/0604.A07`) and handles clicks in `LX/0AF9.A0B`.
   - **Stories** (`Download Story`) — injected across `LX/0jpJ.A0F` (`LX/0gIt` story sheets), `LX/0hMA.<init>` (`LX/0U9b` sheets), `LX/0jpJ.A0u`, and `LX/0jpJ.A01`, with active story state captured via `LX/050Q.A01` / `LX/0jpJ.A0y`.
   - **HD Profile Avatars** — long-press profile avatar (`LX/0Apy.A0L`) opens a pinch-to-zoom dialog with one-tap download.
   - **MediaStore & Progress Notifications** — saves to `Pictures/Instander/<username>` and `Movies/Instander/<username>` (toggleable) with live download progress and tap-to-view completion notifications.
3. **DM Notification Privacy & Actions**
   - **Hide DM Notification Content** (`notif_hide_dm_content`) — masks DM notification previews & summary text on lockscreen/shade (`LX/04wk.AOK` single-arg builder hooks).
   - **Add "Mark as Read" Action** (`notif_mark_as_read`) — adds a notification action button handled in `DirectNotificationActionService.onHandleIntent` that bypasses passive Ghost Mode DM read blocking.
   - **Privacy PIN Lock** — optional 4–8 digit SHA-256 PIN protecting Settings and notification content reveal.
4. **Profile Insights & Unfollower Tracker**
   - **"Follows you" / "Not following you" Badge** (`tweak_show_follow_badge`) — hooked into `LX/0Bl5.bindView` (`ProfileHeaderBinderGroup.bindView` viewType `3`, above `profile_header_actions_top_row`) and legacy `LX/0Apy.A0E`, reading `followed_by` via Pando `0x5f7796e6`, `RelationshipInfoDict.Bya()`, `LX/02dd.A2B`, passive response cache, tracked follower snapshots, and async `/api/v1/friendships/show/<id>/` fallback.
   - **Unfollower Tracker & Passive Followers Sync** (`tweak_track_unfollowers`) — captures authenticated headers via `IGTigonAuthHandler.getAllHeaders` + `TigonServiceLayer.setupHeaders`, passively extracts followers & relationship payloads from `LX/06uV` response callbacks while browsing Instagram, auto-checks on cold start & foreground reopen (`ModApp`), diffs full snapshots to notify unfollowers, and shows both **Unfollowers** and **Followers List** tabs in Settings -> **Who Stopped Following Me (Check Now)**.
5. **Quality & Network Filtering**
   - **Max Photo Resolution** — lifts the `1080px` width cap in `LX/06mo.A03`.
   - **Autoplay Toggles** — disables Feed/Clips video autoplay (`LX/06hu.A00`) and Story auto-advance (`LX/0JXN.A0F`).
   - **Comment Copy & Translate** — intercepts comment long-press (`LX/0S6Y.onLongPress`, `LX/0S6b.onLongPress`) with Copy Text, Copy Username, Translate, or Original Menu.
   - **Analytics & Ads Blocking** — drops analytics beacons and ad requests at `TigonServiceLayer.startRequestInternal`. (Client-side feed adapter filtering is omitted; blocking operates at the Tigon network layer.)

---

## Specifics & Repository Layout

```text
stubs/                        # Compile-only Android/IG/obfuscated lxshim/* interface shims
src/me/instander/mod/         # Java runtime injected as rewritten classes32.dex
patcher/
  DexPatcher.java             # smali-dexlib2 hook injector + StubRewriter (Llxshim/_ -> LX/)
  DexVerifier.java            # Cross-DEX verifier checking types, fields, methods & invoke flags
  build_patched_splits.py     # End-to-end compile, patch, repack, zipalign, sign & verify script
tools/
  DexInspector.java           # Helper to search strings/classes/refs and dump smali from split APKs
  lib/                        # Bundled smali / dexlib2 / baksmali 3.0.10 & Guava dependencies
plan.md                       # Architecture & hook mapping notes for v458.0.0.58.163
```

### How Bytecode Patching Works
1. **Compile-Time Shims (`stubs/` -> NOT packaged):** `src/me/instander/mod/` compiles against `android.jar` + `stubs/`, where obfuscated Meta classes live under `lxshim._XXXX`.
2. **Stub Rewriting (`classes32.dex`):** `d8` converts compiled `me.instander.mod.*` classes to a DEX file; `DexPatcher` then rewrites every `Llxshim/_` descriptor to `LX/` and remaps `Llxshim/_0osi;-><init>()V` calls to `Ljava/lang/Object;-><init>()V` (matching Redex devirtualization in stock Instagram), asserting zero `lxshim` residuals remain.
3. **Register-Safe & Label-Preserving Hooks:** Only the 12 targeted DEX files inside `base.apk` (`classes`, `2`, `3`, `5`, `6`, `7`, `9`, `11`, `12`, `16`, `20`, `21`) are modified. Branch targets/try blocks are preserved when prepending/inserting instructions, and any parameter-register shift asserts no narrow instruction overflows and no `/range` spans locals & params.
4. **Split APK & Dextricks Compatibility:** Modified DEX files and `classes32.dex` are stored uncompressed (`ZIP_STORED`, matching `resources.arsc`), `assets/secondary-program-dex-jars/metadata.txt` SHA-1 hashes are updated for modified `classes2..31.dex`, all splits are aligned (`zipalign -p -f 4`) and signed with APK Signature Scheme v3, and `DexVerifier` validates all mod references across the full 255k-class merged namespace before finishing.

---

## Steps to Compile

### Prerequisites
- **JDK 17+** (`javac`, `java`, `keytool` on `PATH`)
- **Python 3.8+**
- **Android SDK** (`ANDROID_HOME` or `ANDROID_SDK_ROOT` set, or standard Windows `AppData/Local/Android/Sdk` / Linux `~/Android/Sdk` / macOS `~/Library/Android/sdk` location):
  - `platforms/android-35/android.jar` (or newer SDK platform)
  - `build-tools/36.0.0` (`d8`, `zipalign`, `apksigner` — falls back to latest installed `build-tools/*`)
- **ADB** + Stock Instagram `458.0.0.58.163` (`versionCode=386421837`) split APKs pulled from an Android device.

### 1. Clone the Repository

```bash
git clone https://github.com/lnrd-o/Instander.git
cd Instander
```

### 2. Pull Stock Instagram Split APKs (`458.0.0.58.163`)

Place the stock `com.instagram.android` split APKs inside `com.instagram.android/` at the repository root. On Windows PowerShell with an ADB-connected device running stock Instagram `458.0.0.58.163`:

```powershell
mkdir com.instagram.android
adb shell pm path com.instagram.android | ForEach-Object {
    $p = ($_ -replace '^package:', '').Trim()
    adb pull $p "com.instagram.android\$(Split-Path $p -Leaf)"
}
```

Or on bash/zsh:

```bash
mkdir -p com.instagram.android
for p in $(adb shell pm path com.instagram.android | sed 's/^package://;s/\r//'); do
  adb pull "$p" "com.instagram.android/$(basename "$p")"
done
```

Expected files in `com.instagram.android/`: `base.apk`, `split_config.*.apk` (e.g. `xxhdpi`), `split_executorch.apk`, `split_heliumcore.apk`, `split_heliumiab.apk`, `split_pytorch.apk`.

### 3. Signing Keystore (Optional Manual Setup)

By default, `build_patched_splits.py` looks for `keystore/instander.jks` (alias `instander`, password `instander`) and **automatically generates one with `keytool` on first run** if it does not exist. You can override it via environment variables:

```bash
export INSTANDER_KEYSTORE=/path/to/your.keystore
export INSTANDER_KEY_ALIAS=your_alias
export INSTANDER_KEY_PASS=your_password
```

### 4. Build, Patch, Align, Sign & Verify

```bash
python -u patcher/build_patched_splits.py
```

The script automatically:
1. Compiles `stubs/` and `src/` with `javac --release 8` and converts `src/` classes via `d8 --min-api 28`.
2. Compiles `patcher/DexPatcher.java` and `patcher/DexVerifier.java`.
3. Extracts target DEX files from `com.instagram.android/base.apk`, rewrites `classes32.dex`, and patches all hooks.
4. Repacks `base.apk` (updating `metadata.txt` SHA-1 digests and storing all `.dex` + `resources.arsc` uncompressed) and strips old Meta/Play signatures from the remaining split APKs.
5. Runs `zipalign -p -f 4`, signs all splits into `dist/` using `apksigner`, verifies every APK with `apksigner verify --verbose --min-sdk-version 28`, and runs `DexVerifier` across all 32 DEX files.

### 5. Install Signed Splits onto Android via ADB

Because the rebuilt APKs use a custom signing key instead of Meta's Play Store signature, uninstall the stock `com.instagram.android` package first (which clears local app data/session):

```bash
adb uninstall com.instagram.android
adb install-multiple dist/base.apk dist/split_*.apk
```

*(On Windows PowerShell: `adb install-multiple (Get-ChildItem dist\*.apk | ForEach-Object { $_.FullName })`)*

---

## Disclaimer

This project is an independent educational/community modification and is **not** affiliated with, endorsed by, or connected to Meta Platforms, Inc. See [LICENSE](LICENSE) (GPLv3).
