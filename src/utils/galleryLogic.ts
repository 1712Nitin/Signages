import type {
  AlbumSummary,
  ConnectedFolder,
  DriveFileRaw,
  GalleryFilters,
  MediaItem,
  MediaKind,
  MemberSummary,
} from '../types/gallery';

const DRIVE_FOLDER_ID_REGEX = /^[a-zA-Z0-9_-]{10,120}$/;

/**
 * Extracts a Google Drive folder ID and optional resourceKey from common URL formats or raw IDs.
 */
export function parseDriveFolderRef(
  input: string,
): { id: string; resourceKey?: string } | null {
  const trimmed = input.trim();
  if (!trimmed) return null;

  if (DRIVE_FOLDER_ID_REGEX.test(trimmed) && !trimmed.includes('http')) {
    return { id: trimmed };
  }

  try {
    const url = new URL(trimmed);
    const host = url.hostname.toLowerCase();
    if (!host.endsWith('google.com')) return null;

    const resourceKey =
      url.searchParams.get('resourcekey') || url.searchParams.get('resourceKey') || undefined;

    const folderMatch = url.pathname.match(/\/folders\/([a-zA-Z0-9_-]{10,120})/);
    if (folderMatch?.[1]) {
      return resourceKey ? { id: folderMatch[1], resourceKey } : { id: folderMatch[1] };
    }

    const queryId = url.searchParams.get('id');
    if (queryId && DRIVE_FOLDER_ID_REGEX.test(queryId)) {
      return resourceKey ? { id: queryId, resourceKey } : { id: queryId };
    }
  } catch {
    return null;
  }

  return null;
}

/**
 * Extracts a Google Drive folder ID from common sharing URL formats or raw IDs.
 */
export function parseDriveFolderId(input: string): string | null {
  return parseDriveFolderRef(input)?.id ?? null;
}

/**
 * Parses comma-separated or repeated `?folder=` URL query parameters.
 */
export function parseFolderIdsFromSearch(search: string): string[] {
  const params = new URLSearchParams(search);
  const rawValues = [...params.getAll('folder'), ...params.getAll('folders')];
  const seen = new Set<string>();
  const result: string[] = [];

  for (const raw of rawValues) {
    for (const part of raw.split(',')) {
      const id = parseDriveFolderId(part);
      if (id && !seen.has(id)) {
        seen.add(id);
        result.push(id);
      }
    }
  }

  return result;
}

/**
 * Builds a shareable family gallery link encoding connected folder IDs in the URL.
 */
export function buildShareableFolderUrl(
  origin: string,
  pathname: string,
  folderIds: string[],
): string {
  const cleanIds = Array.from(new Set(folderIds.map((id) => id.trim()).filter(Boolean)));
  const base = `${origin}${pathname}`;
  if (cleanIds.length === 0) return base;
  return `${base}?folder=${encodeURIComponent(cleanIds.join(','))}`;
}

/**
 * Deduplicates connected folder bookmarks while preserving first-seen order and custom labels.
 */
export function dedupeConnectedFolders(folders: ConnectedFolder[]): ConnectedFolder[] {
  const seen = new Map<string, ConnectedFolder>();
  for (const folder of folders) {
    const id = folder.id.trim();
    if (!id) continue;
    const existing = seen.get(id);
    if (!existing) {
      seen.set(id, {
        id,
        label: folder.label.trim() || 'Shared Folder',
        addedAt: folder.addedAt,
        ...(folder.resourceKey ? { resourceKey: folder.resourceKey } : {}),
      });
    } else if (!existing.resourceKey && folder.resourceKey) {
      seen.set(id, { ...existing, resourceKey: folder.resourceKey });
    }
  }
  return Array.from(seen.values());
}

const PHOTO_EXT_REGEX = /\.(jpe?g|png|webp|gif|heic|heif|avif|bmp|tiff?|dng|raw)$/i;
const VIDEO_EXT_REGEX = /\.(mp4|mov|m4v|webm|mkv|avi|3gp|wmv|flv)$/i;
const AUDIO_EXT_REGEX = /\.(mp3|m4a|wav|flac|ogg|aac|opus|wma)$/i;
const DOC_EXT_REGEX = /\.(pdf|docx?|xlsx?|pptx?|txt|md|csv|rtf|epub|json|xml|odt|ods|odp)$/i;

/**
 * Classifies any Google Drive file into a display category.
 * Returns null only for Drive folders and unresolved shortcuts.
 */
