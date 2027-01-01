# Signage — Family Media Gallery (Phone, Tablet & Android TV)

**Signage** is a Google Photos-inspired native Android family media library for **Android Phones, Tablets, Foldables, and Android TV / Google TV**, featuring a custom tilted blackhole adaptive launcher icon. It brings every family member's shared **Google Drive** folders together into one unified, fast, read-only gallery—without paying for extra cloud media storage.

---

## Why One Universal APK? (Phone, Tablet & TV)

Signage ships as **one universal installable APK** (`releases/signage-universal.apk`, **6.0 MB**) instead of three separate Phone / Tablet / TV APKs:

- **Native Android TV Launcher Support**: `AndroidManifest.xml` declares both `android.intent.category.LAUNCHER` and `android.intent.category.LEANBACK_LAUNCHER` plus `tv_banner.webp`, so Android TV & Google TV show **Signage** directly on your TV home screen like any native TV app.
- **Responsive Window-Size Layouts**:
  - **Phones (< 600 dp)**: Bottom navigation bar, 3-column default photo timeline (customizable **2–8 columns** in Library settings), touch gestures, pinch/double-tap zoom.
  - **Tablets & Foldables (≥ 600 dp)**: Side navigation rail, 4–6 column default photo grid (customizable **3–10 columns** in Library settings), side-by-side EXIF details pane.
  - **Android TV / Google TV**: Automatic `UiModeManager` TV detection, navigation rail, overscan-safe margins (`24 dp × 18 dp`), high-contrast Google blue focus rings, dedicated **Select** button, and full D-pad & media-key remote control.
- **Zero Duplicate Setup**: One APK file works on every family device with the exact same Firebase Google Sign-In SHA-1 fingerprint.

> Need 3 separate flavor APKs in the future (for size optimization or TV-only builds)? See **How to Advance Features → Splitting into 3 Separate APKs** below or in `Agent.md`.

---

## Key Features

- **Google Photos Experience + Setizen Cyberpunk Glass Mode**: Clean date-grouped timeline, sticky navigation, and **System / Light / Dark / Setizen** themes. **Setizen** transforms the app into a futuristic dark mode backed by **3 built-in cyberpunk wallpapers or your own Photo Picker image**, real pixel-sampled frosted glassmorphism, configurable blur/dim/ambient motion glow, and neon rim accents.
- **Adjustable Photo Grid Size (`Library → Photo Grid Size`)**: Ctrl+Scroll-style density slider lets you shrink or enlarge photo tiles on the fly (**2–8 per row** on phones, **3–10 per row** on tablets/TV) with a live preview bar and a 1-tap **Auto** reset chip.
- **Full Slideshow With Complete Video Playback & Screen Wake-Lock**:
  - Automatically keeps the phone, tablet, or TV screen **awake** (`FLAG_KEEP_SCREEN_ON` + `keepScreenOn`) during active slideshows and video playback so the display never turns off idle.
  - Plays **complete videos** that sit between photos inside a slideshow before smoothly advancing to the next item (auto-skips after 2 s if a video stream errors so the slideshow never stalls).
  - Fullscreen photo viewer with 90° rotate, flip, pinch/double-tap zoom + pan, **Ken Burns slow pan/zoom motion**, optional minimal date/caption pill, and a customizable **Slideshow Studio** (fade color presets, fade duration `0–1500 ms`, slide visible time `2–30 s`, shuffle, loop, and live preview).
- **Seamless Background Music Player**: Toggle **Background Music** in Slideshow Studio or launch from **Albums → Music** to stream songs directly from any connected shared Drive folder or a dedicated **Music Only** Drive folder (excluded from Photos timeline). Supports folder-order/shuffle, repeat (`OFF`/`ALL`/`ONE`), seek, volume/mute, a touch + TV-remote reorderable **Advanced Queue**, and a persistent **Mini-Player** across all tabs. When a video starts inside or outside a slideshow, music smoothly **fades out and pauses**—staying paused seamlessly across back-to-back videos—and automatically **fades back in** when returning to a photo or closing the player.
- **Smart Bounded Temporary Cache (`Library → Temporary Cache`)**:
  - **64 MB LRU thumbnail disk cache** (`32 MB` on low-RAM devices) + **6-hour / 4 MB JSON metadata index cache** stored strictly inside OS-managed `cacheDir`.
  - Navigating tabs or reopening the app hydrates your library immediately without repeatedly re-fetching Google Drive metadata (tap **Refresh** anytime for a forced rescan).
  - Never stores OAuth tokens or permanent large files, auto-evicts older entries, displays current MB usage with a **Clear** button, and automatically clears on **Sign Out**, **Archive leave/delete**, or memory pressure.
