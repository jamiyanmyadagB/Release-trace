import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { api, type Release, type UserSummary } from './api';
import { useAppearance, type Theme } from './appearance';
import { Avatar, Icon, LoadingBlock, EmptyState, ErrorState, type IconName } from './ui';

export type NavPath = '/dashboard' | '/releases' | '/team' | '/emails' | '/workspace/feedback' | '/audit' | '/settings';

const navItems: { path: NavPath; label: string; icon: IconName; admin?: boolean }[] = [
  { path: '/dashboard', label: 'Dashboard', icon: 'dashboard' },
  { path: '/releases', label: 'Releases', icon: 'releases' },
  { path: '/team', label: 'Team', icon: 'team' },
  { path: '/emails', label: 'Emails', icon: 'emails', admin: true },
  { path: '/workspace/feedback', label: 'Feedback', icon: 'feedback' },
  { path: '/audit', label: 'Audit log', icon: 'audit', admin: true },
];

export function Sidebar({ user, current, navigate, onLogout }: { user: UserSummary; current: string; navigate: (path: string) => void; onLogout: () => void }) {
  const visible = navItems.filter(item => !item.admin || user.role === 'ADMIN');
  const isActive = (path: NavPath) => current === path || (path === '/releases' && current.startsWith('/releases/'));
  return <aside className="side" aria-label="Workspace">
    <a className="side-brand" href="/dashboard" onClick={event => { event.preventDefault(); navigate('/dashboard'); }}>
      <span className="side-brand-mark" aria-hidden="true">RT</span>
      <span className="side-brand-name">Release-Trace</span>
    </a>
    <nav className="side-nav" aria-label="Main navigation">
      {visible.map(item => <button key={item.path} type="button" className={`side-item${isActive(item.path) ? ' is-active' : ''}`}
        aria-current={isActive(item.path) ? 'page' : undefined} onClick={() => navigate(item.path)}>
        <Icon name={item.icon} size={16} />
        <span>{item.label}</span>
      </button>)}
    </nav>
    <div className="side-foot">
      <button type="button" className={`side-item${current === '/settings' ? ' is-active' : ''}`}
        aria-current={current === '/settings' ? 'page' : undefined} onClick={() => navigate('/settings')}>
        <Icon name="settings" size={16} />
        <span>Settings</span>
      </button>
      <button type="button" className="side-item side-signout" onClick={onLogout}>
        <Icon name="signout" size={16} />
        <span>Sign out</span>
      </button>
    </div>
  </aside>;
}

export function ThemeSwitch() {
  const { theme, setTheme } = useAppearance();
  const options: { id: Theme; label: string }[] = [{ id: 'beige', label: 'Beige' }, { id: 'navy', label: 'Navy' }];
  return <div className="theme-switch" role="group" aria-label="Colour theme">
    {options.map(option => <button key={option.id} type="button" className={`theme-option${theme === option.id ? ' is-active' : ''}`}
      aria-pressed={theme === option.id} onClick={() => setTheme(option.id)}>{option.label}</button>)}
  </div>;
}

function AvatarMenu({ user, navigate, onLogout }: { user: UserSummary; navigate: (path: string) => void; onLogout: () => void }) {
  const [open, setOpen] = useState(false);
  const wrapper = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!open) return;
    const onDown = (event: MouseEvent) => { if (!wrapper.current?.contains(event.target as Node)) setOpen(false); };
    const onKey = (event: KeyboardEvent) => { if (event.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onDown);
    document.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onDown); document.removeEventListener('keydown', onKey); };
  }, [open]);
  return <div className="avatar-menu" ref={wrapper}>
    <button className="avatar-trigger" type="button" aria-haspopup="menu" aria-expanded={open} onClick={() => setOpen(value => !value)}>
      <Avatar name={user.fullName} size={34} />
      <Icon name="chevron" size={14} />
    </button>
    {open && <div className="avatar-pop" role="menu">
      <div className="avatar-identity">
        <strong>{user.fullName}</strong>
        <span>{user.email}</span>
        <span className="avatar-role">{user.role.toLowerCase()} · {user.stakeholderType.toLowerCase()}</span>
      </div>
      <button role="menuitem" type="button" className="menu-item" onClick={() => { setOpen(false); navigate('/settings'); }}>
        <Icon name="settings" size={15} />Settings
      </button>
      <button role="menuitem" type="button" className="menu-item" onClick={() => { setOpen(false); onLogout(); }}>
        <Icon name="signout" size={15} />Sign out
      </button>
    </div>}
  </div>;
}