export function normalizeMediaKind(mimeType: string, fileName?: string): MediaKind | null {
  const lower = (mimeType || '').toLowerCase();
  if (
    lower === 'application/vnd.google-apps.folder' ||
    lower === 'application/vnd.google-apps.shortcut'
  ) {
    return null;
  }

  if (lower.startsWith('image/')) return 'photo';
  if (lower.startsWith('video/')) return 'video';
  if (lower.startsWith('audio/')) return 'audio';

  if (
    lower === 'application/pdf' ||
    lower.startsWith('text/') ||
    lower.includes('document') ||
    lower.includes('spreadsheet') ||
    lower.includes('presentation') ||
    lower.includes('msword') ||
    lower.includes('ms-excel') ||
    lower.includes('ms-powerpoint') ||
    lower.includes('rtf') ||
    lower.includes('epub') ||
    lower === 'application/json' ||
    lower === 'application/vnd.google-apps.form' ||
    lower === 'application/vnd.google-apps.drawing'
  ) {
    return 'document';
  }

  if (fileName) {
    if (PHOTO_EXT_REGEX.test(fileName)) return 'photo';
    if (VIDEO_EXT_REGEX.test(fileName)) return 'video';
    if (AUDIO_EXT_REGEX.test(fileName)) return 'audio';
    if (DOC_EXT_REGEX.test(fileName)) return 'document';
  }

  return 'other';
}

/**
 * Derives a short human-friendly badge label for any Drive file type.
 */
export function getFileTypeLabel(mimeType: string, fileName: string, kind: MediaKind): string {
  const lower = (mimeType || '').toLowerCase();
  if (lower === 'application/pdf') return 'PDF';
  if (lower === 'application/vnd.google-apps.document') return 'Doc';
  if (lower === 'application/vnd.google-apps.spreadsheet') return 'Sheet';
  if (lower === 'application/vnd.google-apps.presentation') return 'Slides';
  if (lower === 'application/vnd.google-apps.form') return 'Form';
  if (lower === 'application/vnd.google-apps.drawing') return 'Drawing';
  if (lower.includes('zip') || lower.includes('compressed') || lower.includes('archive')) return 'Archive';

  const extMatch = fileName.match(/\.([a-zA-Z0-9]{1,5})$/);
  if (extMatch?.[1]) {
    return extMatch[1].toUpperCase();
  }

  if (kind === 'photo') return 'Photo';
  if (kind === 'video') return 'Video';
  if (kind === 'audio') return 'Audio';
  if (kind === 'document') return 'Doc';
  return 'File';
}

/**
 * Requests a higher- or lower-resolution thumbnail by adjusting Google's `=sNNN` suffix.
 */
export function resizeDriveThumbnailUrl(
  thumbnailLink: string | undefined,
  size: number,
): string | null {
  if (!thumbnailLink) return null;
  const safeSize = Math.max(160, Math.min(2400, Math.round(size)));
  if (/=s\d+(-[a-z]+)?$/i.test(thumbnailLink)) {
    return thumbnailLink.replace(/=s\d+(-[a-z]+)?$/i, `=s${safeSize}`);
  }
  if (/=w\d+-h\d+/i.test(thumbnailLink)) {
    return thumbnailLink.replace(/=w\d+-h\d+/i, `=s${safeSize}`);
  }
  return thumbnailLink;
}

/**
 * Resolves the family member name and album label from folder nesting depth.
 */
export function resolveHierarchyContext(
  relativeFolderNames: string[],
  ownerName: string,
  rootLabel: string,
): { memberName: string; albumName: string } {
  const cleanOwner = ownerName.trim() || 'Family Member';
  const cleanRoot = rootLabel.trim() || 'Family Archive';
  const cleanedPath = relativeFolderNames.map((part) => part.trim()).filter(Boolean);

  if (cleanedPath.length === 0) {
    return { memberName: cleanOwner, albumName: cleanRoot };
  }
  if (cleanedPath.length === 1) {
    return { memberName: cleanOwner, albumName: cleanedPath[0] };
  }
  return {
    memberName: cleanedPath[0],
    albumName: cleanedPath.slice(1).join(' / '),
  };
}

/**
 * Parses EXIF timestamp format ("YYYY:MM:DD HH:MM:SS") into an ISO string when valid.
 */
export function parseExifTimestamp(raw: string | undefined): string | null {
  if (!raw) return null;
  const match = raw.match(/^(\d{4}):(\d{2}):(\d{2})\s+(\d{2}):(\d{2}):(\d{2})/);
  if (match) {
    const [, y, m, d, hh, mm, ss] = match;
    const candidate = new Date(`${y}-${m}-${d}T${hh}:${mm}:${ss}`);
    if (!Number.isNaN(candidate.getTime())) {
      return candidate.toISOString();
    }
  }
  const direct = new Date(raw);
  if (!Number.isNaN(direct.getTime())) {
    return direct.toISOString();
  }
  return null;
}

/**
 * Normalizes a raw Google Drive v3 file object into a unified MediaItem.
 */
