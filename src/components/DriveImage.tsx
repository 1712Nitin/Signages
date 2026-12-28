import {
  File,
  FileArchive,
  FileSpreadsheet,
  FileText,
  Film,
  ImageOff,
  Music,
  Presentation,
} from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { DriveAuthError, fetchDriveMediaBlobUrl } from '../services/driveClient';
import type { MediaItem } from '../types/gallery';
import { resizeDriveThumbnailUrl } from '../utils/galleryLogic';

interface DriveImageProps {
  item: MediaItem;
  accessToken: string;
  size?: number;
  className?: string;
  eager?: boolean;
  onAuthExpired?: () => void;
}

function FileTypeFallbackIcon({ item }: { item: MediaItem }) {
  const mime = (item.mimeType || '').toLowerCase();
  const label = item.fileTypeLabel.toUpperCase();

  if (item.kind === 'video') {
    return <Film className="h-7 w-7 text-[#F2B705]/80" aria-hidden="true" />;
  }
  if (item.kind === 'audio') {
    return <Music className="h-7 w-7 text-[#F2B705]/80" aria-hidden="true" />;
  }
  if (mime.includes('spreadsheet') || label === 'SHEET' || label === 'CSV' || label.startsWith('XLS')) {
    return <FileSpreadsheet className="h-7 w-7 text-[#F2B705]/80" aria-hidden="true" />;
  }
  if (mime.includes('presentation') || label === 'SLIDES' || label.startsWith('PPT')) {
    return <Presentation className="h-7 w-7 text-[#F2B705]/80" aria-hidden="true" />;
  }
  if (item.kind === 'document') {
    return <FileText className="h-7 w-7 text-[#F2B705]/80" aria-hidden="true" />;
  }
  if (label === 'ARCHIVE' || label === 'ZIP' || label === 'RAR') {
    return <FileArchive className="h-7 w-7 text-[#A1A1AA]" aria-hidden="true" />;
  }
  if (item.kind === 'photo') {
    return <ImageOff className="h-7 w-7 text-[#A1A1AA]" aria-hidden="true" />;
  }
  return <File className="h-7 w-7 text-[#A1A1AA]" aria-hidden="true" />;
}

export function DriveImage({
  item,
  accessToken,
  size = 640,
  className = 'h-full w-full object-cover',
  eager = false,
  onAuthExpired,
}: DriveImageProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [shouldLoad, setShouldLoad] = useState(eager);
  const [src, setSrc] = useState<string | null>(null);
  const [triedDirectUrl, setTriedDirectUrl] = useState(false);
  const [failed, setFailed] = useState(false);

  const directThumbUrl = resizeDriveThumbnailUrl(item.thumbnailLink, size);
  const canTryPreview = Boolean(directThumbUrl) || item.kind === 'photo';

  useEffect(() => {
    setSrc(null);
    setTriedDirectUrl(false);
    setFailed(!canTryPreview);
  }, [item.id, size, canTryPreview]);

  useEffect(() => {
    if (eager || shouldLoad || !canTryPreview) return;
    const node = containerRef.current;
    if (!node) return;

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) {
          setShouldLoad(true);
          observer.disconnect();
        }
      },
      { rootMargin: '320px' },
    );

    observer.observe(node);
    return () => observer.disconnect();
  }, [eager, shouldLoad, canTryPreview]);

  useEffect(() => {
    if (!shouldLoad || !accessToken || !canTryPreview) return;
    let active = true;
    setFailed(false);

    fetchDriveMediaBlobUrl(accessToken, item, size)
      .then((blobUrl) => {
        if (!active) return;
        if (blobUrl) {
          setSrc(blobUrl);
        } else if (directThumbUrl) {
          setTriedDirectUrl(true);
          setSrc(directThumbUrl);
        } else {
          setFailed(true);
        }
      })
      .catch((err) => {
        if (!active) return;
        if (err instanceof DriveAuthError) {
          onAuthExpired?.();
        } else if (directThumbUrl) {
          setTriedDirectUrl(true);
          setSrc(directThumbUrl);
        } else {
          setFailed(true);
        }
      });

    return () => {
      active = false;
    };
  }, [shouldLoad, accessToken, item, size, directThumbUrl, canTryPreview, onAuthExpired]);

  if (src && !failed) {
    return (
      <img
        src={src}
        alt={item.name}
        referrerPolicy="no-referrer"
        className={className}
        loading={eager ? 'eager' : 'lazy'}
        onError={() => {
          if (!triedDirectUrl && directThumbUrl) {
            setTriedDirectUrl(true);
            setSrc(directThumbUrl);
          } else {
            setFailed(true);
          }
        }}
      />
    );
  }

  return (
    <div
      ref={containerRef}
      className={`flex h-full w-full flex-col items-center justify-center bg-[#111113] p-4 text-center ${
        failed || !canTryPreview ? '' : 'animate-pulse'
      }`}
    >
      {failed || !canTryPreview ? (
        <>
          <FileTypeFallbackIcon item={item} />
          <span className="mt-2 font-mono text-[10px] font-medium tracking-wider text-[#F2B705]">
            {item.fileTypeLabel}
          </span>
          <span className="mt-1 line-clamp-2 max-w-[180px] text-xs leading-snug text-[#D4D4D8]">
            {item.name}
          </span>
        </>
      ) : (
        <span className="sr-only">Loading preview for {item.name}</span>
      )}
    </div>
  );
}
