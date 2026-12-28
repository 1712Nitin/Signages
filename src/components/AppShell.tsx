import {
  FolderKanban,
  FolderOpen,
  HelpCircle,
  LayoutGrid,
  LogOut,
  Users,
} from 'lucide-react';
import type { ReactNode } from 'react';
import type { ViewMode } from '../types/gallery';
import { PWAInstallButton } from './PWAInstallButton';

interface AppShellProps {
  activeView: ViewMode;
  onChangeView: (view: ViewMode) => void;
  onOpenFolders: () => void;
  onOpenGuide: () => void;
  onSignOut: () => void;
  userEmail: string | null;
  folderCount: number;
  children: ReactNode;
}

export function AppShell({
  activeView,
  onChangeView,
  onOpenFolders,
  onOpenGuide,
  onSignOut,
  userEmail,
  folderCount,
  children,
}: AppShellProps) {
  const navItems: Array<{
    id: ViewMode;
    label: string;
    icon: typeof LayoutGrid;
  }> = [
    { id: 'gallery', label: 'Files', icon: LayoutGrid },
    { id: 'albums', label: 'Albums', icon: FolderOpen },
    { id: 'members', label: 'Members', icon: Users },
  ];

  const userInitial = userEmail ? userEmail[0].toUpperCase() : 'K';

  return (
    <div className="flex h-[100dvh] w-full overflow-hidden bg-[#050505] text-[#F4F4F5]">
      {/* Desktop Left App Rail */}
      <aside className="hidden w-[228px] shrink-0 flex-col justify-between border-r border-[#27272A]/80 bg-[#09090B] lg:flex">
        <div>
          <div className="flex h-16 items-center px-5">
            <button
              type="button"
              onClick={() => onChangeView('gallery')}
              className="font-display text-2xl font-medium tracking-tight text-[#F4F4F5] transition-colors hover:text-[#F2B705] cursor-pointer"
            >
              Kinsfolk
            </button>
          </div>

          <nav aria-label="App navigation" className="mt-2 space-y-1 px-3">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = activeView === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onChangeView(item.id)}
                  className={`flex h-10 w-full items-center gap-3 rounded-lg px-3 text-sm font-medium transition-colors cursor-pointer ${
                    active
                      ? 'bg-[#18181B] text-[#F2B705]'
                      : 'text-[#A1A1AA] hover:bg-[#111113] hover:text-[#F4F4F5]'
                  }`}
                >
                  <Icon className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              );
            })}

            <div className="my-3 border-t border-[#27272A]/70" />

            <button
              type="button"
              onClick={onOpenFolders}
              className="flex h-10 w-full items-center justify-between rounded-lg px-3 text-sm font-medium text-[#A1A1AA] transition-colors hover:bg-[#111113] hover:text-[#F4F4F5] cursor-pointer"
            >
              <span className="flex items-center gap-3">
                <FolderKanban className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
                <span>Folders</span>
              </span>
              {folderCount > 0 && (
                <span className="font-mono text-[11px] text-[#71717A] tabular-nums">
                  {folderCount}
                </span>
              )}
            </button>

            <button
              type="button"
              onClick={onOpenGuide}
              className="flex h-10 w-full items-center gap-3 rounded-lg px-3 text-sm font-medium text-[#A1A1AA] transition-colors hover:bg-[#111113] hover:text-[#F4F4F5] cursor-pointer"
            >
              <HelpCircle className="h-[18px] w-[18px] shrink-0" aria-hidden="true" />
              <span>Guide</span>
            </button>

            <PWAInstallButton variant="sidebar" />
          </nav>
        </div>

        {/* Account footer inside app rail */}
        <div className="border-t border-[#27272A]/70 p-3">
          <div className="flex items-center justify-between gap-2 rounded-lg px-2 py-2">
            <div className="flex min-w-0 items-center gap-2.5">
              <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[#18181B] border border-[#27272A] font-mono text-xs font-medium text-[#F2B705]">
                {userInitial}
              </div>
              <span className="truncate text-xs text-[#A1A1AA]">
                {userEmail || 'Signed in'}
              </span>
            </div>
            <button
              type="button"
              onClick={onSignOut}
              aria-label="Sign out"
              className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md text-[#71717A] transition-colors hover:bg-[#18181B] hover:text-[#F4F4F5] cursor-pointer"
            >
              <LogOut className="h-4 w-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Main App Viewport */}
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        {/* Compact Mobile Top App Bar */}
        <header className="flex h-14 shrink-0 items-center justify-between border-b border-[#27272A]/80 bg-[#09090B]/95 px-4 backdrop-blur-md lg:hidden">
          <button
            type="button"
            onClick={() => onChangeView('gallery')}
            className="font-display text-2xl font-medium tracking-tight text-[#F4F4F5] cursor-pointer"
          >
            Kinsfolk
          </button>

          <div className="flex items-center gap-1.5">
            <PWAInstallButton variant="icon" />
            <button
              type="button"
              onClick={onOpenGuide}
              aria-label="Setup guide"
              className="flex h-9 w-9 items-center justify-center rounded-lg text-[#A1A1AA] hover:bg-[#18181B] hover:text-[#F4F4F5] cursor-pointer"
            >
              <HelpCircle className="h-[18px] w-[18px]" />
            </button>
            <button
              type="button"
              onClick={onSignOut}
              aria-label="Sign out"
              className="flex h-9 w-9 items-center justify-center rounded-lg text-[#A1A1AA] hover:bg-[#18181B] hover:text-[#F4F4F5] cursor-pointer"
            >
              <LogOut className="h-[18px] w-[18px]" />
            </button>
          </div>
        </header>

        {/* Scrollable Content Region */}
        <main className="min-h-0 flex-1 overflow-y-auto pb-20 lg:pb-6">
          {children}
        </main>

        {/* Fixed Mobile Bottom Navigation Bar */}
        <nav
          aria-label="Bottom navigation"
          className="fixed inset-x-0 bottom-0 z-40 grid h-16 grid-cols-4 border-t border-[#27272A]/90 bg-[#09090B]/95 px-2 backdrop-blur-md lg:hidden"
        >
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = activeView === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onChangeView(item.id)}
                className={`flex flex-col items-center justify-center gap-1 rounded-lg text-[11px] font-medium transition-colors cursor-pointer ${
                  active ? 'text-[#F2B705]' : 'text-[#A1A1AA] hover:text-[#F4F4F5]'
                }`}
              >
                <Icon className="h-[19px] w-[19px]" aria-hidden="true" />
                <span>{item.label}</span>
              </button>
            );
          })}

          <button
            type="button"
            onClick={onOpenFolders}
            className="relative flex flex-col items-center justify-center gap-1 rounded-lg text-[11px] font-medium text-[#A1A1AA] transition-colors hover:text-[#F4F4F5] cursor-pointer"
          >
            <FolderKanban className="h-[19px] w-[19px]" aria-hidden="true" />
            <span>Folders</span>
          </button>
        </nav>
      </div>
    </div>
  );
}
