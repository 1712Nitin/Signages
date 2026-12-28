import { Check, Copy, ExternalLink, FolderPlus, Loader2, LogOut, Trash2, X } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { DriveAuthError, listDriveFolderCandidates } from '../services/driveClient';
import type { ConnectedFolder, FolderDiagnostic, SharedFolderCandidate } from '../types/gallery';
import {
  buildShareableFolderUrl,
  formatMediaDate,
  parseDriveFolderRef,
} from '../utils/galleryLogic';
import { InfoTip } from './InfoTip';

interface FolderManagerModalProps {
  open: boolean;
  onClose: () => void;
  accessToken: string;
  userEmail: string | null;
  connectedFolders: ConnectedFolder[];
  folderDiagnostics?: FolderDiagnostic[];
  onAddFolderById: (folderId: string, customLabel?: string, resourceKey?: string) => Promise<void>;
  onRemoveFolder: (folderId: string) => void;
  onSignOut: () => void;
  onAuthExpired: () => void;
}

export function FolderManagerModal({
  open,
  onClose,
  accessToken,
  userEmail,
  connectedFolders,
  folderDiagnostics = [],
  onAddFolderById,
  onRemoveFolder,
  onSignOut,
  onAuthExpired,
}: FolderManagerModalProps) {
  const [urlInput, setUrlInput] = useState('');
  const [adding, setAdding] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [copiedLink, setCopiedLink] = useState(false);

  const [browseMode, setBrowseMode] = useState<'shared' | 'owned'>('shared');
  const [candidates, setCandidates] = useState<SharedFolderCandidate[]>([]);
  const [loadingCandidates, setLoadingCandidates] = useState(false);
  const [candidateError, setCandidateError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  useEffect(() => {
    if (!open || !accessToken) return;
    const controller = new AbortController();
    setLoadingCandidates(true);
    setCandidateError(null);

    listDriveFolderCandidates(accessToken, browseMode, controller.signal)
      .then((list) => setCandidates(list))
      .catch((err) => {
        if ((err as Error)?.name === 'AbortError') return;
        if (err instanceof DriveAuthError) {
          onAuthExpired();
        } else {
          setCandidateError((err as Error).message || 'Could not list folders.');
        }
      })
      .finally(() => setLoadingCandidates(false));

    return () => controller.abort();
  }, [open, accessToken, browseMode, onAuthExpired]);

  if (!open) return null;

  const connectedIds = new Set(connectedFolders.map((f) => f.id));
  const shareUrl = buildShareableFolderUrl(
    window.location.origin,
    window.location.pathname,
    connectedFolders.map((f) => f.id),
  );

  const handleManualAdd = async (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    const ref = parseDriveFolderRef(urlInput);
    if (!ref) {
      setFormError('Enter a valid Google Drive folder URL or ID.');
      return;
    }
    if (connectedIds.has(ref.id)) {
      setFormError('Already connected.');
      return;
    }

    setAdding(true);
    try {
      await onAddFolderById(ref.id, undefined, ref.resourceKey);
      setUrlInput('');
    } catch (err) {
      setFormError((err as Error).message || 'Unable to connect folder.');
    } finally {
      setAdding(false);
    }
  };

  const handleCopyShareUrl = async () => {
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopiedLink(true);
      setTimeout(() => setCopiedLink(false), 1800);
    } catch {
      // Ignore clipboard failures
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="folder-manager-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="flex max-h-[90vh] w-full max-w-xl flex-col overflow-hidden rounded-xl border border-[#27272A] bg-[#0B0B0D]">
        <div className="flex items-center justify-between border-b border-[#27272A] px-6 py-4">
          <div className="flex items-center gap-2">
            <h2 id="folder-manager-title" className="font-display text-2xl font-medium text-[#F4F4F5]">
              Folders
            </h2>
            <InfoTip
              align="left"
              label="About connected folders"
              text="Connect folders from anyone's Google Drive. Each person uses their own free 15 GB storage. Disconnecting here never deletes Drive files."
            />
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close folders"
            className="flex h-9 w-9 items-center justify-center rounded-md border border-[#27272A] text-[#A1A1AA] transition-colors hover:text-[#F4F4F5] cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-5 space-y-6">
          {/* Add link */}
          <section>
            <label htmlFor="folder-url-input" className="sr-only">
              Google Drive folder link or ID
            </label>
            <form onSubmit={handleManualAdd} className="flex flex-col gap-2 sm:flex-row">
              <input
                id="folder-url-input"
                type="text"
                value={urlInput}
                onChange={(e) => setUrlInput(e.target.value)}
                placeholder="Paste Google Drive folder link…"
                className="h-10 flex-1 rounded-md border border-[#27272A] bg-[#111113] px-3.5 text-sm text-[#F4F4F5] placeholder:text-[#71717A] focus:border-[#F2B705] focus:outline-none"
              />
              <button
                type="submit"
                disabled={adding}
                className="inline-flex h-10 items-center justify-center gap-2 rounded-md bg-[#F2B705] px-4 text-sm font-semibold text-[#050505] hover:bg-[#FACC15] disabled:opacity-60 whitespace-nowrap cursor-pointer"
              >
                {adding ? <Loader2 className="h-4 w-4 animate-spin" /> : <FolderPlus className="h-4 w-4" />}
                Add
              </button>
            </form>
            {formError && (
              <p role="alert" className="mt-2 text-xs text-red-300">
                {formError}
              </p>
            )}
          </section>

          {/* Connected list */}
          <section className="border-t border-[#27272A]/80 pt-5">
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-xs font-semibold text-[#A1A1AA]">
                Connected ({connectedFolders.length})
              </h3>
              {connectedFolders.length > 0 && (
                <button
                  type="button"
                  onClick={handleCopyShareUrl}
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-[#F2B705] hover:text-[#FACC15] cursor-pointer"
                >
                  {copiedLink ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
                  {copiedLink ? 'Copied' : 'Copy share link'}
                </button>
              )}
            </div>

            {connectedFolders.length === 0 ? (
              <p className="mt-3 text-xs text-[#71717A]">None yet.</p>
            ) : (
              <ul className="mt-3 divide-y divide-[#27272A]/70 border-y border-[#27272A]/70">
                {connectedFolders.map((folder) => {
                  const diag = folderDiagnostics.find((d) => d.id === folder.id);
                  return (
                    <li key={folder.id} className="flex items-center justify-between gap-4 py-2.5">
                      <div className="min-w-0">
                        <p className="truncate text-sm text-[#F4F4F5]">{folder.label}</p>
                        {diag && (
                          <p
                            className={`truncate text-[11px] ${
                              diag.error ? 'text-amber-300' : 'text-[#71717A]'
                            }`}
                          >
                            {diag.error
                              ? diag.error
                              : `${diag.fileCount} ${diag.fileCount === 1 ? 'file' : 'files'}${
                                  diag.subfolderCount > 0
                                    ? ` · ${diag.subfolderCount} ${diag.subfolderCount === 1 ? 'subfolder' : 'subfolders'}`
                                    : ''
                                }`}
                          </p>
                        )}
                      </div>
                      <div className="flex shrink-0 items-center gap-1">
                        <a
                          href={`https://drive.google.com/drive/folders/${encodeURIComponent(folder.id)}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          aria-label={`Open ${folder.label} in Google Drive to share`}
                          title="Open in Google Drive to share"
                          className="inline-flex h-8 w-8 items-center justify-center rounded-md text-[#A1A1AA] transition-colors hover:bg-[#18181B] hover:text-[#F2B705]"
                        >
                          <ExternalLink className="h-3.5 w-3.5" />
                        </a>
                        <button
                          type="button"
                          onClick={() => onRemoveFolder(folder.id)}
                          aria-label={`Disconnect ${folder.label}`}
                          className="inline-flex h-8 w-8 items-center justify-center rounded-md text-[#A1A1AA] transition-colors hover:bg-[#18181B] hover:text-red-300 cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>

          {/* Pick from Drive */}
          <section className="border-t border-[#27272A]/80 pt-5">
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-1.5">
                <h3 className="text-xs font-semibold text-[#A1A1AA]">Browse Drive</h3>
                <InfoTip
                  align="left"
                  label="About sharing My Drive folders"
                  text="Folders added from My Drive stay private to you until you share them with family Gmail accounts in Google Drive (click the link icon beside a connected folder)."
                />
              </div>
              <div className="flex items-center gap-0.5 rounded-md border border-[#27272A] bg-[#111113] p-0.5">
                <button
                  type="button"
                  onClick={() => setBrowseMode('shared')}
                  className={`rounded px-2.5 py-1 text-xs font-medium whitespace-nowrap cursor-pointer ${
                    browseMode === 'shared'
                      ? 'bg-[#18181B] text-[#F2B705]'
                      : 'text-[#A1A1AA] hover:text-[#F4F4F5]'
                  }`}
                >
                  Shared
                </button>
                <button
                  type="button"
                  onClick={() => setBrowseMode('owned')}
                  className={`rounded px-2.5 py-1 text-xs font-medium whitespace-nowrap cursor-pointer ${
                    browseMode === 'owned'
                      ? 'bg-[#18181B] text-[#F2B705]'
                      : 'text-[#A1A1AA] hover:text-[#F4F4F5]'
                  }`}
                >
                  My Drive
                </button>
              </div>
            </div>

            {loadingCandidates ? (
              <div className="mt-4 flex items-center gap-2 text-xs text-[#A1A1AA]">
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                Loading…
              </div>
            ) : candidateError ? (
              <p role="alert" className="mt-4 text-xs text-red-300">
                {candidateError}
              </p>
            ) : candidates.length === 0 ? (
              <p className="mt-4 text-xs text-[#71717A]">No folders found.</p>
            ) : (
              <ul className="mt-3 max-h-56 divide-y divide-[#27272A]/70 overflow-y-auto border-y border-[#27272A]/70">
                {candidates.map((cand) => {
                  const isAdded = connectedIds.has(cand.id);
                  return (
                    <li key={cand.id} className="flex items-center justify-between gap-4 py-2.5">
                      <div className="min-w-0">
                        <p className="truncate text-sm text-[#F4F4F5]">{cand.name}</p>
                        <p className="truncate text-[11px] text-[#71717A]">
                          {cand.ownerName}
                          {cand.modifiedTime ? ` · ${formatMediaDate(cand.modifiedTime)}` : ''}
                        </p>
                      </div>
                      <button
                        type="button"
                        disabled={isAdded}
                        onClick={() => onAddFolderById(cand.id, cand.name, cand.resourceKey)}
                        className={`shrink-0 rounded-md px-3 py-1.5 text-xs font-medium whitespace-nowrap ${
                          isAdded
                            ? 'text-[#71717A] cursor-default'
                            : 'border border-[#27272A] bg-[#111113] text-[#F4F4F5] hover:border-[#F2B705]/60 hover:text-[#F2B705] cursor-pointer'
                        }`}
                      >
                        {isAdded ? 'Added' : 'Connect'}
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>
        </div>

        <div className="flex items-center justify-between border-t border-[#27272A] px-6 py-3.5">
          <button
            type="button"
            onClick={onSignOut}
            className="inline-flex items-center gap-2 text-xs font-medium text-[#A1A1AA] hover:text-[#F4F4F5] cursor-pointer"
          >
            <LogOut className="h-3.5 w-3.5" />
            <span className="truncate max-w-[180px]">{userEmail ? `Sign out (${userEmail})` : 'Sign out'}</span>
          </button>
          <button
            type="button"
            onClick={onClose}
            className="rounded-md bg-[#18181B] px-4 py-1.5 text-xs font-medium text-[#F4F4F5] hover:bg-[#27272A] cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
