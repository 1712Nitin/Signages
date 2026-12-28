import { useEffect, useRef, useState } from 'react';

interface InfoTipProps {
  text: string;
  label?: string;
  align?: 'center' | 'left' | 'right';
  side?: 'top' | 'bottom';
}

/**
 * Compact circular "i" button (similar in scale to © / ®) that reveals
 * concise help text on click or focus without cluttering the interface.
 */
export function InfoTip({
  text,
  label = 'More information',
  align = 'center',
  side = 'bottom',
}: InfoTipProps) {
  const [open, setOpen] = useState(false);
  const wrapperRef = useRef<HTMLSpanElement>(null);

  useEffect(() => {
    if (!open) return;
    const handleOutside = (e: MouseEvent) => {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', handleOutside);
    window.addEventListener('keydown', handleKey);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      window.removeEventListener('keydown', handleKey);
    };
  }, [open]);

  const positionClass =
    align === 'left'
      ? 'left-0'
      : align === 'right'
        ? 'right-0'
        : 'left-1/2 -translate-x-1/2';

  const verticalClass = side === 'top' ? 'bottom-full mb-2' : 'top-full mt-2.5';

  return (
    <span ref={wrapperRef} className="relative inline-flex items-center align-middle">
      <button
        type="button"
        aria-label={label}
        aria-expanded={open}
        onClick={(e) => {
          e.stopPropagation();
          setOpen((prev) => !prev);
        }}
        className="inline-flex h-[17px] w-[17px] items-center justify-center rounded-full border border-[#3F3F46] font-mono text-[10px] font-medium leading-none text-[#A1A1AA] transition-colors hover:border-[#F2B705] hover:text-[#F2B705] focus-visible:border-[#F2B705] focus-visible:text-[#F2B705] cursor-pointer"
      >
        i
      </button>

      {open && (
        <span
          role="tooltip"
          onClick={(e) => e.stopPropagation()}
          className={`absolute ${verticalClass} ${positionClass} z-50 w-64 max-w-[calc(100vw-2rem)] whitespace-normal break-words rounded-lg border border-[#27272A] bg-[#111113] p-3 text-left font-sans text-xs font-normal leading-relaxed text-[#E4E4E7] shadow-2xl`}
        >
          {text}
        </span>
      )}
    </span>
  );
}
