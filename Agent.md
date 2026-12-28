# Agent Guide — Kinsfolk (Android)

This document gives future developers and AI coding agents exact context on **Kinsfolk**'s native Android architecture, security & Drive invariants, Android TV focus rules, and step-by-step recipes for advancing the app safely.

---

## 1. Architecture at a Glance

Kinsfolk is a **native Kotlin + Jetpack Compose + Material Design 3** Android application (`minSdk 24`, `targetSdk 36`, `compileSdk 36`) designed for **Phones, Tablets, Foldables, and Android TV / Google TV** using a single universal APK (`applicationId = "com.aistudio.kinsfolk.qmrtvx"`, `namespace = "com.example"`).

### Source & Project Layout

- **App Entry & State**
  - `app/src/main/java/com/example/KinsfolkApp.kt` — `Application` subclass + Coil `ImageLoaderFactory` attaching in-memory Bearer OAuth headers (`GoogleDriveAuthManager`) and optional `X-Goog-Drive-Resource-Keys` headers.
  - `app/src/main/java/com/example/MainActivity.kt` — `enableEdgeToEdge()`, `ThemeMode` collection (`SYSTEM` / `LIGHT` / `DARK`), connectivity observation, Google Sign-In / Drive authorization launch, and root routing (`AuthScreen` → `WorkspaceOnboardingScreen` → `AdaptiveAppShell`).
  - `app/src/main/java/com/example/ui/KinsfolkViewModel.kt` — Unidirectional `StateFlow<KinsfolkUiState>`, Drive indexing orchestration, real-time Firestore bucket listeners, 4-digit Organizer PIN verification & session lock state, bulk `MediaStore` downloader, and pure `GalleryLogic` state derivation.
- **Data Layer (`app/src/main/java/com/example/data/`)**
  - `auth/GoogleDriveAuthManager.kt` — Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) → Firebase Auth + `Identity.getAuthorizationClient(...)` for `https://www.googleapis.com/auth/drive.readonly`. Stores OAuth access tokens strictly in memory (`AtomicReference`).
  - `drive/DriveClient.kt` — OkHttp Google Drive API v3 client: folder metadata, folder candidates (`Shared with me` / `My Drive`), recursive folder indexing (`indexConnectedFolders`), shortcut resolution, media streaming URL helper, and `MediaStore` downloads (`Pictures/Kinsfolk`, `Movies/Kinsfolk`, `Download/Kinsfolk`).
  - `firebase/WorkspaceRepository.kt` — Firestore CRUD & real-time snapshot listeners (`observeWorkspace`, `observeBucket`), salted SHA-256 PIN hashing (`SecureRandom` + `MessageDigest("SHA-256")`), atomic `WriteBatch` workspace creation (`workspace` + `invite` + `user` + `folders`/`albums`/`flags` buckets), and invite joining.
  - `firebase/FirestoreErrorHandler.kt` — Maps Firebase/Firestore exceptions into safe user messages.
  - `logic/GalleryLogic.kt` — Pure, unit-testable domain logic (Drive URL/ID parsing, `MediaItem` normalization, date grouping, search/filter/sort, MD5 & name+size duplicate detection, EXIF & resolution formatting, safe `https://` URL validation).
  - `model/GalleryModels.kt` — Immutable domain models (`MediaItem`, `MediaKind`, `ConnectedFolder`, `CustomAlbum`, `MediaFlags`, `FamilyWorkspace`, `SlideshowConfig`, `GalleryFilters`, `LibraryScope`, `DuplicateGroup`).
  - `prefs/PreferencesStore.kt` — Jetpack DataStore for **device-local non-sensitive preferences only** (`ThemeMode`, `SlideshowConfig`, `recentlyViewedIds`).
