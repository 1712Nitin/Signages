import { Check, Copy, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { InfoTip } from './InfoTip';

interface SetupGuideDrawerProps {
  open: boolean;
  onClose: () => void;
}

type GuideTab = 'separate-drives' | 'member-album' | 'album-only';

const TEMPLATES: Record<GuideTab, { title: string; tree: string; steps: string[] }> = {
  'separate-drives': {
    title: 'Own Drives',
    tree: `Mom's Drive  → "Mom Photos"
Dad's Drive  → "Dad Photos"
Your Drive   → "My Albums"`,
    steps: [
      'Each person keeps a folder in their own Drive (free 15 GB each).',
      'Share each folder with the family’s Gmail addresses.',
      'Connect all folder links inside Folders.',
    ],
  },
  'member-album': {
    title: 'Member → Album',
    tree: `Family Archive/
├── Mom/Diwali 2026/
├── Dad/Garden/
└── Priya/Graduation/`,
    steps: [
      'Create one shared folder and invite everyone.',
      'Each member adds their name folder and event albums inside.',
      'Paste that one link into Folders.',
    ],
  },
  'album-only': {
    title: 'Album Only',
    tree: `Family Archive/
├── Diwali 2026/
└── Goa Trip/`,
    steps: [
      'Create event folders inside one shared folder.',
      'Everyone drops photos directly into each event.',
      'Uploader names are detected automatically.',
    ],
  },
};

export function SetupGuideDrawer({ open, onClose }: SetupGuideDrawerProps) {
  const [tab, setTab] = useState<GuideTab>('separate-drives');
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const active = TEMPLATES[tab];

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(active.tree);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore clipboard failures
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex justify-end bg-black/75 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="setup-guide-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="flex h-full w-full max-w-md flex-col border-l border-[#27272A] bg-[#0B0B0D]">
        <div className="flex items-center justify-between border-b border-[#27272A] px-6 py-4">
          <div className="flex items-center gap-2">
            <h2 id="setup-guide-title" className="font-display text-2xl font-medium text-[#F4F4F5]">
              Setup Guide
            </h2>
            <InfoTip
              align="left"
              label="Why Google Drive instead of Google Photos?"
              text="Google blocked external websites from automatically reading full Google Photos libraries in 2025. Shared Drive folders stay free, permanent, and work directly in your browser."
            />
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close setup guide"
            className="flex h-9 w-9 items-center justify-center rounded-md border border-[#27272A] text-[#A1A1AA] hover:text-[#F4F4F5] cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-6">
          <div
            role="tablist"
            aria-label="Folder layouts"
            className="grid grid-cols-3 gap-1 rounded-lg bg-[#111113] p-1"
          >
            {(Object.keys(TEMPLATES) as GuideTab[]).map((key) => {
              const selected = tab === key;
              return (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  onClick={() => setTab(key)}
                  className={`rounded-md px-2 py-2 text-xs font-medium whitespace-nowrap transition-colors cursor-pointer ${
                    selected
                      ? 'bg-[#18181B] text-[#F2B705]'
                      : 'text-[#A1A1AA] hover:text-[#F4F4F5]'
                  }`}
                >
                  {TEMPLATES[key].title}
                </button>
              );
            })}
          </div>

          <div className="mt-5 rounded-lg border border-[#27272A] bg-[#050505]">
            <div className="flex items-center justify-between border-b border-[#27272A] px-4 py-2">
              <span className="font-mono text-[11px] text-[#71717A]">Layout</span>
              <button
                type="button"
                onClick={handleCopy}
                className="inline-flex items-center gap-1.5 text-xs font-medium text-[#F4F4F5] hover:text-[#F2B705] cursor-pointer"
              >
                {copied ? <Check className="h-3.5 w-3.5 text-[#F2B705]" /> : <Copy className="h-3.5 w-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
            </div>
            <pre className="overflow-x-auto p-4 font-mono text-xs leading-6 text-[#E4E4E7]">
              {active.tree}
            </pre>
          </div>

          <ol className="mt-6 space-y-3.5">
            {active.steps.map((step, index) => (
              <li key={step} className="flex gap-3 text-sm leading-relaxed text-[#D4D4D8]">
                <span className="font-mono text-xs text-[#F2B705] tabular-nums pt-0.5">
                  0{index + 1}.
                </span>
                <span>{step}</span>
              </li>
            ))}
          </ol>
        </div>

        <div className="border-t border-[#27272A] px-6 py-3.5">
          <button
            type="button"
            onClick={onClose}
            className="w-full rounded-md bg-[#18181B] py-2 text-xs font-medium text-[#F4F4F5] hover:bg-[#27272A] cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
