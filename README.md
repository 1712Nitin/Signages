# Kinsfolk

**Kinsfolk** is a zero-cost, zero-backend, installable web app (PWA) that brings every family member's shared Google Drive folders—photos, videos, PDFs, Google Docs/Sheets/Slides, audio, and archives—into one calm, cinema-dark viewer.

Each family member keeps their files inside **their own Google Drive** (using their own free 15 GB storage) and shares folder links with the family. Kinsfolk reads those folders directly in the browser using **strictly read-only** Google Drive permissions.

---

## Live Deployment

- **Production (Vercel):** https://shared-family-drive-photo-video-edi.vercel.app/
- **Hosting:** Static Vite SPA (`dist/`) on Vercel with SPA rewrites and PWA headers configured in `vercel.json`.

---

## Why Shared Google Drive Folders (Not Google Photos)?

In 2025, Google restricted automated full-library reading through the Google Photos API. Shared Google Drive folders are the permanent, free alternative:

- Every family member keeps ownership and storage quota in their **own Google Drive**.
- Uploading files in your own folder does not consume another person's storage.
- Folders can contain **any file type**—not just photos and videos.
- Removing a folder from Kinsfolk only removes the local bookmark; it **never** modifies or deletes files in Google Drive.

---

## Features

- **All Drive File Types:** Browse and filter **All**, **Media** (photos + videos), **Photos**, **Videos**, **Docs** (PDF, Google Docs/Sheets/Slides/Forms/Drawings, Office, text, Markdown, CSV, EPUB, JSON), **Audio**, and **Other** (ZIP/archives and binary files).
- **Rich Preview & Lightbox:**
  - Photos render via authenticated Blob URLs with fallback thumbnail loading and HEIC/HEIF handling.
  - Videos, PDFs, Google Workspace documents, audio, and other files preview inside Google Drive's embedded `/preview` viewer.
  - Details drawer displays file type, owner, folder path, size, capture date, camera, and EXIF summary when available, plus direct **Download** and **Open in Drive** actions.
- **Native App Shell:**
  - Cinema-dark centered sign-in splash card.
  - Desktop left navigation rail (`Files`, `Albums`, `Members`, `Folders`, `Guide`, `Install app`, account footer).
  - Compact mobile top bar and fixed 4-tab bottom navigation bar (`Files`, `Albums`, `Members`, `Folders`).
  - Minimal interface using compact circular **`i`** (`InfoTip`) popovers for contextual help instead of walls of text.
- **Smart Filtering & Views:**
  - Filter instantaneously in memory by file type, family member, folder/album, year, and search query (name, member, folder, file type).
  - Sort by **Newest**, **Oldest**, or **A–Z** (saved locally).
  - Dedicated **Albums** and **Members** overview views derived dynamically from folder structure and Drive owners.
- **Reliable Drive Folder Indexing:**
  - Resolves **Google Drive folder & file shortcuts** automatically (`shortcutDetails`).
  - Supports **Shared Drive** IDs (`corpora=drive` + `driveId`).
  - Extracts and sends optional **`resourcekey`** URL parameters via `X-Goog-Drive-Resource-Keys`.
  - Queries Drive's default corpus first and falls back to `corpora=allDrives` when results are empty or `incompleteSearch` is true.
  - Surfaces clear per-folder diagnostics (file count, subfolder count, trash warning, or `"Not shared with this Google account yet"` for 403/404 responses).
- **Shareable Links:** Copy a single `?folder=ID1,ID2` link from **Folders** to load the same folder set on another family member's device.
- **Installable PWA:**
  - Full Web App Manifest (`id`, `name`, `short_name: "Kinsfolk"`, `display: "standalone"`).
  - Custom obsidian-and-amber icons (`192×192`, `512×512`, padded `512×512` maskable, `180×180` Apple touch icon, and SVG favicon).
  - Auto-updating Workbox service worker (`vite-plugin-pwa`) caching static app shell assets and Google Fonts only (never Drive API data or tokens).
  - In-app **Install app** button handling Chromium `beforeinstallprompt` and iOS Safari **Add to Home Screen** instructions.
  - Non-intrusive offline indicator banner when connectivity drops.

---

## How Sharing & Access Work

Understanding Drive permissions prevents the most common confusion:

1. **Read-Only Scope:** Kinsfolk requests only `https://www.googleapis.com/auth/drive.readonly`. It cannot upload, edit, delete, or change sharing permissions on any folder.
2. **Who Sees What:**
   - **Shared folders** (shared with family Gmail addresses in Google Drive) are visible to every invited account that signs into Kinsfolk.
   - **Unshared `My Drive` folders** stay strictly private to the owner's session. Use the **open-in-Drive** icon button next to any connected folder in **Folders** to jump straight to Google Drive and click **Share**.
3. **Device Bookmarks:** Connected folder lists are stored in the browser's `localStorage` (`kinsfolk_connected_folders_v1`). Use **Copy share link** inside **Folders** when setting up another phone or laptop.
4. **OAuth Testing Mode:** Keep the Google Cloud project in **Testing** mode (up to 100 family Gmail addresses, no restricted-scope verification needed). Any Gmail account signing in must be listed as a **Test user**:
   - **Google Cloud Console** → Project `gen-lang-client-0652947860` → **Google Auth Platform → Audience → Test users**.

---

## Privacy & Security

