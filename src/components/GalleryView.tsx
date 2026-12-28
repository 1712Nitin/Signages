import { Play, RefreshCw, Search, X } from 'lucide-react';
import type {
  AlbumSummary,
  FolderDiagnostic,
  GalleryFilters,
  IndexProgress,
  MediaFilter,
  MediaItem,
  MemberSummary,
  SortOrder,
} from '../types/gallery';
import { formatMediaDate, formatVideoDuration } from '../utils/galleryLogic';
import { DriveImage } from './DriveImage';
import { InfoTip } from './InfoTip';

interface GalleryViewProps {
  items: MediaItem[];
  filteredItems: MediaItem[];
  members: MemberSummary[];
  albums: AlbumSummary[];
  years: string[];
  filters: GalleryFilters;
  onUpdateFilters: (patch: Partial<GalleryFilters>) => void;
  onResetFilters: () => void;
  onSelectItem: (item: MediaItem) => void;
  onRefresh: () => void;
  onOpenFolders: () => void;
  connectedFolderNames: string[];
  folderDiagnostics?: FolderDiagnostic[];
  lastSyncStats: { foldersScanned: number } | null;
  isIndexing: boolean;
  progress: IndexProgress | null;
  warnings: string[];
  accessToken: string;
  onAuthExpired: () => void;
}

const TYPE_OPTIONS: Array<{ value: MediaFilter; label: string }> = [
  { value: 'all', label: 'All' },
  { value: 'media', label: 'Media' },
  { value: 'photo', label: 'Photos' },
  { value: 'video', label: 'Videos' },
  { value: 'document', label: 'Docs' },
  { value: 'audio', label: 'Audio' },
  { value: 'other', label: 'Other' },
];