export function normalizeDriveFile(
  file: DriveFileRaw,
  context: {
    rootFolderId: string;
    rootFolderLabel: string;
    albumId: string;
    relativeFolderNames: string[];
  },
): MediaItem | null {
  const kind = normalizeMediaKind(file.mimeType, file.name);
  if (!kind) return null;

  const owner = file.owners?.[0];
  const ownerName = owner?.displayName?.trim() || owner?.emailAddress?.split('@')[0] || 'Family Member';
  const { memberName, albumName } = resolveHierarchyContext(
    context.relativeFolderNames,
    ownerName,
    context.rootFolderLabel,
  );

  const createdAt = file.createdTime || file.modifiedTime || new Date(0).toISOString();
  const capturedAt = parseExifTimestamp(file.imageMediaMetadata?.time) || createdAt;
  const imgMeta = file.imageMediaMetadata;
  const vidMeta = file.videoMediaMetadata;

  const cameraParts = [imgMeta?.cameraMake?.trim(), imgMeta?.cameraModel?.trim()].filter(Boolean);
  const cameraLabel = cameraParts.length > 0 ? cameraParts.join(' ') : undefined;

  const exifBits: string[] = [];
  if (imgMeta?.focalLength) exifBits.push(`${Math.round(imgMeta.focalLength)}mm`);
  if (imgMeta?.aperture) exifBits.push(`f/${imgMeta.aperture}`);
  if (imgMeta?.exposureTime) {
    const shutter =
      imgMeta.exposureTime < 1
        ? `1/${Math.round(1 / imgMeta.exposureTime)}s`
        : `${imgMeta.exposureTime}s`;
    exifBits.push(shutter);
  }
  if (imgMeta?.isoSpeed) exifBits.push(`ISO ${imgMeta.isoSpeed}`);

  const parsedSize = file.size ? Number(file.size) : undefined;
  const parsedDuration = vidMeta?.durationMillis ? Number(vidMeta.durationMillis) : undefined;

  return {
    id: file.id,
    name: file.name,
    mimeType: file.mimeType,
    kind,
    fileTypeLabel: getFileTypeLabel(file.mimeType, file.name, kind),
    createdAt,
    capturedAt,
    memberName,
    ownerEmail: owner?.emailAddress,
    albumId: context.albumId,
    albumName,
    rootFolderId: context.rootFolderId,
    rootFolderLabel: context.rootFolderLabel,
    thumbnailLink: file.thumbnailLink,
    webViewLink: file.webViewLink,
    webContentLink: file.webContentLink,
    sizeBytes: parsedSize && Number.isFinite(parsedSize) ? parsedSize : undefined,
    width: imgMeta?.width ?? vidMeta?.width,
    height: imgMeta?.height ?? vidMeta?.height,
    durationMillis: parsedDuration && Number.isFinite(parsedDuration) ? parsedDuration : undefined,
    cameraLabel,
    exifSummary: exifBits.length > 0 ? exifBits.join(' · ') : undefined,
  };
}

/**
 * Formats an ISO timestamp into a concise gallery date string (e.g., "14 Nov 2026").
 */
export function formatMediaDate(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime()) || date.getUTCFullYear() <= 1970) {
    return 'Unknown date';
  }
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(date);
}

/**
 * Formats byte count into readable MB/KB/GB string.
 */
