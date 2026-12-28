# Agent Guide — Kinsfolk

This document gives future developers and AI coding agents exact context on how **Kinsfolk** works, its hard invariants, known Google Drive/OAuth edge cases, and the safe way to add features without regressions.

---

## 1. Architecture at a Glance

Kinsfolk is a **100% client-side, zero-backend Vite + React 19 + TypeScript SPA** configured as an installable **PWA** (`vite-plugin-pwa`).

- **No server runtime or database.** Everything runs in the browser against Google Drive REST API v3 using the signed-in user's OAuth access token.
- **Auth (`src/services/auth.ts`):** Uses Firebase Authentication (`signInWithPopup` + `GoogleAuthProvider`) requesting `https://www.googleapis.com/auth/drive.readonly`.
- **State (`src/App.tsx`):** Owns auth state, connected folder bookmarks, indexed `MediaItem[]`, `folderDiagnostics`, sync status/warnings/errors, active view (`gallery` | `albums` | `members`), filters, and modal/lightbox state.
- **Pure logic (`src/utils/galleryLogic.ts`):** Zero DOM/React/network dependencies—unit-tested directly with `node:test` via `npx --yes tsx --test src/utils/galleryLogic.test.ts`.
- **UI shell (`src/components/AppShell.tsx`):** Native-app layout (`h-[100dvh] overflow-hidden`) with a fixed `228px` desktop left rail, `56px` mobile header, and `64px` fixed 4-tab mobile bottom bar. When signed out, `SignedOutLanding` renders full-screen with no header bar.

---

## 2. Hard Invariants (Do NOT Break)

1. **Read-Only Google Drive Access Only:**
   - Keep `SCOPES = ['https://www.googleapis.com/auth/drive.readonly']` in `src/services/auth.ts`.
   - Never request write scopes (`drive`, `drive.file`) or attempt to mutate Drive files or sharing permissions.
2. **In-Memory Tokens Only:**
   - Never store OAuth access tokens in `localStorage`, `sessionStorage`, IndexedDB, cookies, or service worker caches.
   - `src/utils/folderStorage.ts` may store **only** non-sensitive folder bookmarks (`id`, `label`, `addedAt`, optional `resourceKey`) and UI sort preference.
3. **Never Mock or Seed Drive Data:**
   - When signed out, show only `SignedOutLanding`. Never populate fake photos/folders in the production UI.
4. **Never Cache Authenticated Drive Responses in Workbox:**
   - In `vite.config.ts`, `runtimeCaching` caches **only** Google Fonts (`fonts.googleapis.com`, `fonts.gstatic.com`). Do not add runtime caching rules for `googleapis.com` or `lh3.googleusercontent.com`.
5. **Preserve Google Auth Popup Guards:**
   - Keep `isSigningIn` duplicate-click guard and silent `null` return for `auth/popup-closed-by-user` and `auth/cancelled-popup-request` in `src/services/auth.ts`.
6. **Keep UI Minimal (Cinema Dark + `InfoTip`):**
   - Preserve the cinema-dark tokens in `src/index.css`:
     - Canvas: `#050505`
     - Surface: `#111113` (elevated: `#18181b`, hairline: `#27272a`)
     - Ink: `#f4f4f5` (muted: `#a1a1aa`)
     - Accent: `#f2b705` (hover: `#facc15`)
     - Fonts: `Cormorant Garamond` (`font-display`), `Plus Jakarta Sans` (`font-sans`), `JetBrains Mono` (`font-mono` for tabular counts/dates/badges)
   - Put explanatory text inside compact circular **`i`** (`InfoTip`) popovers rather than adding explanatory paragraphs directly into screens.
   - `InfoTip` tooltip `<span>` must keep `whitespace-normal break-words` and `max-w-[calc(100vw-2rem)]` so tooltips never inherit `whitespace-nowrap` from inline wrappers or overflow mobile viewports.

---

## 3. Google Drive API v3 Gotchas (Already Solved—Preserve These)

Every workaround in `src/services/driveClient.ts` came from real user issues:

1. **Nested `capabilities` field syntax:**
   - Must use slash notation: `capabilities/canListChildren`. Dot notation (`capabilities.canListChildren`) or bare `canListChildren` causes HTTP `400 Invalid field selection`.
2. **Shortcuts (`application/vnd.google-apps.shortcut`):**
   - Both root connected folders (`fetchFolderMetadata`) and nested items (`indexConnectedFolders`) must resolve `shortcutDetails(targetId,targetMimeType)` or shortcut folders appear empty.
3. **Shared Drives vs. `sharedWithMe` vs. `allDrives`:**
   - If a folder has `driveId`, query with `corpora: 'drive'` and `driveId`.
   - Otherwise, query the default corpus **first** (`supportsAllDrives=true`, `includeItemsFromAllDrives=true`) and retry with `corpora: 'allDrives'` only if `files.length === 0` or `incompleteSearch === true`.
4. **`resourceKey` Headers:**
   - Folder URLs can carry `?resourcekey=...`. Always parse via `parseDriveFolderRef()` in `src/utils/galleryLogic.ts`, persist optional `resourceKey` on `ConnectedFolder`, and send `X-Goog-Drive-Resource-Keys: <id>/<resourceKey>`.
