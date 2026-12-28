import type {
  ConnectedFolder,
  DriveFileRaw,
  FolderDiagnostic,
  IndexProgress,
  MediaItem,
  SharedFolderCandidate,
} from '../types/gallery';
import { normalizeDriveFile, resizeDriveThumbnailUrl } from '../utils/galleryLogic';

const DRIVE_API_BASE = 'https://www.googleapis.com/drive/v3';
const FOLDER_MIME = 'application/vnd.google-apps.folder';
const SHORTCUT_MIME = 'application/vnd.google-apps.shortcut';

const FILE_FIELDS =
  'id,name,mimeType,createdTime,modifiedTime,size,thumbnailLink,webViewLink,webContentLink,driveId,resourceKey,owners(displayName,emailAddress),imageMediaMetadata(width,height,time,cameraMake,cameraModel,exposureTime,aperture,focalLength,isoSpeed),videoMediaMetadata(width,height,durationMillis),shortcutDetails(targetId,targetMimeType)';

export class DriveAuthError extends Error {
  constructor(message = 'Your Google sign-in session expired. Please sign in again.') {
    super(message);
    this.name = 'DriveAuthError';
  }
}

export class DriveRequestError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.name = 'DriveRequestError';
    this.status = status;
  }
}

function buildResourceKeyHeader(pairs: Array<{ id: string; resourceKey?: string }>): string | null {
  const entries = pairs
    .filter((p) => Boolean(p.resourceKey))
    .map((p) => `${p.id}/${p.resourceKey}`);
  return entries.length > 0 ? entries.join(',') : null;
}

async function driveFetchJson<T>(
  url: string,
  accessToken: string,
  signal?: AbortSignal,
  resourceKeyHeader?: string | null,
): Promise<T> {
  const headers: Record<string, string> = {
    Authorization: `Bearer ${accessToken}`,
  };
  if (resourceKeyHeader) {
    headers['X-Goog-Drive-Resource-Keys'] = resourceKeyHeader;
  }

  const response = await fetch(url, {
    headers,
    signal,
  });

  if (response.status === 401) {
    throw new DriveAuthError();
  }

  if (!response.ok) {
    let detail = `Google Drive returned status ${response.status}.`;
    try {
      const payload = await response.json();
      if (payload?.error?.message) {
        detail = payload.error.message;
      }
    } catch {
      // Ignore JSON parsing failure
    }
    throw new DriveRequestError(detail, response.status);
  }

  return response.json() as Promise<T>;
}

/**
 * Fetches metadata for a specific Google Drive folder, resolving shortcuts automatically.
 */
export async function fetchFolderMetadata(
  accessToken: string,
  folderId: string,
  signal?: AbortSignal,
  resourceKey?: string,
): Promise<{
  id: string;
  name: string;
  isFolder: boolean;
  driveId?: string;
  resourceKey?: string;
  trashed?: boolean;
  canListChildren?: boolean;
}> {
  const rkHeader = buildResourceKeyHeader([{ id: folderId, resourceKey }]);
  const params = new URLSearchParams({
    fields:
      'id,name,mimeType,driveId,resourceKey,trashed,shortcutDetails(targetId,targetMimeType),capabilities/canListChildren',
    supportsAllDrives: 'true',
  });
  const data = await driveFetchJson<DriveFileRaw>(
    `${DRIVE_API_BASE}/files/${encodeURIComponent(folderId)}?${params.toString()}`,
    accessToken,
    signal,
    rkHeader,
  );

  // Follow folder shortcuts so connected shortcut folders list their real target contents.
  if (
    data.mimeType === SHORTCUT_MIME &&
    data.shortcutDetails?.targetId &&
    data.shortcutDetails.targetMimeType === FOLDER_MIME
  ) {
    const targetParams = new URLSearchParams({
      fields: 'id,name,mimeType,driveId,resourceKey,trashed,capabilities/canListChildren',
      supportsAllDrives: 'true',
    });
    const target = await driveFetchJson<DriveFileRaw>(
      `${DRIVE_API_BASE}/files/${encodeURIComponent(data.shortcutDetails.targetId)}?${targetParams.toString()}`,
      accessToken,
      signal,
    );
    return {
      id: target.id,
      name: data.name || target.name,
      isFolder: target.mimeType === FOLDER_MIME,
      driveId: target.driveId,
      resourceKey: target.resourceKey,
      trashed: target.trashed,
      canListChildren: target.capabilities?.canListChildren,
    };
  }

  return {
    id: data.id,
    name: data.name,
    isFolder: data.mimeType === FOLDER_MIME,
    driveId: data.driveId,
    resourceKey: data.resourceKey || resourceKey,
    trashed: data.trashed,
    canListChildren: data.capabilities?.canListChildren,
  };
}

