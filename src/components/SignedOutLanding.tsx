import { InfoTip } from './InfoTip';
import { PWAInstallButton } from './PWAInstallButton';

interface SignedOutLandingProps {
  onSignIn: () => void;
  isSigningIn: boolean;
  notice: string | null;
  onOpenGuide: () => void;
  hasSharedUrlFolder: boolean;
}

export function GoogleSignInButton({
  onClick,
  disabled,
  label = 'Sign in with Google',
}: {
  onClick: () => void;
  disabled?: boolean;
  label?: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="gsi-material-button w-full sm:w-auto"
    >
      <div className="gsi-material-button-content-wrapper">
        <div className="gsi-material-button-icon">
          <svg
            version="1.1"
            xmlns="http://www.w3.org/2000/svg"
            viewBox="0 0 48 48"
            style={{ display: 'block' }}
            aria-hidden="true"
          >
            <path
              fill="#EA4335"
              d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
            />
            <path
              fill="#4285F4"
              d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
            />
            <path
              fill="#FBBC05"
              d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
            />
            <path
              fill="#34A853"
              d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
            />
            <path fill="none" d="M0 0h48v48H0z" />
          </svg>
        </div>
        <span className="gsi-material-button-contents">{label}</span>
      </div>
    </button>
  );
}

export function SignedOutLanding({
  onSignIn,
  isSigningIn,
  notice,
  onOpenGuide,
  hasSharedUrlFolder,
}: SignedOutLandingProps) {
  return (
    <main
      id="top"
      className="flex min-h-[100dvh] flex-col items-center justify-center bg-[#050505] px-6 py-12 text-center"
    >
      <div className="flex w-full max-w-sm flex-col items-center sm:rounded-2xl sm:border sm:border-[#27272A]/90 sm:bg-[#0B0B0D] sm:px-8 sm:py-12">
        <div
          aria-hidden="true"
          className="mb-6 flex h-12 w-12 items-center justify-center rounded-xl border border-[#F2B705]/40 bg-[#111113] font-display text-2xl font-medium text-[#F2B705]"
        >
          K
        </div>

        <h1 className="font-display text-5xl font-medium leading-none tracking-tight text-[#F4F4F5]">
          Kinsfolk
        </h1>

        <p className="mt-4 text-sm leading-relaxed text-[#A1A1AA]">
          Your family’s Google Drive files in one{' '}
          <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
            <span>place.</span>
            <InfoTip
              label="About Kinsfolk"
              align="right"
              text="Free forever with no backend database. Each person keeps photos, videos, and files inside their own Google Drive (free 15 GB each) and shares folder links. Read-only access only."
            />
          </span>
        </p>

        {hasSharedUrlFolder && (
          <p className="mt-5 w-full rounded-lg border border-[#F2B705]/35 bg-[#F2B705]/10 px-3.5 py-2.5 text-xs text-[#F4F4F5]">
            Shared folder link ready — sign in to open.
          </p>
        )}

        {notice && (
          <p
            role="alert"
            className="mt-5 w-full rounded-lg border border-red-500/40 bg-red-950/30 px-3.5 py-2.5 text-xs text-red-200"
          >
            {notice}
          </p>
        )}

        <div className="mt-8 flex w-full items-center justify-center">
          <GoogleSignInButton
            onClick={onSignIn}
            disabled={isSigningIn}
            label={isSigningIn ? 'Signing in…' : 'Sign in with Google'}
          />
        </div>

        <div className="mt-7 inline-flex items-center justify-center gap-2">
          <button
            type="button"
            onClick={onOpenGuide}
            className="text-xs font-medium text-[#71717A] transition-colors hover:text-[#F2B705] cursor-pointer"
          >
            Setup guide
          </button>
          <InfoTip
            label="Privacy details"
            align="center"
            side="top"
            text="Uses read-only Google Drive permission inside your browser. Files can never be edited or deleted, and your session token stays in memory only."
          />
        </div>
        <div className="mt-5 empty:hidden">
          <PWAInstallButton variant="link" />
        </div>
      </div>
    </main>
  );
}
