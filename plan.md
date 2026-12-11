# Instander Patcher Plan for Instagram v458.0.0.58.163

## Goal
Implement Instander v17.2's core features ("modifications & notifications") for the newly pulled stock Instagram split APK bundle (`com.instagram.android` v458.0.0.58.163) as a reproducible, modular APK patching project inside `C:\Users\leonardorodriguez\Code\Instander`.

---

## Inputs & Environment

### Source APKs
- **Reference Mod:** `clone/apkfiles.com_613370_instander-ver-17-2-clone.apk`
  - Package: `com.instander.android` (Instander `17.2 (kalmia)`, based on Instagram `263.2.0.19.104`)
  - Structure: `9` DEX files (`90,723` class definitions), custom code in `classes9.dex` (`104` classes under `me.thedise.*`), `res/xml/instander_settings.xml`, and `212` `istring` entries in `resources.arsc`.
- **Target Stock Bundle:** `com.instagram.android/`
  - Package: `com.instagram.android`, version `458.0.0.58.163` (`versionCode=386421837`, `minSdk=28`, `targetSdk=37`)
  - Split APKs (6 files, signed with Meta v3 rotated certs):
    - `base.apk` (`31` DEX files, `255,000` class definitions, `assets/lib/libs.spo`, `assets/secondary-program-dex-jars/metadata.txt`)
    - `split_config.xxhdpi.apk`
    - `split_executorch.apk`
    - `split_heliumcore.apk`
    - `split_heliumiab.apk`
    - `split_pytorch.apk`

### Build & Patching Toolchain (in `tools/` & Android SDK)
- **JDK 17** (`javac`, `keytool`)
- **Android SDK `android-35` / `android-36` & `build-tools/36.0.0`:** `d8.bat`, `zipalign.exe`, `apksigner.bat`, `aapt2.exe`, `dexdump.exe`
- **`tools/apktool_3.0.3.jar`** & **`tools/lib/*`:** `smali-dexlib2`, `smali-baksmali`, `smali`, `smali-util` (`3.0.10`)
- **`tools/DexInspector.java`:** Fast ZIP/DEX string, reference, and targeted Smali dumper across all 31 DEX files.

---

## Target Project Layout (`C:\Users\leonardorodriguez\Code\Instander`)
```text
C:\Users\leonardorodriguez\Code\Instander\
├── plan.md                        # This implementation plan
├── clone\                         # Original Instander 17.2 reference APK
├── com.instagram.android\         # Pulled stock v458 split APKs (kept unmodified)
├── tools\                         # apktool, smali/dexlib2 jars, DexInspector, Patcher
├── src\me\instander\mod\          # Pure Java Android mod runtime (compiled to classes32.dex)
│   ├── ModConfig.java             # SharedPreferences settings store & defaults
│   ├── ModApp.java                # App startup initialization & notification channels
│   ├── SettingsUI.java            # Programmatic In-App Settings dialog + PIN lock setup
│   ├── GhostMode.java             # Story seen, DM unread, typing indicator, live ghost hooks
│   ├── NotificationGuard.java     # Hide DM notification text (PIN) + Mark-as-Read action
│   ├── MediaDownloader.java       # SAF / MediaStore downloader + progress/complete notifications
│   ├── QualityTweaks.java         # Photo/Video/Reels quality, autoplay & story controls
│   ├── AdBlocker.java             # Tigon request/response & analytics/feed-item filtering
│   └── CommentTools.java          # Comment copy / Google Translate / media zoom helpers
├── patcher\                       # Automated Python + dexlib2/smali DEX & split-APK patcher
│   ├── DexPatcher.java            # Applies exact bytecode hooks to target classes*.dex
│   └── build_patched_splits.py    # Compiles src -> classes32.dex, patches base.apk, updates metadata.txt, aligns & signs all 6 splits
└── dist\                          # Output patched & signed split APKs + install script
```

**Design principle — avoid `resources.arsc` corruption:**
Instead of decoding and rebuilding 9,505 resources and `split_config.xxhdpi.apk` via full `apktool` resource recompilation (which breaks or mismatches split resource tables), our settings UI, dialogs, PIN keypad, and download notifications will be constructed programmatically in Java (`src/me/instander/mod/*.java`) and compiled with `javac` + `d8` into `classes32.dex`. Only minimal bytecode hooks (2–6 instructions each) will be injected into the target `classes*.dex` files via `dexlib2`/`smali`, with `assets/secondary-program-dex-jars/metadata.txt` SHA-1 hashes updated to match.

---

## Execution Phases

### Phase 1: Complete v458 Target Discovery (In Progress)
Verified targets already found in `com.instagram.android/base.apk`:
- **Tigon HTTP Stack (`classes.dex`):** `com.instagram.api.tigon.TigonServiceLayer->startRequestInternal(LX/06uU;LX/03no;LX/06uV;)LX/0DaZ;` (inspects `LX/06uU.A09` URI and constructs `LX/06uX` `TigonCallbacks`)
- **Analytics (`classes.dex`, `classes22.dex`):** `LX/05yx->A00` (`/logging_client_events`), `https://graph.facebook.com/logging_client_events`
- **Ghost Mode — Stories (`classes2.dex`, `classes5.dex`):** `LX/03iI->A06` (`media/seen/?reel=%s&live_vod=0`), `LX/03iI->A0B()Z`, `LX/0Kt9` (`media/seen/`)
- **Ghost Mode — DMs (`classes11.dex`):** `LX/0869->A0A(UserSession, LX/01nJ, ...)` (`mark_thread_seen-`)
- **Ghost Mode — Live (`classes12.dex`):** `LX/0Tzl->A00` (`live/%s/heartbeat_and_get_viewer_count/`)
- **Notifications (`classes12.dex`, `classes7.dex`, `classes4.dex`):** `DirectNotificationActionReceiver`, `DirectNotificationManagerImpl`, `DirectPushNotificationHandler`
- **Story Autoplay (`classes4.dex`):** `LX/00M6` (`disable_story_autoplay`)
- **Ads / Injected Reels (`classes2.dex`, `classes5.dex`):** `LX/04lT->A05` (`/api/v1/ads/graphql/`), `LX/05NW->A00` (`feed/injected_reels_media/`)