- **Read-Only Google Drive Integration**: Uses `https://www.googleapis.com/auth/drive.readonly`. OAuth tokens stay strictly in memory—never saved to disk—and Signage never modifies or deletes files in Google Drive.
- **Metadata-Only Family Sync & Archive Recovery (Firebase Firestore)**: Stores only workspace membership, connected folder links (with optional **Music Only** folder role), shared custom albums, favorites, archive/trash flags, reactions/notes, and a salted SHA-256 hash of the **4-digit Organizer PIN**. Inside **Library settings**, creators can **delete** an archive (protected by a mandatory typed **`NITIN`** safety confirmation), members can **leave** an archive, and anyone can **switch**, **join via invite code**, or **create a new archive**.
- **4-Digit Organizer PIN Protection**:
  - **Any family member** can browse, search, resize grids, play videos/music, launch slideshows, add emoji reactions/notes, view EXIF/GPS details, and save copies to their device without knowing the PIN.
  - **Only Organizers** who enter the 4-digit PIN can connect/disconnect Drive folders, create/rename/delete custom albums, toggle favorites/archive/trash, or change the PIN.
- **On This Day, Family Notes & Emoji Reactions**: Automatically surfaces memories from today's date in previous years right on the Photos timeline with 1-tap slideshow playback. Any family member can tap emoji reactions (`❤️ 😂 😍 🎉 🙏`) or leave a short memory note inside the viewer & Info Panel—synced as tiny text metadata in Firestore.
- **In-App Updates (`Library → App Updates`)**: Factory-configured to check **`1712Nitin/Signages`** on GitHub Releases (with a **Manual / Custom Repo** toggle and **Reset to Factory** button). Downloads the universal APK over HTTPS with live progress, verifies **SHA-256** checksums, handles Android's one-time *Install unknown apps* setting, and hands off to the official Android installer—plus an optional daily background check with a subtle Library update badge. Current release build: **`v1.0.2` (`versionCode = 3`)**.
- **Lightweight Optimized Build (`6.0 MB`)**: R8 code & resource shrinking, WebP-compressed Setizen wallpapers, launcher foreground & TV banner, deduplicated drawables, Compose `contentType` recycling, and low-RAM-aware Coil caching.
- **Media3 ExoPlayer Video Streaming**: Streams videos directly from Google Drive with play/pause, volume slider & mute, playback speed (`0.5x`–`2x`), timeline scrubbing, ±10s seek, looping, fullscreen landscape toggle, slideshow next/prev controls, and "Open in Google Drive" fallback.
- **Albums, Search & Library Utilities**: Custom family albums (with custom cover selection & share invite), auto-detected Google Drive albums, member avatars, keyword + media-type + member + year + sort filters, Favorites, Recently Added, Recently Viewed, Archive, soft Trash, Duplicate Detection (MD5 checksum & file name/size), and zero-permission `MediaStore` bulk downloads.
- **Rich Information Panel**: Filename, capture date (EXIF), upload date, MIME/format, file size, pixel dimensions & resolution badge (`4K`, `1080p`, `12 MP`), camera make/model/exposure summary, GPS coordinates with Google Maps link, family note/reactions, and contributor info.

---

## Install & Setup Guide

### 1. Download / Install the APK

Download **`releases/signage-universal.apk`** (`6.0 MB`) and optional **`releases/signage-universal.apk.sha256`** from this repository.

- **On Android Phone or Tablet**:
  1. Download `signage-universal.apk` on the device.
  2. Tap the APK and allow **Install unknown apps** when prompted.
- **On Android TV / Google TV**:
  - *Option A (Downloader / File Manager)*: Transfer `signage-universal.apk` via USB drive, Google Drive, or the *Downloader* / *Send Files to TV* app, then open it to install.
  - *Option B (ADB from a computer)*:
    ```bash
    adb connect <TV_IP_ADDRESS>:5555
    adb install -r releases/signage-universal.apk
    ```
  - **Signage** will appear in your Android TV Apps row with its custom 16:9 banner and tilted blackhole launcher icon.

### 2. Google Drive on Android TV (Wi-Fi Phone Pairing)

Google Play Services on Android TV / Google TV restricts on-screen OAuth consent for `drive.readonly` (`Error 400: invalid_request`). **Signage v1.0.2+** handles this automatically:

1. On your **TV**, tap **Refresh** / **Connect Google Drive** (or **Library → Connect Drive via Phone**) to display a 6-digit **Pairing PIN** and local Wi-Fi address.
2. On your **Phone** (same Wi-Fi), open **Signage → Library → Link TV Drive**, pick your TV (auto-discovered via Wi-Fi, or enter IP & port), type the 6-digit PIN, and tap **Approve & Send**.
3. The TV receives your temporary read-only Drive token strictly in memory (never written to disk or Firestore) and immediately syncs all shared photos, videos, and music.

### 3. Google Cloud OAuth Note (Important for Family Members)

