import { Download, Share, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { usePWAInstall } from '../hooks/usePWAInstall';

interface PWAInstallButtonProps {
  variant?: 'sidebar' | 'icon' | 'link';
}

export function PWAInstallButton({ variant = 'sidebar' }: PWAInstallButtonProps) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  useEffect(() => {
    if (!showIOSGuide) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setShowIOSGuide(false);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [showIOSGuide]);

  // Hide completely when already running as an installed app or unsupported desktop state.
  if (isInstalled || (!isInstallable && !isIOS)) {
    return null;
  }

  const handleClick = () => {
    if (isInstallable) {
      void install();
    } else if (isIOS) {
      setShowIOSGuide(true);
    }
  };

  return (
    <>
      {variant === 'sidebar' && (
        <button
          type="button"
          onClick={handleClick}
          className="flex h-10 w-full items-center gap-3 rounded-lg px-3 text-sm font-medium text-[#F2B705] transition-colors hover:bg-[#F2B705]/10 cursor-pointer"
        >
          <Download className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
          <span>Install app</span>
        </button>
      )}

      {variant === 'icon' && (
        <button
          type="button"
          onClick={handleClick}
          aria-label="Install app"
          title="Install app"
          className="flex h-9 w-9 items-center justify-center rounded-lg text-[#F2B705] transition-colors hover:bg-[#F2B705]/10 cursor-pointer"
        >
          <Download className="h-[18px] w-[18px]" aria-hidden="true" />
        </button>
      )}

      {variant === 'link' && (
        <button
          type="button"
          onClick={handleClick}
          className="inline-flex items-center gap-1.5 rounded-lg border border-[#F2B705]/35 bg-[#F2B705]/10 px-3.5 py-2 text-xs font-medium text-[#F2B705] transition-colors hover:bg-[#F2B705]/15 cursor-pointer"
        >
          <Download className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Install app</span>
        </button>
      )}

      {showIOSGuide && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="ios-install-title"
          onClick={(e) => {
            if (e.target === e.currentTarget) setShowIOSGuide(false);
          }}
        >
          <div className="w-full max-w-sm rounded-2xl border border-[#27272A] bg-[#0B0B0D] p-6 text-left shadow-2xl">
            <div className="flex items-center justify-between gap-3">
              <h3
                id="ios-install-title"
                className="font-display text-2xl font-medium text-[#F4F4F5]"
              >
                Install Kinsfolk
              </h3>
              <button
                type="button"
                onClick={() => setShowIOSGuide(false)}
                aria-label="Close install instructions"
                className="flex h-8 w-8 items-center justify-center rounded-md border border-[#27272A] text-[#A1A1AA] hover:text-[#F4F4F5] cursor-pointer"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <ol className="mt-4 space-y-3 text-sm leading-relaxed text-[#D4D4D8]">
              <li className="flex items-start gap-2.5">
                <span className="font-mono text-xs text-[#F2B705] mt-0.5">01.</span>
                <span>
                  Tap the <Share className="mx-0.5 inline h-3.5 w-3.5 text-[#F4F4F5]" />{' '}
                  <strong>Share</strong> button in Safari.
                </span>
              </li>
              <li className="flex items-start gap-2.5">
                <span className="font-mono text-xs text-[#F2B705] mt-0.5">02.</span>
                <span>
                  Scroll down and tap <strong>Add to Home Screen</strong>.
                </span>
              </li>
              <li className="flex items-start gap-2.5">
                <span className="font-mono text-xs text-[#F2B705] mt-0.5">03.</span>
                <span>
                  Tap <strong>Add</strong> to launch Kinsfolk like a native app.
                </span>
              </li>
            </ol>
            <button
              type="button"
              onClick={() => setShowIOSGuide(false)}
              className="mt-6 w-full rounded-lg bg-[#18181B] py-2.5 text-xs font-medium text-[#F4F4F5] hover:bg-[#27272A] cursor-pointer"
            >
              Done
            </button>
          </div>
        </div>
      )}
    </>
  );
}
