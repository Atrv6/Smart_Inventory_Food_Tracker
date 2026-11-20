import { clsx } from 'clsx';
import {
  Bell,
  ChefHat,
  ChevronDown,
  Flame,
  Home,
  LayoutDashboard,
  LogOut,
  Menu,
  Monitor,
  Moon,
  Package,
  Settings,
  ShoppingCart,
  Sun,
  Trash2,
  Users,
  X,
} from 'lucide-react';
import { useEffect, useRef, useState, type ReactNode } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router';
import { toast } from 'sonner';
import { useAuth } from '../lib/auth';
import { CATEGORIES, expiryLabel, initials, ROLES } from '../lib/format';
import { useAlerts, useHouseholdMutations, useHouseholds } from '../lib/queries';
import { useTheme, type Theme } from '../lib/theme';
import { Logo } from './Logo';
import { Badge } from './ui';

const NAV = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/pantry', label: 'Pantry', icon: Package },
  { to: '/shopping', label: 'Shopping list', icon: ShoppingCart },
  { to: '/recipes', label: 'Recipes', icon: ChefHat },
  { to: '/nutrition', label: 'Nutrition', icon: Flame },
  { to: '/waste', label: 'Waste insights', icon: Trash2 },
  { to: '/household', label: 'Household', icon: Users },
];

function useClickOutside(onOutside: () => void) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const handler = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) onOutside();
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [onOutside]);
  return ref;
}

function Dropdown({ trigger, children, align = 'right' }: { trigger: (open: boolean) => ReactNode; children: (close: () => void) => ReactNode; align?: 'left' | 'right' }) {
  const [open, setOpen] = useState(false);
  const ref = useClickOutside(() => setOpen(false));
  return (
    <div className="relative" ref={ref}>
      <div onClick={() => setOpen((o) => !o)}>{trigger(open)}</div>
      {open && (
        <div
          className={clsx(
            'absolute z-40 mt-2 w-72 animate-slide-up overflow-hidden rounded-2xl border border-stone-200 bg-white shadow-xl dark:border-stone-800 dark:bg-stone-900',
            align === 'right' ? 'right-0' : 'left-0',
          )}
        >
          {children(() => setOpen(false))}
        </div>
      )}
    </div>
  );
}

function HouseholdSwitcher() {
  const { user } = useAuth();
  const households = useHouseholds();
  const { activate } = useHouseholdMutations();
  const navigate = useNavigate();
  return (
    <Dropdown
      align="left"
      trigger={(open) => (
        <button className="flex max-w-56 cursor-pointer items-center gap-2 rounded-xl px-2.5 py-1.5 text-sm font-medium transition hover:bg-stone-100 dark:hover:bg-stone-800">
          <Home className="h-4 w-4 shrink-0 text-brand-600" />
          <span className="truncate">{user?.household.name}</span>
          <ChevronDown className={clsx('h-4 w-4 shrink-0 text-stone-400 transition', open && 'rotate-180')} />
        </button>
      )}
    >
      {(close) => (
        <div className="p-1.5">
          <p className="px-2.5 pt-1.5 pb-1 text-xs font-medium tracking-wide text-stone-400 uppercase">Your households</p>
          {households.data?.map((h) => (
            <button
              key={h.id}
              onClick={async () => {
                close();
                if (h.active) return;
                await activate.mutateAsync(h.id);
                toast.success(`Switched to ${h.name}`);
              }}
              className={clsx(
                'flex w-full cursor-pointer items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-sm transition hover:bg-stone-100 dark:hover:bg-stone-800',
                h.active && 'bg-brand-50 dark:bg-brand-500/10',
              )}
            >
              <span className="min-w-0">
                <span className="block truncate font-medium">{h.name}</span>
                <span className="text-xs text-stone-500">
                  {h.memberCount} {h.memberCount === 1 ? 'member' : 'members'} · {ROLES[h.role]}
                </span>
              </span>
              {h.active && <Badge tone="green">Active</Badge>}
            </button>
          ))}
          <div className="my-1 border-t border-stone-100 dark:border-stone-800" />
          <button
            onClick={() => {
              close();
              navigate('/household');
            }}
            className="w-full cursor-pointer rounded-lg px-2.5 py-2 text-left text-sm text-brand-700 hover:bg-stone-100 dark:text-brand-400 dark:hover:bg-stone-800"
          >
            Create or join a household…
          </button>
        </div>
      )}
    </Dropdown>
  );
}