5. **Unshared `My Drive` Folders (403 / 404):**
   - If `fetchFolderMetadata` throws `DriveRequestError` with `403` or `404`, stop immediately and record `"Not shared with this Google account yet. Share it in Google Drive first."` in `folderDiagnostics` + `warnings`. Do not silently fall through to an empty folder.
6. **Thumbnail CORS & HEIC Handling:**
   - `lh3.googleusercontent.com` thumbnails frequently fail CORS preflight when fetched with an `Authorization: Bearer` header. Keep the isolated `try/catch` around the thumbnail fetch so failures fall through to `files/{id}?alt=media&supportsAllDrives=true`.
   - Skip `alt=media` for `heic`/`heif` and non-photo items to avoid wasted fetches and unrenderable blobs; `DriveImage.tsx` falls back cleanly to direct `thumbnailLink` and then `FileTypeFallbackIcon`.
   - Always check `res.headers.get('content-type')?.startsWith('image/')` before calling `URL.createObjectURL`.
7. **Previewing Non-Photo Files (`src/components/LightboxModal.tsx`):**
   - Photos use `DriveImage` (`size={1600}`). Videos, PDFs, Google Workspace files, audio, and archives render in Google Drive's `/preview` iframe (`https://drive.google.com/file/d/{id}/preview`).
8. **OAuth Testing Mode:**
   - Project ID: `gen-lang-client-0652947860` (`project_number: 206347795050`).
   - If another Gmail user hits `Error 403: access_denied`, they must be added as a **Test user** under Google Cloud Console → **Google Auth Platform → Audience → Test users**.
   - Any new hosting domain (e.g., Vercel preview/prod domain) must be added under **Firebase Console → Authentication → Settings → Authorized domains** (hostname only, no `https://` or trailing `/`).

---

## 4. PWA & Vercel Rules

- `vite-plugin-pwa` is configured in `vite.config.ts` with `registerType: 'autoUpdate'` and `devOptions: { enabled: true, type: 'module' }`.
- Keep `purpose: 'any'` (`pwa-192x192.png`, `pwa-512x512.png`) **separate** from `purpose: 'maskable'` (`pwa-maskable-512x512.png`, which has safe-zone padding on full-bleed `#050505`).
- Keep `apple-touch-icon.png` (180×180 PNG, not SVG) referenced in `index.html`.
- Keep `tsconfig.json` `compilerOptions.types` containing `"vite-plugin-pwa/client"` so `virtual:pwa-register` type-checks cleanly.
- Keep `vercel.json` headers for `/sw.js` and `/manifest.webmanifest` plus SPA fallback rewrite to `/index.html`.
- Keep `PWAInstallButton` mounted in `AppShell` and `SignedOutLanding`—it auto-hides in standalone mode and shows Safari instructions on iOS.
- Keep `vite.config.ts` server HMR/watch handling untouched if editing in AI Studio (`DISABLE_HMR`).

---

## 5. How to Add Features Safely

1. **New file categories or classification rules:**
   - Update `MediaKind` / `MediaFilter` in `src/types/gallery.ts`.
   - Update `normalizeMediaKind`, `getFileTypeLabel`, and `filterAndSortMedia` in `src/utils/galleryLogic.ts`.
   - Update `TYPE_OPTIONS` in `src/components/GalleryView.tsx`, icon mapping in `src/components/DriveImage.tsx`, and preview handling in `src/components/LightboxModal.tsx` if needed.
   - Add assertions in `src/utils/galleryLogic.test.ts`.
2. **New filters or sort modes:**
   - Keep filtering/sorting strictly pure in `filterAndSortMedia` (`src/utils/galleryLogic.ts`) so it stays fast and unit-testable.
   - Persist only non-sensitive UI preferences in `src/utils/folderStorage.ts`.
3. **New Drive API metadata fields:**
   - Add fields to `FILE_FIELDS` in `src/services/driveClient.ts` and `DriveFileRaw` / `MediaItem` in `src/types/gallery.ts`.
   - Verify nested Drive v3 field names use slash notation (`/`) inside `fields=` when querying single nested properties to avoid HTTP `400`.
4. **New views inside `AppShell`:**
   - Add the view key to `ViewMode` in `src/types/gallery.ts`.
   - Add navigation button in both the desktop left rail and mobile bottom nav inside `src/components/AppShell.tsx` (adjust `grid-cols-4` on the mobile bar if adding a 5th tab).
5. **Before finishing any change:**
   - Run unit tests: `npx --yes tsx --test src/utils/galleryLogic.test.ts`
   - Run type-check: `npm run lint` (`tsc --noEmit`)
   - Run production build: `npm run build`
   - Verify `dist/manifest.webmanifest` and `dist/sw.js` are still emitted cleanly if touching `vite.config.ts`, `index.html`, or `public/`.
   - Note: Automated browsers in CI/containers cannot sign into a real Google account; test signed-out UI, `InfoTip` popovers, `SetupGuideDrawer`, mobile horizontal overflow, and PWA manifest/SW registration cleanly without faking Drive data.

---

## 6. Known File Quirks

- `src/components/TopBar.tsx` was replaced by `src/components/AppShell.tsx` and deleted.
- `metadata.json` carries `"majorCapabilities": ["MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"]` from the starter template, though Kinsfolk makes **zero** AI/Gemini API calls and uses no `.env` secrets at runtime.
- `public/icon.svg` is retained for desktop tab favicons alongside the generated PNG icons.
