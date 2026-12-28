import type { AlbumSummary } from '../types/gallery';
import { formatMediaDate } from '../utils/galleryLogic';
import { DriveImage } from './DriveImage';
import { InfoTip } from './InfoTip';

interface AlbumsViewProps {
  albums: AlbumSummary[];
  accessToken: string;
  onSelectAlbum: (albumId: string) => void;
  onAuthExpired: () => void;
}

export function AlbumsView({
  albums,
  accessToken,
  onSelectAlbum,
  onAuthExpired,
}: AlbumsViewProps) {
  return (
    <div className="px-4 py-5 sm:px-6">
      <div className="flex items-center gap-2.5 border-b border-[#27272A]/80 pb-4">
        <h1 className="font-display text-3xl font-medium tracking-tight text-[#F4F4F5]">
          Albums
        </h1>
        <InfoTip
          align="left"
          label="About albums"
          text="Albums mirror the folders inside your connected Google Drives. Tap any folder to view all files inside it."
        />
      </div>

      {albums.length === 0 ? (
        <div className="mt-6 rounded-2xl border border-[#27272A] bg-[#0B0B0D] px-6 py-20 text-center">
          <p className="font-display text-2xl font-medium text-[#F4F4F5]">No folders yet</p>
        </div>
      ) : (
        <div className="mt-6 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {albums.map((album, idx) => (
            <button
              key={album.id}
              type="button"
              onClick={() => onSelectAlbum(album.id)}
              className="group flex flex-col overflow-hidden rounded-2xl border border-[#27272A]/80 bg-[#0B0B0D] text-left transition-colors hover:border-[#F2B705]/50 focus-visible:outline-2 focus-visible:outline-[#F2B705] cursor-pointer"
            >
              <div className="aspect-[16/10] w-full overflow-hidden bg-[#111113]">
                <div className="h-full w-full transition-transform duration-300 ease-out group-hover:scale-[1.03]">
                  <DriveImage
                    item={album.coverItem}
                    accessToken={accessToken}
                    size={720}
                    eager={idx < 8}
                    onAuthExpired={onAuthExpired}
                  />
                </div>
              </div>
              <div className="p-3.5">
                <h2 className="truncate font-display text-xl font-medium text-[#F4F4F5] transition-colors group-hover:text-[#F2B705]">
                  {album.name}
                </h2>
                <p className="mt-0.5 font-mono text-[11px] text-[#A1A1AA] tabular-nums">
                  {album.count} {album.count === 1 ? 'file' : 'files'} · {formatMediaDate(album.latestDate)}
                </p>
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
