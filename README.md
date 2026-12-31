# Kinsfolk — Family Media Gallery (Phone, Tablet & Android TV)

**Kinsfolk** is a Google Photos-inspired native Android family media library for **Android Phones, Tablets, Foldables, and Android TV / Google TV**. It brings every family member's shared **Google Drive** folders together into one unified, fast, read-only gallery—without paying for extra cloud media storage.

---

## Why One Universal APK? (Phone, Tablet & TV)

Kinsfolk ships as **one universal installable APK** (`releases/kinsfolk-universal.apk`) instead of three separate Phone / Tablet / TV APKs:

- **Native Android TV Launcher Support**: `AndroidManifest.xml` declares both `android.intent.category.LAUNCHER` and `android.intent.category.LEANBACK_LAUNCHER` plus `tv_banner.png`, so Android TV & Google TV show **Kinsfolk** directly on your TV home screen like any native TV app.
- **Responsive Window-Size Layouts**:
  - **Phones (< 600 dp)**: Bottom navigation bar, 3-column photo timeline, touch gestures, pinch/double-tap zoom.
  - **Tablets & Foldables (≥ 600 dp)**: Side navigation rail, 4–6 column photo grid, side-by-side EXIF details pane.
  - **Android TV / Google TV**: Automatic `UiModeManager` TV detection, navigation rail, overscan-safe margins (`24 dp × 18 dp`), high-contrast Google blue focus rings, dedicated **Select** button, and full D-pad & media-key remote control.
- **Zero Duplicate Setup**: One APK file works on every family device with the exact same Firebase Google Sign-In SHA-1 fingerprint.

> Need 3 separate flavor APKs in the future (for size optimization or TV-only builds)? See **How to Advance Features → Splitting into 3 Separate APKs** below or in `Agent.md`.

---

## Key Features

- **Google Photos Experience + Setizen Cyberpunk Glass Mode**: Clean date-grouped timeline, sticky navigation, and **System / Light / Dark / Setizen** themes. **Setizen** transforms the app into a futuristic dark mode backed by **3 built-in cyberpunk wallpapers or your own Photo Picker image**, real pixel-sampled frosted glassmorphism, configurable blur/dim/ambient motion glow, and neon rim accents.
- **Read-Only Google Drive Integration**: Uses `https://www.googleapis.com/auth/drive.readonly`. OAuth tokens stay strictly in memory—never saved to disk—and Kinsfolk never modifies or deletes files in Google Drive.
- **Metadata-Only Family Sync & Archive Recovery (Firebase Firestore)**: Stores only workspace membership, connected folder links (with optional **Music Only** folder role), shared custom albums, favorites, archive/trash flags, and a salted SHA-256 hash of the **4-digit Organizer PIN**. Inside **Library settings**, creators can **delete** an archive, members can **leave** an archive, and anyone can **switch**, **join via invite code**, or **create a new archive**.
- **4-Digit Organizer PIN Protection**:
  - **Any family member** can browse, search, play videos/music, launch slideshows, view EXIF/GPS details, and save copies to their device without knowing the PIN.
  - **Only Organizers** who enter the 4-digit PIN can connect/disconnect Drive folders, create/rename/delete custom albums, toggle favorites/archive/trash, or change the PIN.
- **Slideshow Studio & Shared-Folder Background Music Player**: Fullscreen photo viewer with 90° rotate, flip, pinch/double-tap zoom + pan, and a customizable **Slideshow Studio** (fade color presets, fade duration `0–1500 ms`, slide visible time `2–30 s`, shuffle, loop, and live preview). Toggle **Background Music** to stream songs directly from any connected shared Drive folder or a dedicated **Music Only** Drive folder (excluded from Photos timeline), with folder-order/shuffle, repeat (`OFF`/`ALL`/`ONE`), seek, volume/mute, and a touch + TV-remote reorderable **Advanced Queue**. Launch the same player from **Albums → Music** to keep music playing across all tabs with a compact **Mini-Player** (auto-pauses while a video plays and resumes when closed).
- **Media3 ExoPlayer Video Streaming**: Streams videos directly from Google Drive with play/pause, volume slider & mute, playback speed (`0.5x`–`2x`), timeline scrubbing, ±10s seek, looping, fullscreen landscape toggle, and "Open in Google Drive" fallback.
- **Albums, Search & Library Utilities**: Custom family albums (with custom cover selection & share invite), auto-detected Google Drive albums, member avatars, keyword + media-type + member + year + sort filters, Favorites, Recently Added, Recently Viewed, Archive, soft Trash, Duplicate Detection (MD5 checksum & file name/size), and zero-permission `MediaStore` bulk downloads.
- **Rich Information Panel**: Filename, capture date (EXIF), upload date, MIME/format, file size, pixel dimensions & resolution badge (`4K`, `1080p`, `12 MP`), camera make/model/exposure summary, GPS coordinates with Google Maps link, and contributor info.

---

## Install & Setup Guide

### 1. Download / Install the APK

