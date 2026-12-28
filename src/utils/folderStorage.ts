import type { ConnectedFolder, SortOrder } from '../types/gallery';
import { dedupeConnectedFolders } from './galleryLogic';

const FOLDERS_KEY = 'kinsfolk_connected_folders_v1';
const SORT_KEY = 'kinsfolk_sort_order_v1';

/**
 * Reads non-sensitive connected Google Drive folder bookmarks from localStorage.
 * Never stores access tokens or credentials.
 */
export function loadSavedFolders(): ConnectedFolder[] {
  try {
    const raw = window.localStorage.getItem(FOLDERS_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return dedupeConnectedFolders(
      parsed.filter(
        (entry): entry is ConnectedFolder =>
          typeof entry?.id === 'string' &&
          typeof entry?.label === 'string' &&
          typeof entry?.addedAt === 'string' &&
          (entry?.resourceKey === undefined || typeof entry?.resourceKey === 'string'),
      ),
    );
  } catch {
    return [];
  }
}

export function saveFolders(folders: ConnectedFolder[]): void {
  try {
    window.localStorage.setItem(FOLDERS_KEY, JSON.stringify(dedupeConnectedFolders(folders)));
  } catch {
    // Ignore storage quota or private-mode failures
  }
}

export function loadSortPreference(): SortOrder {
  try {
    const raw = window.localStorage.getItem(SORT_KEY);
    if (raw === 'newest' || raw === 'oldest' || raw === 'name') return raw;
  } catch {
    // Ignore storage errors
  }
  return 'newest';
}

export function saveSortPreference(sortBy: SortOrder): void {
  try {
    window.localStorage.setItem(SORT_KEY, sortBy);
  } catch {
    // Ignore storage errors
  }
}