export function formatFileSize(bytes: number | undefined): string {
  if (!bytes || bytes <= 0) return '—';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

/**
 * Formats video duration in milliseconds to M:SS.
 */
export function formatVideoDuration(ms: number | undefined): string | null {
  if (!ms || ms <= 0) return null;
  const totalSec = Math.floor(ms / 1000);
  const mins = Math.floor(totalSec / 60);
  const secs = totalSec % 60;
  return `${mins}:${secs.toString().padStart(2, '0')}`;
}

/**
 * Returns the 4-digit year string for a media item, if known.
 */
export function extractYear(iso: string): string | null {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  const year = date.getUTCFullYear();
  if (year <= 1970) return null;
  return String(year);
}

/**
 * Filters and sorts Drive items instantaneously in memory.
 */
export function filterAndSortMedia(items: MediaItem[], filters: GalleryFilters): MediaItem[] {
  const normalizedQuery = filters.query.trim().toLowerCase();

  const filtered = items.filter((item) => {
    if (filters.member !== 'all' && item.memberName !== filters.member) return false;
    if (filters.albumId !== 'all' && item.albumId !== filters.albumId) return false;

    if (filters.mediaType === 'media') {
      if (item.kind !== 'photo' && item.kind !== 'video') return false;
    } else if (filters.mediaType !== 'all' && item.kind !== filters.mediaType) {
      return false;
    }

    if (filters.year !== 'all' && extractYear(item.capturedAt) !== filters.year) return false;

    if (normalizedQuery) {
      const haystack = `${item.name} ${item.memberName} ${item.albumName} ${item.rootFolderLabel} ${item.fileTypeLabel}`.toLowerCase();
      if (!haystack.includes(normalizedQuery)) return false;
    }

    return true;
  });

  const sorted = [...filtered];
  sorted.sort((a, b) => {
    if (filters.sortBy === 'name') {
      return a.name.localeCompare(b.name, undefined, { numeric: true, sensitivity: 'base' });
    }
    const ta = new Date(a.capturedAt).getTime() || 0;
    const tb = new Date(b.capturedAt).getTime() || 0;
    return filters.sortBy === 'oldest' ? ta - tb : tb - ta;
  });

  return sorted;
}

/**
 * Returns sorted unique capture years descending.
 */
export function extractAvailableYears(items: MediaItem[]): string[] {
  const years = new Set<string>();
  for (const item of items) {
    const year = extractYear(item.capturedAt);
    if (year) years.add(year);
  }
  return Array.from(years).sort((a, b) => Number(b) - Number(a));
}

/**
 * Builds derived Folder/Album summaries sorted by most recent date.
 */
export function buildAlbumSummaries(items: MediaItem[]): AlbumSummary[] {
  const groups = new Map<
    string,
    {
      name: string;
      rootFolderLabel: string;
      items: MediaItem[];
      contributors: Set<string>;
      photoCount: number;
      videoCount: number;
      otherCount: number;
    }
  >();

  for (const item of items) {
    let group = groups.get(item.albumId);
    if (!group) {
      group = {
        name: item.albumName,
        rootFolderLabel: item.rootFolderLabel,
        items: [],
        contributors: new Set(),
        photoCount: 0,
        videoCount: 0,
        otherCount: 0,
      };
      groups.set(item.albumId, group);
    }
    group.items.push(item);
    group.contributors.add(item.memberName);
    if (item.kind === 'photo') group.photoCount += 1;
    else if (item.kind === 'video') group.videoCount += 1;
    else group.otherCount += 1;
  }

  const summaries: AlbumSummary[] = [];
  for (const [id, group] of groups.entries()) {
    const ordered = [...group.items].sort(
      (a, b) => (new Date(b.capturedAt).getTime() || 0) - (new Date(a.capturedAt).getTime() || 0),
    );
    const coverItem =
      ordered.find((it) => it.kind === 'photo' && it.thumbnailLink) ??
      ordered.find((it) => Boolean(it.thumbnailLink)) ??
      ordered[0];
    summaries.push({
      id,
      name: group.name,
      count: ordered.length,
      photoCount: group.photoCount,
      videoCount: group.videoCount,
      otherCount: group.otherCount,
      latestDate: ordered[0].capturedAt,
      earliestDate: ordered[ordered.length - 1].capturedAt,
      contributors: Array.from(group.contributors).sort((a, b) => a.localeCompare(b)),
      coverItem,
      rootFolderLabel: group.rootFolderLabel,
    });
  }

  summaries.sort(
    (a, b) => (new Date(b.latestDate).getTime() || 0) - (new Date(a.latestDate).getTime() || 0),
  );
  return summaries;
}

/**
 * Builds derived Family Member summaries sorted by contribution count then name.
 */
export function buildMemberSummaries(items: MediaItem[]): MemberSummary[] {
  const groups = new Map<
    string,
    {
      items: MediaItem[];
      albums: Set<string>;
      photoCount: number;
      videoCount: number;
      otherCount: number;
    }
  >();

  for (const item of items) {
    let group = groups.get(item.memberName);
    if (!group) {
      group = { items: [], albums: new Set(), photoCount: 0, videoCount: 0, otherCount: 0 };
      groups.set(item.memberName, group);
    }
    group.items.push(item);
    group.albums.add(item.albumName);
    if (item.kind === 'photo') group.photoCount += 1;
    else if (item.kind === 'video') group.videoCount += 1;
    else group.otherCount += 1;
  }

  const summaries: MemberSummary[] = [];
  for (const [name, group] of groups.entries()) {
    const ordered = [...group.items].sort(
      (a, b) => (new Date(b.capturedAt).getTime() || 0) - (new Date(a.capturedAt).getTime() || 0),
    );
    const coverItem = ordered.find((it) => it.kind === 'photo' && it.thumbnailLink) ?? ordered[0];
    summaries.push({
      name,
      count: ordered.length,
      photoCount: group.photoCount,
      videoCount: group.videoCount,
      otherCount: group.otherCount,
      latestDate: ordered[0].capturedAt,
      albums: Array.from(group.albums).sort((a, b) => a.localeCompare(b)),
      coverItem,
    });
  }

  summaries.sort((a, b) => b.count - a.count || a.name.localeCompare(b.name));
  return summaries;
}

/**
 * Returns a clean monogram (1-2 letters) for family member cards.
 */
export function getMemberInitials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'F';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}