Download **`releases/kinsfolk-universal.apk`** from this repository.

- **On Android Phone or Tablet**:
  1. Download `kinsfolk-universal.apk` on the device.
  2. Tap the APK and allow **Install unknown apps** when prompted.
- **On Android TV / Google TV**:
  - *Option A (Downloader / File Manager)*: Transfer `kinsfolk-universal.apk` via USB drive, Google Drive, or the *Downloader* / *Send Files to TV* app, then open it to install.
  - *Option B (ADB from a computer)*:
    ```bash
    adb connect <TV_IP_ADDRESS>:5555
    adb install -r releases/kinsfolk-universal.apk
    ```
  - **Kinsfolk** will appear in your Android TV Apps row with its custom 16:9 **Kinsfolk · Family Gallery** banner.

### 2. Google Cloud OAuth Note (Important for Family Members)

This build is debug-signed (`debug.keystore`) with its SHA-1 already registered in Firebase & Google Cloud project **`gen-lang-client-0652947860`**, so Google Sign-In works immediately out of the box when sideloaded.

If a family member sees **`Error 403: access_denied`** while signing in, open **Google Cloud Console → Google Auth Platform → Audience → Test users** for project `gen-lang-client-0652947860` and add their Gmail address (required while the OAuth consent screen is in Testing mode).

### 3. Sharing Drive Folders With Your Family

1. Have each contributor put photos/videos in a Google Drive folder and share it (**Viewer** access) with the Gmail accounts of everyone who will view it (including the Gmail signed into your TV).
2. One organizer creates a **Family Library** in Kinsfolk, sets a **4-digit Organizer PIN**, and shares the **Invite Code** (e.g., `KF7A9C2E`) with family members.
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
| **Photo Viewer** | **Left / Right** *(when controls hidden or stage focused)* | Previous / Next photo |
| **Photo Viewer** | **Center / OK** *(on stage)* or **Up / Down** *(when hidden)* | Show / Hide viewer buttons & slideshow bar |
| **Photo Viewer** | **Play/Pause** / **Channel Up/Down** | Toggle slideshow playback / skip forward or back |
| **Photo & Video** | **Info** / **Menu** | Open EXIF, camera, GPS, and contributor Info Panel |
| **Video Player** | **Center / OK** *(on stage)* or **Play/Pause** | Play / Pause video |
| **Video Player** | **Left / Right** *(on stage or timeline slider)* | Seek ±10s (stage) or scrub ±5s (when timeline slider is focused) |
| **Video Player** | **Rewind / Fast Forward** | Seek −10s / +10s anytime |

---

## How to Advance Kinsfolk in the Future

If you want to expand Kinsfolk later without breaking Google Drive safety, Firebase quota efficiency, or Phone/Tablet/TV compatibility, follow this roadmap (detailed code recipes live in **`Agent.md`**):

1. **AI Smart Search & Auto-Tagging (Zero Storage Bloat)**
   - Use **Firebase AI Logic** (Gemini multimodal/text) or on-device **Google ML Kit** (`ImageLabeling` / `FaceDetection`) to search queries like *"beach sunset 2024"* or group faces locally on-device, caching only lightweight tag strings in Firestore or Room.
2. **Android TV Ambient / Screensaver Mode**
   - Add a native Android `DreamService` (`android.service.dreams.DreamService`) in `app/` that cycles through your **Favorites** album with slow Ken Burns motion when the TV is idle.
3. **Chromecast / Phone-to-TV Casting**
   - Integrate `androidx.mediarouter` + Google Cast SDK so family members can tap a Cast button on their phone to hand off a photo slideshow or ExoPlayer video stream straight to a Chromecast or Google TV.
4. **Optional Photo/Video Upload (Safe Opt-In)**
   - Keep `drive.readonly` as the default for family viewers. Only add an opt-in upload flow (using Android's zero-permission **Photo Picker** + Google Drive multipart upload into a designated "Family Uploads" folder) if you explicitly request `drive.file` scope when an organizer enables uploads.
5. **Offline Smart Caching (Room + Coil Disk Cache Tuning)**
   - Index already-fetched Drive `MediaItem` metadata in a **Room** cache for instant cold-boot browsing on airplanes/travel before network sync refreshes from Firestore and Drive.
6. **Publishing to Google Play (Production Signing)**
   - Create a real upload keystore (`upload-keystore.jks`), add its SHA-1 & SHA-256 fingerprints to **Firebase Console → Project Settings** and **Google Cloud OAuth Credentials**, enable R8 (`isMinifyEnabled = true`), and build an Android App Bundle (`./gradlew :app:bundleRelease`).
7. **Splitting Into 3 Separate APKs (`phone`, `tablet`, `tv`) — Only If Needed**
   - Today's universal APK works everywhere, but if you later add heavy TV-only or phone-only SDKs, define `flavorDimensions += "device"` with `phone`, `tablet`, and `tv` `productFlavors` in `app/build.gradle.kts` (see `Agent.md` §5 for the exact Gradle template).
