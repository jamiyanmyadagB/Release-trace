import { useCallback, useEffect, useMemo, useState } from 'react';
import { api, setAccessToken, type AuthResponse, type UserSummary } from './api';
import { AppearanceProvider, Toasts } from './appearance';
import { CommandPalette, Sidebar, Topbar } from './shell';
import { Audit } from './screens/Audit';
import { Dashboard } from './screens/Dashboard';
import { Emails } from './screens/Emails';
import { Feedback } from './screens/Feedback';
import { Login } from './screens/Login';
import { PublicFeedback } from './screens/PublicFeedback';
import { ReleaseDetail } from './screens/ReleaseDetail';
import { Releases } from './screens/Releases';
import { Settings } from './screens/Settings';
import { Team } from './screens/Team';
import './styles/tokens.css';
import './styles/motion.css';
import './styles/global.css';
import './styles/workspace.css';

type Screen = 'dashboard' | 'releases' | 'release-detail' | 'team' | 'emails' | 'feedback' | 'audit' | 'settings';
type Route = { screen: Screen; releaseId?: string };

function routeFromPath(path: string): Route {
  const release = path.match(/^\/releases\/([^/]+)\/?$/);
  if (release) {
    try { return { screen: 'release-detail', releaseId: decodeURIComponent(release[1]) }; }
    catch { return { screen: 'releases' }; }
  }
  if (path.startsWith('/releases')) return { screen: 'releases' };
  if (path.startsWith('/team')) return { screen: 'team' };
  if (path.startsWith('/emails')) return { screen: 'emails' };
  if (path.startsWith('/workspace/feedback')) return { screen: 'feedback' };
  if (path.startsWith('/audit')) return { screen: 'audit' };
  if (path.startsWith('/settings')) return { screen: 'settings' };
  return { screen: 'dashboard' };
}

const screenPath: Record<Screen, string> = {
  dashboard: '/dashboard',
  releases: '/releases',
  'release-detail': '/releases',
  team: '/team',
  emails: '/emails',
  feedback: '/workspace/feedback',
  audit: '/audit',
  settings: '/settings',
};

function Workspace({ user, onUserUpdated, onLogout, navigate, route }: {
  user: UserSummary; onUserUpdated: (member: UserSummary) => void; onLogout: () => void;
  navigate: (path: string) => void; route: Route;
}) {
  const [paletteOpen, setPaletteOpen] = useState(false);
  const current = route.screen === 'release-detail' && route.releaseId
    ? `/releases/${encodeURIComponent(route.releaseId)}`
    : screenPath[route.screen];

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        setPaletteOpen(true);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  const closePalette = useCallback(() => setPaletteOpen(false), []);

  return <div className="app">
    <div className="orb orb-rose" aria-hidden="true" />
    <div className="orb orb-orchid" aria-hidden="true" />
    <a className="skip-link" href="#main">Skip to content</a>
    <Sidebar user={user} current={current} navigate={navigate} onLogout={onLogout} />
    <div className="app-main">
      <Topbar user={user} navigate={navigate} onLogout={onLogout} onOpenPalette={() => setPaletteOpen(true)} />
      <main className="page" id="main" key={current}>
        {route.screen === 'dashboard' && <Dashboard user={user} navigate={navigate} />}
        {route.screen === 'releases' && <Releases navigate={navigate} />}
        {route.screen === 'release-detail' && route.releaseId && <ReleaseDetail releaseId={route.releaseId} user={user} navigate={navigate} />}
        {route.screen === 'team' && <Team user={user} onUserUpdated={onUserUpdated} />}
        {route.screen === 'emails' && <Emails role={user.role} />}
        {route.screen === 'feedback' && <Feedback role={user.role} onOpenRelease={id => navigate(`/releases/${encodeURIComponent(id)}`)} />}
        {route.screen === 'audit' && <Audit role={user.role} />}
        {route.screen === 'settings' && <Settings user={user} navigate={navigate} onLogout={onLogout} />}
      </main>
      <footer className="app-foot"><span>Release-Trace</span><span>Real records · tenant-scoped access</span></footer>
    </div>
    <CommandPalette open={paletteOpen} onClose={closePalette} navigate={navigate} />
    <Toasts />
  </div>;
}

function Shell() {
  const [path, setPath] = useState(window.location.pathname);
  const [user, setUser] = useState<UserSummary | null>(null);
  const [sessionLoading, setSessionLoading] = useState(true);
  const feedbackMatch = useMemo(() => path.match(/^\/feedback\/([^/]+)\/?$/), [path]);
  const route = useMemo(() => routeFromPath(path), [path]);

  useEffect(() => {
    const onPop = () => setPath(window.location.pathname);
    window.addEventListener('popstate', onPop);
    return () => window.removeEventListener('popstate', onPop);
  }, []);

  useEffect(() => {
    let active = true;
    api.refresh()
      .then(session => { if (active) { setAccessToken(session.accessToken); setUser(session.user); } })
      .catch(() => { if (active) { setAccessToken(null); setUser(null); } })
      .finally(() => { if (active) setSessionLoading(false); });
    return () => { active = false; };
  }, []);

  const navigate = useCallback((nextPath: string) => {
    if (window.location.pathname !== nextPath) window.history.pushState({}, '', nextPath);
    setPath(nextPath);
  }, []);

  const onAuthenticated = useCallback((session: AuthResponse) => {
    setAccessToken(session.accessToken);
    setUser(session.user);
    navigate('/dashboard');
  }, [navigate]);

  const onLogout = useCallback(() => {
    void (async () => {
      try { await api.logout(); } catch { /* Clear the local session even if the API is unreachable. */ }
      finally { setAccessToken(null); setUser(null); navigate('/'); }
    })();
  }, [navigate]);

  if (feedbackMatch) {
    let token = feedbackMatch[1];
    try { token = decodeURIComponent(token); } catch { /* The public endpoint rejects an invalid token itself. */ }
    return <PublicFeedback token={token} />;
  }
  if (sessionLoading) return <main className="boot"><span className="spinner" aria-hidden="true" /><p>Restoring your secure session…</p></main>;
  if (!user) return <Login onAuthenticated={onAuthenticated} />;
  return <Workspace user={user} onUserUpdated={setUser} onLogout={onLogout} navigate={navigate} route={route} />;
}

export default function App() {
  return <AppearanceProvider><Shell /></AppearanceProvider>;
}