/**
 * Lists folders shared with the signed-in user (or owned by them) for 1-click setup.
 */
export async function listDriveFolderCandidates(
  accessToken: string,
  mode: 'shared' | 'owned',
  signal?: AbortSignal,
): Promise<SharedFolderCandidate[]> {
  const query =
    mode === 'shared'
      ? `mimeType='${FOLDER_MIME}' and trashed=false and sharedWithMe=true`
      : `mimeType='${FOLDER_MIME}' and trashed=false and 'me' in owners`;

  const params = new URLSearchParams({
    q: query,
    pageSize: '60',
    orderBy: 'modifiedTime desc',
    fields: 'files(id,name,modifiedTime,shared,resourceKey,driveId,owners(displayName,emailAddress))',
    supportsAllDrives: 'true',
    includeItemsFromAllDrives: 'true',
  });

  const data = await driveFetchJson<{ files?: DriveFileRaw[] }>(
    `${DRIVE_API_BASE}/files?${params.toString()}`,
    accessToken,
    signal,
  );

  return (data.files ?? []).map((f) => ({
    id: f.id,
    name: f.name,
    modifiedTime: f.modifiedTime,
    shared: mode === 'shared' ? true : Boolean(f.id),
    resourceKey: f.resourceKey,
    ownerName:
      f.owners?.[0]?.displayName || f.owners?.[0]?.emailAddress?.split('@')[0] || 'Unknown owner',
  }));
}

interface QueueEntry {
  folderId: string;
  folderName: string;
  relativePath: string[];
  rootFolderId: string;
  rootFolderLabel: string;
  depth: number;
  resourceKey?: string;
  driveId?: string;
}

interface ListChildrenResult {
  files: DriveFileRaw[];
  incompleteSearch: boolean;
}

async function listFolderChildrenAllPages(
  accessToken: string,
  folderId: string,
  options: {
    corpora?: 'drive' | 'allDrives';
    driveId?: string;
    resourceKey?: string;
    signal?: AbortSignal;
    maxRemaining: number;
  },
): Promise<ListChildrenResult> {
  const collected: DriveFileRaw[] = [];
  let pageToken: string | undefined;
  let incompleteSearch = false;
  const rkHeader = buildResourceKeyHeader([{ id: folderId, resourceKey: options.resourceKey }]);

  do {
    const params = new URLSearchParams({
      q: `'${folderId.replace(/'/g, "\\'")}' in parents and trashed=false`,
      pageSize: '100',
      fields: `nextPageToken,incompleteSearch,files(${FILE_FIELDS})`,
      supportsAllDrives: 'true',
      includeItemsFromAllDrives: 'true',
    });
    if (options.corpora === 'drive' && options.driveId) {
      params.set('corpora', 'drive');
      params.set('driveId', options.driveId);
    } else if (options.corpora === 'allDrives') {
      params.set('corpora', 'allDrives');
    }
    if (pageToken) {
      params.set('pageToken', pageToken);
    }

    const page = await driveFetchJson<{
      nextPageToken?: string;
      incompleteSearch?: boolean;
      files?: DriveFileRaw[];
    }>(`${DRIVE_API_BASE}/files?${params.toString()}`, accessToken, options.signal, rkHeader);

    if (page.incompleteSearch) incompleteSearch = true;
    for (const file of page.files ?? []) {
      collected.push(file);
    }
    pageToken = page.nextPageToken;
  } while (pageToken && collected.length < options.maxRemaining && !options.signal?.aborted);

  return { files: collected, incompleteSearch };
}

const MAX_FOLDERS_PER_SYNC = 250;
const MAX_ITEMS_PER_SYNC = 3000;

