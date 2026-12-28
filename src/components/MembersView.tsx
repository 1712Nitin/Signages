import type { MemberSummary } from '../types/gallery';
import { getMemberInitials } from '../utils/galleryLogic';
import { InfoTip } from './InfoTip';

interface MembersViewProps {
  members: MemberSummary[];
  onSelectMember: (memberName: string) => void;
}

export function MembersView({ members, onSelectMember }: MembersViewProps) {
  return (
    <div className="px-4 py-5 sm:px-6">
      <div className="flex items-center gap-2.5 border-b border-[#27272A]/80 pb-4">
        <h1 className="font-display text-3xl font-medium tracking-tight text-[#F4F4F5]">
          Members
        </h1>
        <InfoTip
          align="left"
          label="About members"
          text="Detected automatically from top-level member folders or each file's Google Drive owner. Tap a member to filter files."
        />
      </div>

      {members.length === 0 ? (
        <div className="mt-6 rounded-2xl border border-[#27272A] bg-[#0B0B0D] px-6 py-20 text-center">
          <p className="font-display text-2xl font-medium text-[#F4F4F5]">No members yet</p>
        </div>
      ) : (
        <div className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {members.map((member) => (
            <button
              key={member.name}
              type="button"
              onClick={() => onSelectMember(member.name)}
              className="group flex items-center gap-4 rounded-2xl border border-[#27272A]/80 bg-[#0B0B0D] p-4 text-left transition-colors hover:border-[#F2B705]/50 cursor-pointer"
            >
              <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border border-[#27272A] bg-[#18181B] font-display text-lg font-medium text-[#F2B705]">
                {getMemberInitials(member.name)}
              </div>

              <div className="min-w-0">
                <h2 className="truncate font-display text-xl font-medium text-[#F4F4F5] transition-colors group-hover:text-[#F2B705]">
                  {member.name}
                </h2>
                <p className="mt-0.5 font-mono text-[11px] text-[#A1A1AA] tabular-nums">
                  {member.count} {member.count === 1 ? 'file' : 'files'} · {member.albums.length}{' '}
                  {member.albums.length === 1 ? 'folder' : 'folders'}
                </p>
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
