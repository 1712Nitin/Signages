import {
  ChevronLeft,
  ChevronRight,
  Download,
  ExternalLink,
  Info,
  Pause,
  Play,
  X,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import type { MediaItem } from '../types/gallery';
import { formatFileSize, formatMediaDate, formatVideoDuration } from '../utils/galleryLogic';
import { DriveImage } from './DriveImage';
import { InfoTip } from './InfoTip';

interface LightboxModalProps {
  items: MediaItem[];
  activeIndex: number;
  accessToken: string;
  onClose: () => void;
  onChangeIndex: (nextIndex: number) => void;
  onAuthExpired: () => void;
}

export function LightboxModal({
  items,
  activeIndex,
  accessToken,
  onClose,
  onChangeIndex,
  onAuthExpired,
}: LightboxModalProps) {
  const [showInfo, setShowInfo] = useState(false);
  const [slideshowPlaying, setSlideshowPlaying] = useState(false);

  const item = items[activeIndex];
  const hasMultiple = items.length > 1;

  const goPrev = () => {
    if (!hasMultiple) return;
    onChangeIndex((activeIndex - 1 + items.length) % items.length);
  };

  const goNext = () => {
    if (!hasMultiple) return;
    onChangeIndex((activeIndex + 1) % items.length);
  };

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
      else if (e.key === 'ArrowLeft') goPrev();
      else if (e.key === 'ArrowRight') goNext();
      else if (e.key === ' ') {
        e.preventDefault();
        setSlideshowPlaying((prev) => !prev);
      } else if (e.key.toLowerCase() === 'i') {
        setShowInfo((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  });

  useEffect(() => {
    if (!slideshowPlaying || !hasMultiple || item?.kind !== 'photo') return;
    const timer = window.setInterval(() => {
      onChangeIndex((activeIndex + 1) % items.length);
    }, 4000);
    return () => window.clearInterval(timer);
  }, [slideshowPlaying, hasMultiple, activeIndex, items.length, item?.kind, onChangeIndex]);

  if (!item) return null;

  const duration = formatVideoDuration(item.durationMillis);
  const isPhoto = item.kind === 'photo';

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-[#050505]"
      role="dialog"
      aria-modal="true"
      aria-label={`Viewing ${item.name}`}
    >
      <div className="flex h-14 items-center justify-between gap-4 border-b border-[#27272A]/80 bg-[#09090B] px-4 sm:px-6">
        <div className="flex min-w-0 items-center gap-2.5">
          <div className="min-w-0">
            <p className="truncate text-sm font-medium text-[#F4F4F5]">{item.name}</p>
            <p className="truncate text-[11px] text-[#A1A1AA]">
              {item.fileTypeLabel} · {item.memberName} · {formatMediaDate(item.capturedAt)}
            </p>
          </div>
          <InfoTip
            align="left"
            label="Keyboard shortcuts"
            text="Arrow keys to navigate · Space for slideshow · I for details · Esc to close."
          />
        </div>

        <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
          <span className="hidden font-mono text-xs text-[#A1A1AA] tabular-nums sm:inline mr-1">
            {activeIndex + 1}/{items.length}
          </span>

          {hasMultiple && isPhoto && (
            <button
              type="button"
              onClick={() => setSlideshowPlaying((p) => !p)}
              aria-label={slideshowPlaying ? 'Pause slideshow' : 'Start slideshow'}
              className={`flex h-9 w-9 items-center justify-center rounded-lg border transition-colors cursor-pointer ${
                slideshowPlaying
                  ? 'border-[#F2B705] text-[#F2B705]'
                  : 'border-[#27272A] text-[#F4F4F5] hover:border-[#3F3F46]'
              }`}
            >
              {slideshowPlaying ? <Pause className="h-4 w-4" /> : <Play className="h-4 w-4" />}
            </button>
          )}

          <button
            type="button"
            onClick={() => setShowInfo((p) => !p)}
            aria-label={showInfo ? 'Hide details' : 'Show details'}
            aria-expanded={showInfo}
            className={`flex h-9 w-9 items-center justify-center rounded-lg border transition-colors cursor-pointer ${
              showInfo
                ? 'border-[#F2B705] text-[#F2B705]'
                : 'border-[#27272A] text-[#F4F4F5] hover:border-[#3F3F46]'
            }`}
          >
            <Info className="h-4 w-4" />
          </button>

          {item.webContentLink && (
            <a
              href={item.webContentLink}
              target="_blank"
              rel="noreferrer"
              aria-label="Download"
              className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#27272A] text-[#F4F4F5] hover:border-[#3F3F46]"
            >
              <Download className="h-4 w-4" />
            </a>
          )}

          {item.webViewLink && (
            <a
              href={item.webViewLink}
              target="_blank"
              rel="noreferrer"
              aria-label="Open in Google Drive"
              className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#27272A] text-[#F4F4F5] hover:border-[#F2B705]/60 hover:text-[#F2B705]"
            >
              <ExternalLink className="h-4 w-4" />
            </a>
          )}

          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#27272A] text-[#F4F4F5] hover:border-[#F2B705] hover:text-[#F2B705] cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      </div>

      <div className="relative flex flex-1 overflow-hidden">
        <div className="relative flex flex-1 items-center justify-center p-3 sm:p-6">
          {hasMultiple && (
            <button
              type="button"
              onClick={goPrev}
              aria-label="Previous item"
              className="absolute left-3 z-10 flex h-11 w-11 items-center justify-center rounded-full border border-[#27272A] bg-[#050505]/85 text-[#F4F4F5] backdrop-blur-sm hover:border-[#F2B705] hover:text-[#F2B705] sm:left-6 cursor-pointer"
            >
              <ChevronLeft className="h-5 w-5" />
            </button>
          )}

          <div className="flex h-full w-full items-center justify-center">
            {isPhoto ? (
              <DriveImage
                item={item}
                accessToken={accessToken}
                size={1600}
                eager
                className="max-h-full max-w-full rounded object-contain"
                onAuthExpired={onAuthExpired}
              />
            ) : (
              <iframe
                title={item.name}
                src={`https://drive.google.com/file/d/${encodeURIComponent(item.id)}/preview`}
                className="h-full w-full max-w-5xl rounded-xl border border-[#27272A] bg-[#0B0B0D]"
                allow="autoplay; fullscreen"
                allowFullScreen
              />
            )}
          </div>

          {hasMultiple && (
            <button
              type="button"
              onClick={goNext}
              aria-label="Next item"
              className="absolute right-3 z-10 flex h-11 w-11 items-center justify-center rounded-full border border-[#27272A] bg-[#050505]/85 text-[#F4F4F5] backdrop-blur-sm hover:border-[#F2B705] hover:text-[#F2B705] sm:right-6 cursor-pointer"
            >
              <ChevronRight className="h-5 w-5" />
            </button>
          )}
        </div>

        {showInfo && (
          <aside className="w-72 shrink-0 overflow-y-auto border-l border-[#27272A] bg-[#09090B] p-6">
            <h3 className="font-display text-xl font-medium text-[#F4F4F5]">Details</h3>
            <dl className="mt-5 space-y-4 text-xs">
              <div>
                <dt className="text-[#71717A]">Type</dt>
                <dd className="mt-0.5 font-mono text-sm text-[#F2B705]">{item.fileTypeLabel}</dd>
              </div>
              <div>
                <dt className="text-[#71717A]">Member</dt>
                <dd className="mt-0.5 text-sm text-[#F4F4F5]">{item.memberName}</dd>
              </div>
              <div>
                <dt className="text-[#71717A]">Folder</dt>
                <dd className="mt-0.5 text-sm text-[#F4F4F5]">{item.albumName}</dd>
              </div>
              <div>
                <dt className="text-[#71717A]">Date</dt>
                <dd className="mt-0.5 font-mono text-sm text-[#F4F4F5] tabular-nums">
                  {formatMediaDate(item.capturedAt)}
                </dd>
              </div>
              {item.width && item.height && (
                <div>
                  <dt className="text-[#71717A]">Dimensions</dt>
                  <dd className="mt-0.5 font-mono text-sm text-[#F4F4F5] tabular-nums">
                    {item.width} × {item.height}
                  </dd>
                </div>
              )}
              {duration && (
                <div>
                  <dt className="text-[#71717A]">Duration</dt>
                  <dd className="mt-0.5 font-mono text-sm text-[#F4F4F5] tabular-nums">{duration}</dd>
                </div>
              )}
              <div>
                <dt className="text-[#71717A]">Size</dt>
                <dd className="mt-0.5 font-mono text-sm text-[#F4F4F5] tabular-nums">
                  {formatFileSize(item.sizeBytes)}
                </dd>
              </div>
              {item.cameraLabel && (
                <div>
                  <dt className="text-[#71717A]">Camera</dt>
                  <dd className="mt-0.5 text-sm text-[#F4F4F5]">{item.cameraLabel}</dd>
                </div>
              )}
              {item.exifSummary && (
                <div>
                  <dt className="text-[#71717A]">Exposure</dt>
                  <dd className="mt-0.5 font-mono text-xs text-[#E4E4E7] tabular-nums">
                    {item.exifSummary}
                  </dd>
                </div>
              )}
            </dl>
          </aside>
        )}
      </div>
    </div>
  );
}
