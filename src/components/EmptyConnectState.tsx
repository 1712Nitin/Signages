import { Loader2 } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { parseDriveFolderId } from '../utils/galleryLogic';
import { InfoTip } from './InfoTip';

interface EmptyConnectStateProps {
  userEmail: string | null;
  onQuickAddFolder: (folderId: string) => Promise<void>;
  onOpenFolderManager: () => void;
  onOpenGuide: () => void;
}

export function EmptyConnectState({
  userEmail,
  onQuickAddFolder,
  onOpenFolderManager,
  onOpenGuide,
}: EmptyConnectStateProps) {
  const [input, setInput] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    const parsedId = parseDriveFolderId(input);
    if (!parsedId) {
      setError('Paste a valid Google Drive folder link or ID.');
      return;
    }
    setSubmitting(true);
    try {
      await onQuickAddFolder(parsedId);
      setInput('');
    } catch (err) {
      setError((err as Error).message || 'Could not access that folder.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="mx-auto flex min-h-full max-w-md flex-col justify-center px-6 py-16 text-center">
      {userEmail && <p className="font-mono text-xs text-[#71717A]">{userEmail}</p>}
      <h1 className="mt-2 font-display text-4xl font-medium text-[#F4F4F5]">
        Connect a folder
      </h1>
      <p className="mt-3 text-sm text-[#A1A1AA]">
        Paste a shared Google Drive folder{' '}
        <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
          <span>link.</span>
          <InfoTip
            label="How storage works"
            align="right"
            text="Each family member keeps files in their own Drive (free 15 GB each) and shares their folder link. Connect multiple folders anytime."
          />
        </span>
      </p>

      <form onSubmit={handleSubmit} className="mt-7 flex flex-col gap-3 sm:flex-row">
        <label htmlFor="quick-folder-input" className="sr-only">
          Google Drive folder link or ID
        </label>
        <input
          id="quick-folder-input"
          type="text"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="Paste Drive folder link…"
          className="h-11 flex-1 rounded-xl border border-[#27272A] bg-[#111113] px-4 text-sm text-[#F4F4F5] placeholder:text-[#71717A] focus:border-[#F2B705] focus:outline-none"
        />
        <button
          type="submit"
          disabled={submitting}
          className="inline-flex h-11 items-center justify-center gap-2 rounded-xl bg-[#F2B705] px-5 text-sm font-semibold text-[#050505] transition-colors hover:bg-[#FACC15] disabled:opacity-60 whitespace-nowrap cursor-pointer"
        >
          {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
          Connect
        </button>
      </form>

      {error && (
        <p role="alert" className="mt-3 text-left text-xs text-red-300">
          {error}
        </p>
      )}

      <div className="mt-7 flex items-center justify-center gap-6 text-xs font-medium text-[#A1A1AA]">
        <button
          type="button"
          onClick={onOpenFolderManager}
          className="underline decoration-[#3F3F46] underline-offset-4 hover:text-[#F2B705] hover:decoration-[#F2B705] cursor-pointer"
        >
          Browse Drive
        </button>
        <button
          type="button"
          onClick={onOpenGuide}
          className="underline decoration-[#3F3F46] underline-offset-4 hover:text-[#F4F4F5] cursor-pointer"
        >
          Setup guide
        </button>
      </div>
    </section>
  );
}