type PaletteState = { status: 'idle' | 'loading' | 'ready' | 'error'; releases: Release[]; error: string };

export function CommandPalette({ open, onClose, navigate }: { open: boolean; onClose: () => void; navigate: (path: string) => void }) {
  const [query, setQuery] = useState('');
  const [state, setState] = useState<PaletteState>({ status: 'idle', releases: [], error: '' });
  const [cursor, setCursor] = useState(0);
  const input = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!open) return;
    setQuery('');
    setCursor(0);
    setState(current => ({ ...current, status: 'loading', error: '' }));
    let active = true;
    api.releases()
      .then(releases => { if (active) setState({ status: 'ready', releases, error: '' }); })
      .catch(problem => { if (active) setState({ status: 'error', releases: [], error: problem instanceof Error ? problem.message : 'Release records are unavailable.' }); });
    const focus = window.setTimeout(() => input.current?.focus(), 20);
    return () => { active = false; window.clearTimeout(focus); };
  }, [open]);

  const results = useMemo(() => {
    const needle = query.trim().toLowerCase();
    if (!needle) return state.releases.slice(0, 8);
    return state.releases.filter(release =>
      release.releaseId.toLowerCase().includes(needle)
      || release.commitSha.toLowerCase().includes(needle)
      || release.repository.toLowerCase().includes(needle)).slice(0, 12);
  }, [query, state.releases]);

  useEffect(() => { setCursor(0); }, [query]);

  const select = useCallback((release: Release) => {
    navigate(`/releases/${encodeURIComponent(release.releaseId)}`);
    onClose();
  }, [navigate, onClose]);

  if (!open) return null;

  function onKeyDown(event: React.KeyboardEvent<HTMLDivElement>) {
    if (event.key === 'Escape') { event.preventDefault(); onClose(); return; }
    if (event.key === 'ArrowDown') { event.preventDefault(); setCursor(value => Math.min(value + 1, Math.max(results.length - 1, 0))); return; }
    if (event.key === 'ArrowUp') { event.preventDefault(); setCursor(value => Math.max(value - 1, 0)); return; }
    if (event.key === 'Enter' && results[cursor]) { event.preventDefault(); select(results[cursor]); }
  }

  return <div className="palette-backdrop" role="presentation" onMouseDown={event => { if (event.target === event.currentTarget) onClose(); }}>
    <div className="palette" role="dialog" aria-modal="true" aria-label="Search releases" onKeyDown={onKeyDown}>
      <div className="palette-input">
        <Icon name="search" size={16} />
        <input ref={input} value={query} onChange={event => setQuery(event.target.value)}
          placeholder="Search release ID, commit SHA or repository" aria-label="Search release ID, commit SHA or repository" />
        <kbd>Esc</kbd>
      </div>
      <div className="palette-body">
        {state.status === 'loading' && <LoadingBlock label="Searching releases" rows={3} />}
        {state.status === 'error' && <ErrorState message={state.error} retry={() => { setState({ status: 'idle', releases: [], error: '' }); setQuery(current => current); }} />}
        {state.status === 'ready' && results.length === 0 && <EmptyState title="No matching release" detail="Search matches a release ID, a commit SHA or a repository name." />}
        {state.status === 'ready' && results.length > 0 && <ul className="palette-results" role="listbox" aria-label="Matching releases">
          {results.map((release, index) => <li key={release.id} role="option" aria-selected={index === cursor}>
            <button type="button" className={`palette-row${index === cursor ? ' is-cursor' : ''}`}
              onMouseEnter={() => setCursor(index)} onClick={() => select(release)}>
              <span className="palette-id">{release.releaseId}</span>
              <span className="palette-repo">{release.repository}</span>
              <code>{release.commitSha.slice(0, 7)}</code>
            </button>
          </li>)}
        </ul>}
      </div>
      <footer className="palette-foot"><span>↑↓ to move</span><span>↵ to open</span><span>Esc to close</span></footer>
    </div>
  </div>;
}

export function Topbar({ user, navigate, onLogout, onOpenPalette }: { user: UserSummary; navigate: (path: string) => void; onLogout: () => void; onOpenPalette: () => void }) {
  return <header className="topbar">
    <button className="search-trigger" type="button" onClick={onOpenPalette} aria-label="Search releases (Control K)">
      <Icon name="search" size={15} />
      <span className="search-hint">Search release ID, commit or repo</span>
      <kbd>Ctrl K</kbd>
    </button>
    <div className="topbar-right">
      <ThemeSwitch />
      <AvatarMenu user={user} navigate={navigate} onLogout={onLogout} />
    </div>
  </header>;
}