function AlertsBell() {
  const alerts = useAlerts();
  const expired = alerts.data?.expired ?? [];
  const expiring = alerts.data?.expiring ?? [];
  const count = expired.length + expiring.length;
  const navigate = useNavigate();
  return (
    <Dropdown
      trigger={() => (
        <button
          className="relative grid h-9 w-9 cursor-pointer place-items-center rounded-xl text-stone-600 transition hover:bg-stone-100 dark:text-stone-300 dark:hover:bg-stone-800"
          aria-label={`${count} expiry alerts`}
        >
          <Bell className="h-5 w-5" />
          {count > 0 && (
            <span
              className={clsx(
                'absolute top-1 right-1 grid h-4 min-w-4 place-items-center rounded-full px-1 text-[10px] font-bold text-white',
                expired.length ? 'bg-rose-500' : 'bg-amber-500',
              )}
            >
              {count > 9 ? '9+' : count}
            </span>
          )}
        </button>
      )}
    >
      {(close) => (
        <div>
          <div className="border-b border-stone-100 px-4 py-3 dark:border-stone-800">
            <p className="text-sm font-semibold">Expiry alerts</p>
            <p className="text-xs text-stone-500">
              {count === 0 ? 'Nothing needs attention. Nice!' : `${expired.length} expired · ${expiring.length} expiring soon`}
            </p>
          </div>
          <div className="scrollbar-thin max-h-80 overflow-y-auto p-1.5">
            {[...expired, ...expiring].slice(0, 12).map((i) => (
              <button
                key={i.id}
                onClick={() => {
                  close();
                  navigate(`/pantry?status=${i.status}`);
                }}
                className="flex w-full cursor-pointer items-center gap-3 rounded-lg px-2.5 py-2 text-left hover:bg-stone-100 dark:hover:bg-stone-800"
              >
                <span className="text-lg">{CATEGORIES[i.category].emoji}</span>
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-sm font-medium">{i.name}</span>
                  <span className={clsx('text-xs', i.status === 'EXPIRED' ? 'text-rose-600' : 'text-amber-600')}>
                    {expiryLabel(i.daysUntilExpiry)}
                  </span>
                </span>
              </button>
            ))}
          </div>
          {count > 0 && (
            <Link
              to="/recipes"
              onClick={close}
              className="block border-t border-stone-100 px-4 py-2.5 text-center text-sm font-medium text-brand-700 hover:bg-stone-50 dark:border-stone-800 dark:text-brand-400 dark:hover:bg-stone-800"
            >
              Find recipes that use these →
            </Link>
          )}
        </div>
      )}
    </Dropdown>
  );
}

function ThemeButton() {
  const { theme, setTheme } = useTheme();
  const next: Record<Theme, Theme> = { light: 'dark', dark: 'system', system: 'light' };
  const Icon = theme === 'light' ? Sun : theme === 'dark' ? Moon : Monitor;
  return (
    <button
      onClick={() => setTheme(next[theme])}
      title={`Theme: ${theme}`}
      aria-label={`Theme: ${theme}. Click to change.`}
      className="grid h-9 w-9 cursor-pointer place-items-center rounded-xl text-stone-600 transition hover:bg-stone-100 dark:text-stone-300 dark:hover:bg-stone-800"
    >
      <Icon className="h-5 w-5" />
    </button>
  );
}

function UserMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  if (!user) return null;
  return (
    <Dropdown
      trigger={() => (
        <button
          className="grid h-9 w-9 cursor-pointer place-items-center rounded-full bg-brand-600 text-xs font-semibold text-white ring-2 ring-white transition hover:bg-brand-700 dark:ring-stone-900"
          aria-label="Account menu"
        >
          {initials(user.name)}
        </button>
      )}
    >
      {(close) => (
        <div className="p-1.5">
          <div className="px-2.5 py-2">
            <p className="truncate text-sm font-semibold">{user.name}</p>
            <p className="truncate text-xs text-stone-500">{user.email}</p>
          </div>
          <div className="my-1 border-t border-stone-100 dark:border-stone-800" />
          <button
            onClick={() => {
              close();
              navigate('/settings');
            }}
            className="flex w-full cursor-pointer items-center gap-2 rounded-lg px-2.5 py-2 text-sm hover:bg-stone-100 dark:hover:bg-stone-800"
          >
            <Settings className="h-4 w-4" /> Settings
          </button>
          <button
            onClick={() => {
              logout();
              navigate('/login');
            }}
            className="flex w-full cursor-pointer items-center gap-2 rounded-lg px-2.5 py-2 text-sm text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-500/10"
          >
            <LogOut className="h-4 w-4" /> Sign out
          </button>
        </div>
      )}
    </Dropdown>
  );
}

function NavLinks({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <nav className="flex flex-col gap-0.5">
      {NAV.map(({ to, label, icon: Icon }) => (
        <NavLink
          key={to}
          to={to}
          onClick={onNavigate}
          className={({ isActive }) =>
            clsx(
              'flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition',
              isActive
                ? 'bg-brand-50 text-brand-800 dark:bg-brand-500/10 dark:text-brand-300'
                : 'text-stone-600 hover:bg-stone-100 hover:text-stone-900 dark:text-stone-400 dark:hover:bg-stone-800/70 dark:hover:text-stone-100',
            )
          }
        >
          <Icon className="h-[18px] w-[18px]" />
          {label}
        </NavLink>
      ))}
    </nav>
  );
}

export function AppShell() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [location.pathname]);

  return (
    <div className="min-h-screen lg:pl-64">
      {/* desktop sidebar */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-stone-200/80 bg-white/70 px-4 py-5 backdrop-blur lg:flex dark:border-stone-800 dark:bg-stone-900/60">
        <Link to="/dashboard" className="mb-8 px-2">
          <Logo />
        </Link>
        <NavLinks />
        <div className="mt-auto rounded-2xl bg-gradient-to-br from-brand-600 to-emerald-700 p-4 text-white">
          <p className="text-sm font-semibold">Use it before you lose it</p>
          <p className="mt-1 text-xs text-emerald-50/90">Recipes are built around what expires first.</p>
          <Link to="/recipes" className="mt-3 inline-block rounded-lg bg-white/15 px-3 py-1.5 text-xs font-medium hover:bg-white/25">
            Get ideas →
          </Link>
        </div>
      </aside>

      {/* mobile drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <div className="absolute inset-0 animate-fade-in bg-stone-950/40" onClick={() => setMobileOpen(false)} />
          <aside className="absolute inset-y-0 left-0 flex w-72 animate-slide-up flex-col bg-white px-4 py-5 dark:bg-stone-900">
            <div className="mb-6 flex items-center justify-between px-2">
              <Logo />
              <button onClick={() => setMobileOpen(false)} aria-label="Close menu" className="cursor-pointer rounded-lg p-1.5 hover:bg-stone-100 dark:hover:bg-stone-800">
                <X className="h-5 w-5" />
              </button>
            </div>
            <NavLinks onNavigate={() => setMobileOpen(false)} />
          </aside>
        </div>
      )}

      <header className="sticky top-0 z-20 flex h-16 items-center gap-2 border-b border-stone-200/80 bg-stone-50/80 px-4 backdrop-blur-md sm:px-6 dark:border-stone-800 dark:bg-stone-950/80">
        <button
          onClick={() => setMobileOpen(true)}
          className="-ml-1 grid h-9 w-9 cursor-pointer place-items-center rounded-xl hover:bg-stone-100 lg:hidden dark:hover:bg-stone-800"
          aria-label="Open menu"
        >
          <Menu className="h-5 w-5" />
        </button>
        <HouseholdSwitcher />
        <div className="ml-auto flex items-center gap-1">
          <ThemeButton />
          <AlertsBell />
          <div className="ml-1">
            <UserMenu />
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 sm:py-8">
        <Outlet />
      </main>
    </div>
  );
}