This build is debug-signed (`debug.keystore`) with its SHA-1 already registered in Firebase & Google Cloud project **`gen-lang-client-0652947860`**, so Google Sign-In works immediately out of the box when sideloaded (and upgrades smoothly in-place over previous versions since the `applicationId` and signing key are preserved).

If a family member sees **`Error 403: access_denied`** while signing in, open **Google Cloud Console → Google Auth Platform → Audience → Test users** for project `gen-lang-client-0652947860` and add their Gmail address (required while the OAuth consent screen is in Testing mode).

### 4. Sharing Drive Folders With Your Family

1. Have each contributor put photos/videos in a Google Drive folder and share it (**Viewer** access) with the Gmail accounts of everyone who will view it (including the Gmail signed into your TV).
2. One organizer creates a **Family Library** in Signage, sets a **4-digit Organizer PIN**, and shares the **Invite Code** (e.g., `KF7A9C2E`) with family members.
3. Unlock Organizer Mode (`Lock` icon → 4-digit PIN) and connect the shared Google Drive folder link(s). Everyone who joins with the invite code sees the synced gallery automatically!

---

## Android TV Remote Control Guide

| Screen | Remote Button | Action |
|---|---|---|
| **Any Screen** | **D-Pad Up / Down / Left / Right** | Move focus highlight (Google blue border + subtle scale) |
| **Any Screen** | **Center / OK / Enter** | Open focused photo/video, toggle tab, or press button |
| **Any Screen** | **Back** | Exit viewer, close dialog, exit selection mode, or go back |
| **Timeline / Albums** | **Select** button (top of grid) | Enter multi-select mode without needing touch long-press |
| **PIN Keypad** | **D-Pad** or **0–9 Number Keys** | Enter 4-digit Organizer PIN directly from numeric remote buttons |
| **Photo Viewer** | **Left / Right** *(when controls hidden or stage focused)* | Previous / Next item |
| **Photo Viewer** | **Center / OK** *(on stage)* or **Up / Down** *(when hidden)* | Show / Hide viewer buttons & slideshow bar |
| **Photo Viewer** | **Play/Pause** / **Channel Up/Down** | Toggle slideshow playback / skip forward or back |
| **Photo & Video** | **Info** / **Menu** | Open EXIF, camera, GPS, and contributor Info Panel |
| **Video Player** | **Center / OK** *(on stage)* or **Play/Pause** | Play / Pause video |
| **Video Player** | **Left / Right** *(on stage or timeline slider)* | Seek ±10s (stage) or scrub ±5s (when timeline slider is focused) |
| **Video Player** | **Rewind / Fast Forward** | Seek −10s / +10s anytime |

---

## How to Advance Signage in the Future

If you want to expand Signage later without breaking Google Drive safety, Firebase quota efficiency, or Phone/Tablet/TV compatibility, follow this roadmap (detailed code recipes live in **`Agent.md`**):

1. **AI Smart Search & Auto-Tagging (Zero Storage Bloat)**
   - Use **Firebase AI Logic** (Gemini multimodal/text) or on-device **Google ML Kit** (`ImageLabeling` / `FaceDetection`) to search queries like *"beach sunset 2024"* or group faces locally on-device, caching only lightweight tag strings in Firestore or Room.
2. **Android TV Ambient / Screensaver Mode**
   - Add a native Android `DreamService` (`android.service.dreams.DreamService`) in `app/` that cycles through your **Favorites** album with slow Ken Burns motion when the TV is idle.
3. **Chromecast / Phone-to-TV Casting**
   - Integrate `androidx.mediarouter` + Google Cast SDK so family members can tap a Cast button on their phone to hand off a photo slideshow or ExoPlayer video stream straight to a Chromecast or Google TV.
4. **Optional Photo/Video Upload (Safe Opt-In)**
   - Keep `drive.readonly` as the default for family viewers. Only add an opt-in upload flow (using Android's zero-permission **Photo Picker** + Google Drive multipart upload into a designated "Family Uploads" folder) if you explicitly request `drive.file` scope when an organizer enables uploads.
5. **Publishing to Google Play (Production Signing)**
   - Create a real upload keystore (`upload-keystore.jks`), add its SHA-1 & SHA-256 fingerprints to **Firebase Console → Project Settings** and **Google Cloud OAuth Credentials**, and build an Android App Bundle (`./gradlew :app:bundleRelease`).
6. **Splitting Into 3 Separate APKs (`phone`, `tablet`, `tv`) — Only If Needed**
   - Today's universal APK works everywhere, but if you later add heavy TV-only or phone-only SDKs, define `flavorDimensions += "device"` with `phone`, `tablet`, and `tv` `productFlavors` in `app/build.gradle.kts` (see `Agent.md` §5 for the exact Gradle template).