/**
 * Walks one or more connected Google Drive folders breadth-first,
 * normalizing every non-folder file into unified MediaItems.
 */
export async function indexConnectedFolders(
  accessToken: string,
  folders: ConnectedFolder[],
  onProgress?: (progress: IndexProgress) => void,
  signal?: AbortSignal,
): Promise<{
  items: MediaItem[];
  warnings: string[];
  foldersScanned: number;
  folderDiagnostics: FolderDiagnostic[];
}> {
  const queue: QueueEntry[] = [];
  const diagnosticsMap = new Map<string, FolderDiagnostic>();
  const warnings: string[] = [];

  // Resolve root folder metadata first so shortcuts, Shared Drive IDs, and resourceKeys work.
  for (const folder of folders) {
    diagnosticsMap.set(folder.id, {
      id: folder.id,
      name: folder.label,
      fileCount: 0,
      subfolderCount: 0,
    });

    try {
      const meta = await fetchFolderMetadata(accessToken, folder.id, signal, folder.resourceKey);
      const diag = diagnosticsMap.get(folder.id)!;
      diag.canListChildren = meta.canListChildren;
      diag.trashed = meta.trashed;

      if (!meta.isFolder) {
        diag.error = 'This link points to a single file rather than a folder.';
        warnings.push(`"${folder.label}" is a single file, not a folder.`);
        continue;
      }
      if (meta.trashed) {
        diag.error = 'This folder is in Google Drive Trash.';
        warnings.push(`"${folder.label}" is in Trash.`);
        continue;
      }
      if (meta.canListChildren === false) {
        diag.error = 'Your signed-in Google account cannot list files inside this folder.';
        warnings.push(`No permission to list files inside "${folder.label}".`);
        continue;
      }

      queue.push({
        folderId: meta.id,
        folderName: folder.label,
        relativePath: [],
        rootFolderId: folder.id,
        rootFolderLabel: folder.label,
        depth: 0,
        resourceKey: meta.resourceKey,
        driveId: meta.driveId,
      });
    } catch (err) {
      if (err instanceof DriveAuthError) throw err;
      if ((err as Error)?.name === 'AbortError') throw err;
      if (err instanceof DriveRequestError && (err.status === 403 || err.status === 404)) {
        const diag = diagnosticsMap.get(folder.id)!;
        diag.error = 'Not shared with this Google account yet. Share it in Google Drive first.';
        warnings.push(
          `"${folder.label}" is not shared with your signed-in Google account. Ask the owner to share it in Google Drive.`,
        );
        continue;
      }
      // Still attempt listing directly in case metadata fetch failed for a non-fatal reason.
      queue.push({
        folderId: folder.id,
        folderName: folder.label,
        relativePath: [],
        rootFolderId: folder.id,
        rootFolderLabel: folder.label,
        depth: 0,
        resourceKey: folder.resourceKey,
      });
    }
  }

  const visitedFolders = new Set<string>();
  const seenFileIds = new Set<string>();
  const items: MediaItem[] = [];
  let foldersScanned = 0;

  while (
    queue.length > 0 &&
    foldersScanned < MAX_FOLDERS_PER_SYNC &&
    items.length < MAX_ITEMS_PER_SYNC
  ) {
    if (signal?.aborted) break;
    const current = queue.shift()!;
    if (visitedFolders.has(current.folderId)) continue;
    visitedFolders.add(current.folderId);

    foldersScanned += 1;
    onProgress?.({
      foldersScanned,
      itemsFound: items.length,
      currentFolderName: current.folderName,
    });

    const diag = diagnosticsMap.get(current.rootFolderId);

    try {
      const maxRemaining = MAX_ITEMS_PER_SYNC - items.length;
      let listing: ListChildrenResult;

      if (current.driveId) {
        listing = await listFolderChildrenAllPages(accessToken, current.folderId, {
          corpora: 'drive',
          driveId: current.driveId,
          resourceKey: current.resourceKey,
          signal,
          maxRemaining,
        });
      } else {
        // Default user+shared corpus first (more reliable & avoids allDrives incompleteSearch).
        listing = await listFolderChildrenAllPages(accessToken, current.folderId, {
          resourceKey: current.resourceKey,
          signal,
          maxRemaining,
        });

        // Fallback to allDrives if default corpus returned nothing or was incomplete.
        if (listing.files.length === 0 || listing.incompleteSearch) {
          const allDrivesListing = await listFolderChildrenAllPages(accessToken, current.folderId, {
            corpora: 'allDrives',
            resourceKey: current.resourceKey,
            signal,
            maxRemaining,
          });
          if (allDrivesListing.files.length > listing.files.length) {
            listing = allDrivesListing;
          }
        }
      }

      if (diag && listing.incompleteSearch) {
        diag.incompleteSearch = true;
      }

      for (const file of listing.files) {
        // Resolve Google Drive shortcuts to their real folder or file target
        if (file.mimeType === SHORTCUT_MIME && file.shortcutDetails?.targetId) {
          const targetId = file.shortcutDetails.targetId;
          const targetMime = file.shortcutDetails.targetMimeType || '';
          if (targetMime === FOLDER_MIME) {
            if (current.depth < 8 && !visitedFolders.has(targetId)) {
              if (diag) diag.subfolderCount += 1;
              queue.push({
                folderId: targetId,
                folderName: file.name,
                relativePath: [...current.relativePath, file.name],
                rootFolderId: current.rootFolderId,
                rootFolderLabel: current.rootFolderLabel,
                depth: current.depth + 1,
                resourceKey: file.resourceKey,
              });
            }
            continue;
          }
          if (!seenFileIds.has(targetId)) {
            try {
              const metaParams = new URLSearchParams({
                fields: FILE_FIELDS,
                supportsAllDrives: 'true',
              });
              const targetFile = await driveFetchJson<DriveFileRaw>(
                `${DRIVE_API_BASE}/files/${encodeURIComponent(targetId)}?${metaParams.toString()}`,
                accessToken,
                signal,
              );
              const normalizedTarget = normalizeDriveFile(targetFile, {
                rootFolderId: current.rootFolderId,
                rootFolderLabel: current.rootFolderLabel,
                albumId: current.folderId,
                relativeFolderNames: current.relativePath,
              });
              if (normalizedTarget) {
                seenFileIds.add(targetFile.id);
                items.push(normalizedTarget);
                if (diag) diag.fileCount += 1;
              }
            } catch (err) {
              if (err instanceof DriveAuthError) throw err;
              if ((err as Error)?.name === 'AbortError') throw err;
            }
          }
          continue;
        }

        if (file.mimeType === FOLDER_MIME) {
          if (current.depth < 8 && !visitedFolders.has(file.id)) {
            if (diag) diag.subfolderCount += 1;
            queue.push({
              folderId: file.id,
              folderName: file.name,
              relativePath: [...current.relativePath, file.name],
              rootFolderId: current.rootFolderId,
              rootFolderLabel: current.rootFolderLabel,
              depth: current.depth + 1,
              resourceKey: file.resourceKey,
              driveId: file.driveId ?? current.driveId,
            });
          }
          continue;
        }

        if (seenFileIds.has(file.id)) continue;
        const normalized = normalizeDriveFile(file, {
          rootFolderId: current.rootFolderId,
          rootFolderLabel: current.rootFolderLabel,
          albumId: current.folderId,
          relativeFolderNames: current.relativePath,
        });
        if (normalized) {
          seenFileIds.add(file.id);
          items.push(normalized);
          if (diag) diag.fileCount += 1;
        }
      }
    } catch (err) {
      if (err instanceof DriveAuthError) throw err;
      if ((err as Error)?.name === 'AbortError') throw err;
      const message = (err as Error).message || 'Unknown Drive error';
      if (diag && !diag.error) diag.error = message;
      warnings.push(`Could not read "${current.folderName}": ${message}`);
    }
  }

  onProgress?.({
    foldersScanned,
    itemsFound: items.length,
    currentFolderName: '',
  });

  return {
    items,
    warnings,
    foldersScanned,
    folderDiagnostics: Array.from(diagnosticsMap.values()),
  };
}