- **UI Layer (`app/src/main/java/com/example/ui/`)**
  - `theme/Theme.kt` — Google Photos light/dark `ColorScheme` (`#1A73E8` primary blue, `#D2E3FC` containers), `Plus Jakarta Sans` + `Inter` + `JetBrains Mono` bundled `.ttf` typography (`res/font/`).
  - `components/UiPrimitives.kt` — `isTelevisionDevice()`, `tvFocusRing()` (scaled border + `zIndex` elevation), `PinKeypadDialog` (with `FocusRequester` + physical 0–9/Backspace remote key support), `OfflineBanner`, `InfoTipButton`, `ConfirmActionDialog`.
  - `components/DriveMediaImage.kt` — Authenticated thumbnail / high-res loader with graceful file-type fallback icons.
  - `components/InfoPanelSheet.kt` — Adaptive bottom sheet (phone) / 360 dp side pane (tablet & TV) showing EXIF, camera, dimensions, GPS + Maps link, and Drive metadata.
  - `screens/` — `AuthScreen.kt`, `WorkspaceOnboardingScreen.kt`, `AdaptiveAppShell.kt`, `PhotosTimelineScreen.kt`, `AlbumsScreen.kt`, `SearchScreen.kt`, `LibraryScreen.kt`, `FolderManagerDialog.kt`, `SetupGuideDialog.kt`.
  - `viewer/` — `PhotoViewerOverlay.kt` (zoom, pan, rotate, flip, slideshow, D-pad), `VideoPlayerOverlay.kt` (Media3 ExoPlayer + `OkHttpDataSource` + D-pad timeline scrubbing), `FilePreviewOverlay.kt` (PDF/Docs/Audio/Archive preview & download).
- **Firebase Security & Schema (Root)**
  - `firebase-blueprint.json`, `firestore.rules`, `firestore.test.js`, `firebase.json`.
  - `releases/kinsfolk-universal.apk` — Staged debug-signed universal APK for GitHub distribution.

---

## 2. Hard Invariants (Do NOT Break)

1. **Read-Only Google Drive Access:**
   - Keep `https://www.googleapis.com/auth/drive.readonly` in `GoogleDriveAuthManager.kt`. Never request full `drive` write scope unless implementing an explicit opt-in upload feature approved by the user.
2. **In-Memory OAuth Tokens Only:**
   - Never persist Google OAuth access tokens to DataStore, `SharedPreferences`, Room, files, or logs. Keep `GoogleDriveAuthManager` purely in-memory.
3. **Metadata-Only Firestore Sync:**
   - Store **only** workspace metadata, folder bookmarks, custom album definitions, and item flags (`favorite`, `archived`, `trashed`) in `/workspaces/{workspaceId}/data/{folders|albums|flags}`. Never upload photo/video bytes or base64 blobs to Firestore or Cloud Storage.
4. **Organizer 4-Digit PIN Integrity:**
   - Workspaces store `pinHash` (64-char hex SHA-256 of `salt + ":" + pin`) and `pinSalt`—never plaintext PINs.
   - Organizer unlock state lives in memory (`KinsfolkUiState.isOrganizerUnlocked`) and gates mutating actions (`connectFolder`, `disconnectFolder`, `createCustomAlbum`, `renameCustomAlbum`, `deleteCustomAlbum`, `setAlbumCover`, `addItemsToAlbum`, `toggleFavorite`, `setArchived`, `setTrashed`, `clearTrash`, `startChangePinFlow`).
5. **Firestore Batch Creation Rule (`existsAfter` / `getAfter`):**
   - `WorkspaceRepository.createWorkspace` atomically commits the workspace, invite, user pointer, and initial `folders`/`albums`/`flags` documents in one `WriteBatch`.
   - Keep `isWorkspaceMemberAfter(workspaceId)` (`existsAfter`/`getAfter`) on `/workspaces/{workspaceId}/data/{bucketId}` `allow create` in `firestore.rules` AND keep `workspaceBusy` guarding `resolveActiveWorkspace` in `KinsfolkViewModel.kt` so bucket snapshot listeners attach only after the batch commits.