export function GalleryView({
  items,
  filteredItems,
  members,
  albums,
  years,
  filters,
  onUpdateFilters,
  onResetFilters,
  onSelectItem,
  onRefresh,
  onOpenFolders,
  connectedFolderNames,
  folderDiagnostics = [],
  lastSyncStats,
  isIndexing,
  progress,
  warnings,
  accessToken,
  onAuthExpired,
}: GalleryViewProps) {
  const hasActiveFilters =
    filters.member !== 'all' ||
    filters.albumId !== 'all' ||
    filters.mediaType !== 'all' ||
    filters.year !== 'all' ||
    filters.query.trim().length > 0;

  return (
    <div className="flex flex-col">
      {/* Sticky native app toolbar */}
      <div className="sticky top-0 z-20 border-b border-[#27272A]/80 bg-[#050505]/95 px-4 py-3 backdrop-blur-md sm:px-6">
        {/* Top row: Search + quick actions */}
        <div className="flex items-center gap-2">
          <div className="relative flex-1">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#71717A]"
              aria-hidden="true"
            />
            <input
              type="search"
              value={filters.query}
              onChange={(e) => onUpdateFilters({ query: e.target.value })}
              placeholder="Search files, folders, members…"
              aria-label="Search files"
              className="h-10 w-full rounded-xl border border-[#27272A] bg-[#111113] pl-9 pr-3 text-sm text-[#F4F4F5] placeholder:text-[#71717A] focus:border-[#F2B705] focus:outline-none"
            />
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              onClick={onResetFilters}
              aria-label="Clear filters"
              className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#27272A] bg-[#111113] text-[#A1A1AA] transition-colors hover:text-[#F4F4F5] cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>
          )}

          <button
            type="button"
            onClick={onRefresh}
            disabled={isIndexing}
            aria-label="Refresh from Google Drive"
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#27272A] bg-[#111113] text-[#F4F4F5] transition-colors hover:border-[#F2B705]/60 hover:text-[#F2B705] disabled:opacity-60 cursor-pointer"
          >
            <RefreshCw className={`h-4 w-4 ${isIndexing ? 'animate-spin' : ''}`} />
          </button>
        </div>

        {/* File type segmented bar (scrolls cleanly on mobile) */}
        <div className="mt-3 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between">
          <div
            role="group"
            aria-label="Filter by file type"
            className="flex items-center gap-1 overflow-x-auto pb-0.5 sm:pb-0"
          >
            {TYPE_OPTIONS.map((opt) => {
              const active = filters.mediaType === opt.value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  onClick={() => onUpdateFilters({ mediaType: opt.value })}
                  className={`h-8 shrink-0 rounded-lg px-3 text-xs font-medium whitespace-nowrap transition-colors cursor-pointer ${
                    active
                      ? 'bg-[#F2B705] text-[#050505]'
                      : 'bg-[#111113] text-[#A1A1AA] hover:bg-[#18181B] hover:text-[#F4F4F5]'
                  }`}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>

          {/* Secondary selects */}
          <div className="flex items-center gap-2 overflow-x-auto pb-0.5 sm:pb-0">
            <label className="shrink-0">
              <span className="sr-only">Filter by family member</span>
              <select
                value={filters.member}
                onChange={(e) => onUpdateFilters({ member: e.target.value })}
                className="h-8 rounded-lg border border-[#27272A] bg-[#111113] px-2.5 text-xs font-medium text-[#F4F4F5] focus:border-[#F2B705] focus:outline-none cursor-pointer"
              >
                <option value="all">All members</option>
                {members.map((m) => (
                  <option key={m.name} value={m.name}>
                    {m.name} ({m.count})
                  </option>
                ))}
              </select>
            </label>

            <label className="shrink-0">
              <span className="sr-only">Filter by folder</span>
              <select
                value={filters.albumId}
                onChange={(e) => onUpdateFilters({ albumId: e.target.value })}
                className="h-8 max-w-[160px] rounded-lg border border-[#27272A] bg-[#111113] px-2.5 text-xs font-medium text-[#F4F4F5] focus:border-[#F2B705] focus:outline-none cursor-pointer"
              >
                <option value="all">All folders</option>
                {albums.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name} ({a.count})
                  </option>
                ))}
              </select>
            </label>

            {years.length > 1 && (
              <label className="shrink-0">
                <span className="sr-only">Filter by year</span>
                <select
                  value={filters.year}
                  onChange={(e) => onUpdateFilters({ year: e.target.value })}
                  className="h-8 rounded-lg border border-[#27272A] bg-[#111113] px-2.5 text-xs font-medium text-[#F4F4F5] focus:border-[#F2B705] focus:outline-none cursor-pointer"
                >
                  <option value="all">Year</option>
                  {years.map((y) => (
                    <option key={y} value={y}>
                      {y}
                    </option>
                  ))}
                </select>
              </label>
            )}

            <label className="shrink-0">
              <span className="sr-only">Sort order</span>
              <select
                value={filters.sortBy}
                onChange={(e) => onUpdateFilters({ sortBy: e.target.value as SortOrder })}
                className="h-8 rounded-lg border border-[#27272A] bg-[#111113] px-2.5 text-xs font-medium text-[#F4F4F5] focus:border-[#F2B705] focus:outline-none cursor-pointer"
              >
                <option value="newest">Newest</option>
                <option value="oldest">Oldest</option>
                <option value="name">A–Z</option>
              </select>
            </label>
          </div>
        </div>
      </div>

      {/* Main grid region */}
      <div className="px-4 py-4 sm:px-6">
        <div className="mb-3 flex items-center gap-2 font-mono text-xs text-[#A1A1AA] tabular-nums">
          <span>
            {isIndexing && progress
              ? `Syncing… ${progress.itemsFound} found`
              : `${filteredItems.length} ${filteredItems.length === 1 ? 'file' : 'files'}`}
          </span>
          <InfoTip
            align="left"
            label="About this view"
            text={`${items.length} total across ${members.length} members and ${albums.length} folders. Supports photos, videos, PDFs, Docs, audio, and archives. Tap any tile to preview.`}
          />
        </div>

        {warnings.length > 0 && (
          <div className="mb-4 rounded-xl border border-amber-500/30 bg-amber-950/20 px-4 py-2.5 text-xs text-amber-200 space-y-1">
            {warnings.map((warning) => (
              <p key={warning}>{warning}</p>
            ))}
          </div>
        )}

        {isIndexing && items.length === 0 ? (
          <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
            {Array.from({ length: 12 }).map((_, idx) => (
              <div key={idx} className="aspect-[4/3] animate-pulse rounded-xl bg-[#111113]" />
            ))}
          </div>
        ) : filteredItems.length === 0 ? (
          <div className="flex flex-col items-center justify-center rounded-2xl border border-[#27272A] bg-[#0B0B0D] px-6 py-20 text-center">
            <div className="flex items-center gap-2">
              <h2 className="font-display text-2xl font-medium text-[#F4F4F5]">
                {items.length === 0 ? 'No files found' : 'No matches'}
              </h2>
              {items.length === 0 && (
                <InfoTip
                  label="Troubleshooting empty folders"
                  text="Make sure each connected folder contains files and is shared with the Google account you signed in with."
                />
              )}
            </div>
            {items.length === 0 && (folderDiagnostics.length > 0 || connectedFolderNames.length > 0) && (
              <p className="mt-2 max-w-[48ch] text-xs text-[#71717A]">
                Scanned:{' '}
                {folderDiagnostics.length > 0
                  ? folderDiagnostics
                      .map((d) => `${d.name} (${d.error ? 'error' : d.fileCount})`)
                      .join(', ')
                  : connectedFolderNames.join(', ')}
                {lastSyncStats
                  ? ` · ${lastSyncStats.foldersScanned} ${lastSyncStats.foldersScanned === 1 ? 'folder' : 'folders'} checked`
                  : ''}
              </p>
            )}
            <div className="mt-6 flex flex-wrap items-center justify-center gap-3">
              {hasActiveFilters ? (
                <button
                  type="button"
                  onClick={onResetFilters}
                  className="rounded-lg bg-[#F2B705] px-4 py-2 text-xs font-semibold text-[#050505] hover:bg-[#FACC15] cursor-pointer"
                >
                  Clear filters
                </button>
              ) : (
                <>
                  <button
                    type="button"
                    onClick={onRefresh}
                    className="rounded-lg bg-[#F2B705] px-4 py-2 text-xs font-semibold text-[#050505] hover:bg-[#FACC15] cursor-pointer"
                  >
                    Refresh
                  </button>
                  <button
                    type="button"
                    onClick={onOpenFolders}
                    className="rounded-lg border border-[#27272A] bg-[#111113] px-4 py-2 text-xs font-medium text-[#F4F4F5] hover:border-[#F2B705]/60 cursor-pointer"
                  >
                    Folders
                  </button>
                </>
              )}
            </div>
          </div>
        ) : (
          <div
            data-testid="media-grid"
            className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5"
          >
            {filteredItems.map((item, idx) => {
              const duration = formatVideoDuration(item.durationMillis);
              const showTypeTag = item.kind !== 'photo';
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onSelectItem(item)}
                  className="group relative aspect-[4/3] w-full overflow-hidden rounded-xl border border-[#27272A]/60 bg-[#111113] text-left transition-colors hover:border-[#F2B705]/50 focus-visible:outline-2 focus-visible:outline-[#F2B705] cursor-pointer"
                >
                  <div className="h-full w-full transition-transform duration-300 ease-out group-hover:scale-[1.03]">
                    <DriveImage
                      item={item}
                      accessToken={accessToken}
                      size={640}
                      eager={idx < 10}
                      onAuthExpired={onAuthExpired}
                    />
                  </div>

                  {showTypeTag && (
                    <span className="absolute right-2 top-2 inline-flex items-center gap-1 rounded-md bg-black/80 px-1.5 py-0.5 font-mono text-[10px] font-medium text-[#F4F4F5] backdrop-blur-sm">
                      {item.kind === 'video' && (
                        <Play className="h-2.5 w-2.5 fill-current" aria-hidden="true" />
                      )}
                      {item.kind === 'video' ? (duration ?? 'Video') : item.fileTypeLabel}
                    </span>
                  )}

                  <div className="pointer-events-none absolute inset-x-0 bottom-0 flex flex-col justify-end bg-gradient-to-t from-black/90 via-black/45 to-transparent p-2.5 opacity-0 transition-opacity duration-200 group-hover:opacity-100 group-focus-visible:opacity-100">
                    <p className="truncate text-xs font-medium text-[#F4F4F5]">{item.name}</p>
                    <p className="mt-0.5 truncate text-[11px] text-[#D4D4D8]">
                      {item.memberName} · {formatMediaDate(item.capturedAt)}
                    </p>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
