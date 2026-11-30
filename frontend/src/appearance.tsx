import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';

export type Theme = 'beige' | 'navy';
export type Toast = { id: number; message: string; tone: 'info' | 'error' };

type Appearance = {
  theme: Theme;
  glass: number;
  reduceMotion: boolean;
  liveRefresh: boolean;
  setTheme: (theme: Theme) => void;
  setGlass: (value: number) => void;
  setReduceMotion: (value: boolean) => void;
  setLiveRefresh: (value: boolean) => void;
  pushToast: (message: string, tone?: 'info' | 'error') => void;
};

const themeKey = 'release-trace:theme';
const prefsKey = 'release-trace:appearance';

const AppearanceContext = createContext<Appearance | null>(null);
const ToastContext = createContext<Toast[]>([]);

function readTheme(): Theme {
  try {
    const saved = window.localStorage.getItem(themeKey);
    // Values written by the previous design migrate in place.
    if (saved === 'beige' || saved === 'cream') return 'beige';
    if (saved === 'navy' || saved === 'ink') return 'navy';
  } catch { /* Storage can be blocked; fall through to the OS preference. */ }
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'navy' : 'beige';
}

function readPrefs(): { glass: number; reduceMotion: boolean; liveRefresh: boolean } {
  try {
    const raw = window.localStorage.getItem(prefsKey);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<{ glass: number; reduceMotion: boolean; liveRefresh: boolean }>;
      return {
        glass: typeof parsed.glass === 'number' ? Math.min(100, Math.max(0, parsed.glass)) : 60,
        reduceMotion: parsed.reduceMotion === true,
        liveRefresh: parsed.liveRefresh !== false,
      };
    }
  } catch { /* Keep the defaults. */ }
  return { glass: 60, reduceMotion: false, liveRefresh: true };
}

export function AppearanceProvider({ children }: { children: ReactNode }) {
  const [theme, setTheme] = useState<Theme>(readTheme);
  const initial = useRef(readPrefs()).current;
  const [glass, setGlass] = useState(initial.glass);
  const [reduceMotion, setReduceMotion] = useState(initial.reduceMotion);
  const [liveRefresh, setLiveRefresh] = useState(initial.liveRefresh);
  const [toasts, setToasts] = useState<Toast[]>([]);
  const nextToast = useRef(1);

  useEffect(() => {
    const root = document.documentElement;
    root.dataset.theme = theme;
    root.dataset.reduceMotion = String(reduceMotion);
    // Glass intensity drives the two values the spec fixes at its default (18px / 55%).
    const blur = 6 + (glass / 100) * 20;
    const alpha = 0.3 + (glass / 100) * 0.42;
    root.style.setProperty('--glass-blur', `${blur.toFixed(0)}px`);
    root.style.setProperty('--glass-alpha', alpha.toFixed(3));
    root.style.setProperty('--glass-bg', theme === 'navy'
      ? `rgba(31, 47, 87, ${alpha.toFixed(3)})`
      : `rgba(255, 255, 255, ${alpha.toFixed(3)})`);
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'navy' ? '#0E1830' : '#F2E8D5');
    try {
      window.localStorage.setItem(themeKey, theme);
      window.localStorage.setItem(prefsKey, JSON.stringify({ glass, reduceMotion, liveRefresh }));
    } catch { /* Preferences stay in memory only. */ }
  }, [theme, glass, reduceMotion, liveRefresh]);

  // Decorative loops pause whenever the tab is hidden.
  useEffect(() => {
    const sync = () => { document.documentElement.dataset.tabHidden = String(document.hidden); };
    sync();
    document.addEventListener('visibilitychange', sync);
    return () => document.removeEventListener('visibilitychange', sync);
  }, []);

  const pushToast = useCallback((message: string, tone: 'info' | 'error' = 'info') => {
    const id = nextToast.current++;
    setToasts(current => [...current, { id, message, tone }]);
    window.setTimeout(() => setToasts(current => current.filter(item => item.id !== id)), 4200);
  }, []);

  const value = useMemo<Appearance>(
    () => ({ theme, glass, reduceMotion, liveRefresh, setTheme, setGlass, setReduceMotion, setLiveRefresh, pushToast }),
    [theme, glass, reduceMotion, liveRefresh, pushToast],
  );

  return <AppearanceContext.Provider value={value}>
    <ToastContext.Provider value={toasts}>{children}</ToastContext.Provider>
  </AppearanceContext.Provider>;
}

export function useAppearance(): Appearance {
  const value = useContext(AppearanceContext);
  if (!value) throw new Error('useAppearance must be used inside AppearanceProvider');
  return value;
}

/** True when motion should be skipped (OS preference or the Settings toggle). */
export function useReducedMotion(): boolean {
  const { reduceMotion } = useAppearance();
  const [system, setSystem] = useState(() => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false);
  useEffect(() => {
    const query = window.matchMedia?.('(prefers-reduced-motion: reduce)');
    if (!query) return;
    const listener = () => setSystem(query.matches);
    query.addEventListener('change', listener);
    return () => query.removeEventListener('change', listener);
  }, []);
  return reduceMotion || system;
}

/** Polls only while the tab is visible and the caller says there is new data to expect. */
export function useVisibleInterval(callback: () => void, delay: number | null) {
  const saved = useRef(callback);
  useEffect(() => { saved.current = callback; }, [callback]);
  useEffect(() => {
    if (delay === null) return;
    const tick = () => { if (!document.hidden) saved.current(); };
    const id = window.setInterval(tick, delay);
    const onVisible = () => { if (!document.hidden) saved.current(); };
    document.addEventListener('visibilitychange', onVisible);
    return () => { window.clearInterval(id); document.removeEventListener('visibilitychange', onVisible); };
  }, [delay]);
}

export function Toasts() {
  const toasts = useContext(ToastContext);
  if (toasts.length === 0) return null;
  return <div className="toast-stack" role="status" aria-live="polite">
    {toasts.map(toast => <div className={`toast toast-${toast.tone}`} key={toast.id}>{toast.message}</div>)}
  </div>;
}