6. **TV D-Pad Stage vs. Controls Isolation:**
   - In `PhotoViewerOverlay.kt` and `VideoPlayerOverlay.kt`, attach `stageFocusRequester` + `stageFocused` to the photo/video stage `Box`. Only handle `DirectionLeft`, `DirectionRight`, and `DirectionCenter`/`Enter` as stage navigation/play-pause when `!controlsVisible || stageFocused`. When UI buttons are visible and focused, let Compose move focus between buttons cleanly.
   - Keep dedicated hardware media keys (`MediaPlayPause`, `MediaPlay`, `MediaPause`, `MediaNext`, `MediaPrevious`, `MediaFastForward`, `MediaRewind`, `Info`, `Menu`) active globally inside both viewers.
   - Keep the clickable **Select** button (`enter_selection_button`) in `PhotosTimelineScreen` so TV remote users can start multi-selection without long-press gestures.
7. **Keystore, Manifest & Platform Metadata:**
   - **Never modify `debug.keystore` or `debug.keystore.base64`**, and do not remove `signingConfigs.debugConfig` from `app/build.gradle.kts`—the Firebase & OAuth SHA-1 (`FC:EC:2A:B1:DC:22:C5:E2:44:F3:83:FF:40:21:AA:45:9E:87:9E:8C`) depends on it.
   - Keep both `LAUNCHER` and `LEANBACK_LAUNCHER`, `touchscreen required="false"`, `leanback required="false"`, and `android:banner="@drawable/tv_banner"` in `AndroidManifest.xml`.
   - Keep `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` inside `metadata.json`.
   - Enforce `>= 48.dp` minimum touch targets and `tvFocusRing()` on interactive controls.

---

## 3. Google Drive API v3 & Android Gotchas (Already Solved)

1. **Nested `capabilities` Field Syntax:** Always query `capabilities/canListChildren` (slash notation), never dot notation (`capabilities.canListChildren`) or bare `canListChildren`.
2. **Drive Shortcuts:** Resolve `application/vnd.google-apps.shortcut` via `shortcutDetails(targetId,targetMimeType)` during both folder validation and recursive folder traversal.
3. **Shared Drives vs. `sharedWithMe`:** When `driveId != null`, query with `corpora=drive&driveId=...`; otherwise query default corpus first (`supportsAllDrives=true&includeItemsFromAllDrives=true`) and retry with `corpora=allDrives` when empty/incomplete.
4. **`resourceKey` Headers:** Send `X-Goog-Drive-Resource-Keys: <id>/<resourceKey>` on Drive API requests, Coil requests (`KinsfolkApp`), and ExoPlayer `OkHttpDataSource` requests (`VideoPlayerOverlay`).
5. **LazyColumn / LazyVerticalGrid Keys:** Prefix multi-list keys inside shared lazy containers (e.g., `"connected_${it.id}"` and `"candidate_${it.id}"` with `.distinctBy { it.id }` in `FolderManagerDialog.kt`) to prevent `IllegalArgumentException: Key was already used`.
6. **OAuth Testing Mode (`gen-lang-client-0652947860`):** Family members signing into a build while Google Auth Platform is in Testing mode must be listed under **Google Cloud Console → Google Auth Platform → Audience → Test users**.

---

## 4. Step-by-Step Guide: How to Advance Features in the Future

### A. Adding a New Media Category or Search Filter
1. Add the enum/field to `MediaKind`, `MediaFilter`, or `GalleryFilters` in `data/model/GalleryModels.kt`.
2. Implement pure classification & filtering in `data/logic/GalleryLogic.kt` (`normalizeMediaKind`, `filterAndSortMedia`).
3. Expose UI chips/options in `ui/screens/SearchScreen.kt` and state updaters in `ui/KinsfolkViewModel.kt`.
4. Add unit tests for the new filter rules under `app/src/test/`.

### B. Adding a New Synced Metadata Bucket (Firestore)
1. Keep media bytes out of Firestore! Only store compact maps/flags.
2. Add the new bucket name (e.g. `'comments'` or `'smartTags'`) to `isValidBucketId()` in `firestore.rules`.
3. Update `firebase-blueprint.json` and add emulator assertions in `firestore.test.js`.
4. Test locally against the Firestore Emulator (`node --test firestore.test.js`), then deploy rules (`firebase deploy --only firestore:rules` or AI Studio `deploy_firebase`).
5. Wire serialization and snapshot observation in `data/firebase/WorkspaceRepository.kt` and `KinsfolkViewModel.kt`.