// In-memory LRU blob cache with concurrency limiter for authenticated Drive thumbnails
const MAX_CACHE_ENTRIES = 260;
const MAX_CONCURRENT_FETCHES = 6;
const blobCache = new Map<string, string>();
const inFlight = new Map<string, Promise<string | null>>();

let activeFetches = 0;
const pendingQueue: Array<() => void> = [];

function runWithLimit<T>(fn: () => Promise<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    const start = () => {
      activeFetches += 1;
      fn()
        .then(resolve, reject)
        .finally(() => {
          activeFetches -= 1;
          const next = pendingQueue.shift();
          if (next) next();
        });
    };
    if (activeFetches < MAX_CONCURRENT_FETCHES) {
      start();
    } else {
      pendingQueue.push(start);
    }
  });
}

function setCachedBlob(key: string, objectUrl: string): void {
  if (blobCache.has(key)) {
    blobCache.delete(key);
  }
  blobCache.set(key, objectUrl);
  if (blobCache.size > MAX_CACHE_ENTRIES) {
    const oldestKey = blobCache.keys().next().value;
    if (oldestKey) {
      const oldUrl = blobCache.get(oldestKey);
      blobCache.delete(oldestKey);
      if (oldUrl) URL.revokeObjectURL(oldUrl);
    }
  }
}