- **No Backend Database:** No user photos, filenames, metadata, or tokens are stored on any server.
- **In-Memory Tokens Only:** Google OAuth access tokens live strictly in memory inside `src/services/auth.ts` and are never written to `localStorage` or `sessionStorage`.
- **Safe Local Storage:** Only non-sensitive folder bookmarks (ID, label, optional `resourceKey`) and sort order preference are saved in `localStorage`.
- **Client-Side Auth Config:** `firebase-applet-config.json` holds public Firebase web app identifiers protected by **Firebase Authorized Domains**. Never commit private secrets or `.env` files (already ignored by `.gitignore`).

---

## Tech Stack

- **UI:** React 19, TypeScript, Tailwind CSS v4, Lucide React
- **Build & PWA:** Vite 8, `vite-plugin-pwa`, Workbox
- **Auth:** Firebase Authentication (Google Sign-In popup with `drive.readonly` scope)
- **Data Source:** Google Drive REST API v3 (direct browser `fetch` with Bearer token)
- **Testing:** Node built-in test runner (`node:test`) via `tsx`

---

## Project Structure

```text
├── index.html                        # HTML entry point, fonts, PWA/iOS meta tags
├── metadata.json                     # App name & description metadata
├── firebase-applet-config.json       # Public Firebase web config
├── vercel.json                       # Vercel SPA rewrites + SW/manifest headers
├── vite.config.ts                    # Vite + Tailwind v4 + VitePWA configuration
├── tsconfig.json                     # TypeScript config (includes vite-plugin-pwa/client)
├── public/
│   ├── icon.svg                      # Vector favicon
│   ├── pwa-192x192.png               # Standard PWA icon
│   ├── pwa-512x512.png               # Large PWA icon
│   ├── pwa-maskable-512x512.png      # Safe-zone padded Android maskable icon
│   └── apple-touch-icon.png          # iOS Safari home screen icon (180×180)
└── src/
    ├── main.tsx                      # App bootstrap + service worker registration
    ├── index.css                     # Cinema-dark theme tokens, fonts, Google button CSS
    ├── App.tsx                       # Auth, sync orchestration, view switching, modals
    ├── types/
    │   └── gallery.ts                # Core TypeScript types & DEFAULT_FILTERS
    ├── services/
    │   ├── auth.ts                   # Firebase Google Sign-In & in-memory token cache
    │   └── driveClient.ts            # Drive API v3 crawler, shortcuts, resourceKeys, LRU blob cache
    ├── hooks/
    │   └── usePWAInstall.ts          # beforeinstallprompt, standalone & iOS detection
    ├── utils/
    │   ├── galleryLogic.ts           # Pure URL parsing, file classification, filtering, summaries
    │   ├── galleryLogic.test.ts      # Unit tests for galleryLogic
    │   └── folderStorage.ts          # Non-sensitive localStorage persistence
    └── components/
        ├── AppShell.tsx              # Desktop sidebar rail + mobile top bar & bottom tabs
        ├── SignedOutLanding.tsx      # Centered app sign-in splash card
        ├── EmptyConnectState.tsx     # First-run folder connection state
        ├── GalleryView.tsx           # Search, type filter bar, selects, responsive tile grid
        ├── AlbumsView.tsx            # Derived folder/album cards
        ├── MembersView.tsx           # Derived family member cards
        ├── DriveImage.tsx            # Authenticated Blob thumbnail loader + typed fallbacks
        ├── LightboxModal.tsx         # Photo lightbox, Drive /preview iframe, EXIF/details drawer
        ├── FolderManagerModal.tsx    # Connect/disconnect folders, counts, Share in Drive link
        ├── SetupGuideDrawer.tsx      # Slide-over setup guide (Own Drives default tab)
        ├── InfoTip.tsx               # Compact circular "i" help popover
        ├── PWAInstallButton.tsx      # Native install button + iOS Safari modal guide
        └── OfflineIndicator.tsx      # Offline status notice
```

---

## Local Development & Verification

```bash
# Install dependencies
npm install

# Run dev server on port 3000
npm run dev

# Run pure-logic unit tests
npx --yes tsx --test src/utils/galleryLogic.test.ts

# Type-check
npm run lint

# Build production bundle (includes manifest.webmanifest and sw.js in dist/)
npm run build

# Preview production build
npm run preview
```

> **Note:** When running locally on a new domain or port, make sure that hostname is listed under **Firebase Console → Authentication → Settings → Authorized domains** if Google Sign-In reports `auth/unauthorized-domain`.

---

## Deploying to Vercel

1. Push the repository to GitHub (keep `.env` excluded—Kinsfolk requires no `.env` secrets at runtime).
2. In **Vercel**, import the GitHub repo using default **Vite** settings:
   - Build Command: `npm run build`
   - Output Directory: `dist`
3. After deploying, add your Vercel hostname (without `https://` or trailing `/`) to:
   - **Firebase Console → Project `gen-lang-client-0652947860` → Authentication → Settings → Authorized domains**
4. If Google Sign-In shows an origin error, also add the full `https://...vercel.app` origin under **Authorized JavaScript origins** for the OAuth client in Google Cloud Console → **Google Auth Platform → Clients**.

---

## Installing as an App

- **Android / Desktop (Chrome, Edge):** Open the live Vercel URL and click **Install app** (in the sign-in screen, desktop sidebar, or mobile header), or use the browser's install prompt.
- **iPhone / iPad (Safari):** Tap **Install app** inside Kinsfolk for step-by-step instructions (**Share → Add to Home Screen → Add**).

---

## License

Apache-2.0