Remaining targets to disassemble and confirm:
1. `com.instagram.app.InstagramAppShell` & `InstagramMainActivity` (startup init + long-press trigger for Instander Settings UI).
2. Outbound DM typing indicator sender (trace callers of `indicate_activity` in `classes4.dex` / `classes7.dex`).
3. `DirectNotificationManagerImpl` (`classes7.dex`) & Android `NotificationManager.notify` call sites (for hiding DM preview text and injecting/wiring "Mark as Read" action).
4. Media model getters (`image_versions2`, `video_versions`, profile HD avatar) and post/reel/story overflow/share/long-press hooks for downloading.
5. Feed/Reels item parsing & `LX/06uX` (`TigonCallbacks`) response buffer flow for ad filtering.
6. Quality, video autoplay, story 60s/autoplay, comment copy/translate, and image zoom hooks.

### Phase 2: Implement Modular Java Runtime (`src/me/instander/mod/`)
1. Implement `ModConfig` & `ModApp` (settings persistence, PIN hash storage, notification channels for Downloads & Mod alerts).
2. Implement `SettingsUI` (categorized Instander Settings modal launched via long-press on Home/Profile or quick shortcut, covering toggles for every feature below + PIN configuration).
3. Implement **Ghost Mode** (`GhostMode`):
   - Story seen toggle (`media/seen/`)
   - DM read-receipt block + manual "Mark as Read" support (`mark_thread_seen-`)
   - Typing indicator block (`indicate_activity` outbound hook)
   - Anonymous Live viewer (`live/%s/heartbeat_and_get_viewer_count/` block)
4. Implement **Notification Privacy & Actions** (`NotificationGuard`):
   - Hide DM notification sender/message body when enabled (or until PIN unlock)
   - Ensure "Mark as Read" notification action works cleanly alongside Ghost Mode (`DirectNotificationActionReceiver` / `DirectNotificationManagerImpl`)
5. Implement **Media Downloader + Download Notifications** (`MediaDownloader`):
   - Download Posts, Carousels, Reels, Stories, and HD Profile Pictures to `Pictures/Instander` / `Movies/Instander` via `MediaStore` (Android 10+ scoped storage compliant, no legacy `WRITE_EXTERNAL_STORAGE` needed)
   - Foreground/progress/completed/failed Android notifications (`NotificationChannel` + `Notification.Builder` + View action intent)
6. Implement **Quality & Feed/UI Tweaks** (`QualityTweaks`, `CommentTools`):
   - Highest image/video resolution selection, disable video/story autoplay, 60s story support, comment copy & translate dialog, zoomable image/avatar viewer.
7. Implement **Ad & Analytics Blocking** (`AdBlocker`):
   - Block `/logging_client_events`, `/api/v1/ads/graphql/`, and `feed/injected_reels_media/` requests at `TigonServiceLayer` / request builders
   - Filter sponsored/ad feed & clips items in v458's response/adapter layer (since Proxygen `JniHandler`/`NativeReadBuffer` from v17.2 no longer exists in v458).

### Phase 3: Build, Sign & Verify Split APKs (`patcher/`, `dist/`)
1. Compile `src/me/instander/mod/*.java` with `javac` (`android-35`) + `d8.bat` -> `classes32.dex`.
2. Write `DexPatcher.java` (using `smali-dexlib2` / `smali` 3.0.10) to inject minimal hook calls into the targeted `classes*.dex` files reproducibly (idempotent patch pipeline).
3. Package patched `base.apk`:
   - Replace modified `classes*.dex`, add `classes32.dex`
   - Update `assets/secondary-program-dex-jars/metadata.txt` SHA-1 hashes for all modified secondary DEX files
4. `zipalign` and `apksigner` all 6 APKs (`base.apk` + 5 splits) using a generated project keystore (`keystore/instander-dev.jks`) with consistent v2/v3 signing across all splits.
5. Verify via `apksigner verify` across all 6 split APKs, and test installation/boot/login and feature behavior on the connected Motorola Edge (`ZY22C3QHLV`) with explicit user confirmation before replacing stock Instagram.

---

## Key Risks & Caveats
- **Replacing Stock App:** Because package name stays `com.instagram.android` and uses a custom signing key, the Play Store Instagram must be uninstalled before `adb install-multiple` of `dist/*.apk` (app data/login will reset once).
- **Play Integrity & Native Checks:** `base.apk` references `PlayIntegrity` across 12 DEX files and `GET_SIGNATURES` in `classes2.dex`. We will verify early with a minimal re-signed smoke build whether login/feed works normally on `ZY22C3QHLV` before assuming all endpoints ignore signature rotation.
- **Tigon vs. Proxygen (Ad Blocking):** v458 uses `TigonXplatService` + Pando/native libraries (`assets/lib/libs.spo`), not Proxygen's `NativeReadBuffer`. Request blocking works directly in `TigonServiceLayer`, while feed/timeline ad stripping requires adapting to v458's `LX/06uX` response callbacks or feed model list.