### C. Adding AI Smart Search, Face Grouping, or Auto-Captions
- **Option 1 — Cloud AI via Firebase AI Logic:** Provision `ai_logic` in Firebase and call `Firebase.ai` (`gemini-2.5-flash`) with photo thumbnails or natural-language queries to generate searchable keywords/captions without leaving the Android Firebase stack.
- **Option 2 — Private On-Device ML Kit:** Add `com.google.mlkit:image-labeling` or `face-detection` to `gradle/libs.versions.toml` and `app/build.gradle.kts` to label scenes and detect family faces locally on the user's phone/tablet with zero API cost.

### D. Adding Android TV Screensaver (Ambient Photo Frame) or Chromecast
- **TV Screensaver (`DreamService`):** Implement a `KinsfolkDreamService : DreamService()` declared in `AndroidManifest.xml` (`android.permission.BIND_DREAM_SERVICE`) reading Favorites/Recent album bookmarks and displaying a slow-fade Compose `ComposeView` slideshow when Android TV idles.
- **Chromecast:** Add `androidx.mediarouter:mediarouter` + `com.google.android.gms:play-services-cast-framework` to stream public/proxied playback or Cast Receiver slideshows from phones to TVs.

### E. Adding Instant Metadata Caching for Offline Cold Boot (Room)
- Currently offline viewing works while the app stays in memory (`OfflineBanner`). To persist indexed `MediaItem` metadata across app restarts offline, add **Room** (`ksp`) caching non-sensitive Drive item metadata (`id`, `name`, `capturedAtMs`, `width`, `height`, `cameraLabel`, etc.) keyed by `workspaceId`, while continuing to sync truth from Firestore + Drive whenever online.

### F. Enabling Play Store Production Release Signing
1. Generate a dedicated release keystore (`upload-keystore.jks`) stored securely outside git.
2. Obtain its SHA-1 and SHA-256 via `keytool -list -v -keystore upload-keystore.jks`.
3. Register both fingerprints in **Firebase Console → Project Settings → Your Android App** and **Google Cloud Console → Credentials → Android OAuth Client**.
4. Set `isMinifyEnabled = true` in `app/build.gradle.kts` (`buildTypes.release`) with proper ProGuard keep rules, then run `./gradlew :app:bundleRelease`.

### G. Splitting Into 3 Separate APKs (Phone, Tablet, TV) — Only If Needed
Kinsfolk intentionally uses **one universal APK** so one file works on Phone, Tablet, and TV. If future size limits or TV-only dependencies require 3 separate APKs:
1. Add `flavorDimensions += "device"` inside `android { ... }` in `app/build.gradle.kts`:
   ```kotlin
   flavorDimensions += "device"
   productFlavors {
       create("phone") { dimension = "device"; applicationIdSuffix = ".phone" }
       create("tablet") { dimension = "device"; applicationIdSuffix = ".tablet" }
       create("tv") { dimension = "device"; applicationIdSuffix = ".tv" }
   }
   ```
2. Move `LEANBACK_LAUNCHER` / `tv_banner` into `app/src/tv/AndroidManifest.xml` (and `<uses-feature android:name="android.software.leanback" android:required="true" />` if Play Store TV-only).
3. Register any new suffixed `applicationId` + SHA-1 in Firebase Console so Google Sign-In keeps working.
4. Build all three: `./gradlew :app:assemblePhoneDebug :app:assembleTabletDebug :app:assembleTvDebug`.

---

## 5. Verification Commands

- **Debug APK Build:** `./gradlew :app:assembleDebug` (output: `app/build/outputs/apk/debug/app-debug.apk`, copied to `releases/kinsfolk-universal.apk`).
- **Unit & Robolectric Tests:** `./gradlew :app:testDebugUnitTest`
- **Firestore Rules Emulator Suite:** `node --test firestore.test.js` (requires local Firestore emulator on `127.0.0.1:8085`).