export function revokeAllCachedBlobs(): void {
  for (const url of blobCache.values()) {
    URL.revokeObjectURL(url);
  }
  blobCache.clear();
  inFlight.clear();
}

/**
 * Fetches an authenticated Google Drive image thumbnail (or small media fallback)
 * into a cached local Blob URL so private shared family files render cleanly without 403s.
 */
export async function fetchDriveMediaBlobUrl(
  accessToken: string,
  item: Pick<MediaItem, 'id' | 'thumbnailLink' | 'kind' | 'sizeBytes' | 'mimeType'>,
  size = 640,
): Promise<string | null> {
  const cacheKey = `${item.id}:${size}`;
  const cached = blobCache.get(cacheKey);
  if (cached) {
    blobCache.delete(cacheKey);
    blobCache.set(cacheKey, cached);
    return cached;
  }

  const existing = inFlight.get(cacheKey);
  if (existing) return existing;

  const task = runWithLimit(async () => {
    try {
      // 1. Try resized thumbnail with Bearer token (isolated catch so CORS falls through!)
      const sizedThumb = resizeDriveThumbnailUrl(item.thumbnailLink, size);
      if (sizedThumb) {
        try {
          const res = await fetch(sizedThumb, {
            headers: { Authorization: `Bearer ${accessToken}` },
          });
          if (res.status === 401) throw new DriveAuthError();
          const contentType = res.headers.get('content-type') || '';
          if (res.ok && contentType.startsWith('image/')) {
            const blob = await res.blob();
            const url = URL.createObjectURL(blob);
            setCachedBlob(cacheKey, url);
            return url;
          }
        } catch (thumbErr) {
          if (thumbErr instanceof DriveAuthError) throw thumbErr;
          // Fall through to alt=media below (lh3 often blocks Authorization CORS preflight)
        }
      }

      // 2. Reliable CORS-enabled Drive API v3 media fallback for browser-supported photos
      const lowerMime = (item.mimeType || '').toLowerCase();
      const browserRenderablePhoto =
        item.kind === 'photo' && !lowerMime.includes('heic') && !lowerMime.includes('heif');
      if (browserRenderablePhoto && (!item.sizeBytes || item.sizeBytes <= 25 * 1024 * 1024)) {
        const mediaRes = await fetch(
          `${DRIVE_API_BASE}/files/${encodeURIComponent(item.id)}?alt=media&supportsAllDrives=true`,
          { headers: { Authorization: `Bearer ${accessToken}` } },
        );
        if (mediaRes.status === 401) throw new DriveAuthError();
        const contentType = mediaRes.headers.get('content-type') || '';
        if (mediaRes.ok && contentType.startsWith('image/')) {
          const blob = await mediaRes.blob();
          const url = URL.createObjectURL(blob);
          setCachedBlob(cacheKey, url);
          return url;
        }
      }

      return null;
    } catch (err) {
      if (err instanceof DriveAuthError) throw err;
      return null;
    } finally {
      inFlight.delete(cacheKey);
    }
  });

  inFlight.set(cacheKey, task);
  return task;
}
