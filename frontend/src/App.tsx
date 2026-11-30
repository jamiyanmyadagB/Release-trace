import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from 'react';
import { api, setAccessToken, type AuditEvent, type DashboardSummary, type EmailDelivery, type EmailPreview, type EmailSummary, type Evidence, type FeedbackSummary, type IntegrationStatus, type Release, type Role, type SampleEventResult, type UserSummary, type StakeholderType, type AuthResponse } from './api';
import './styles/tokens.css';
import './styles/motion.css';
import './styles/global.css';
import './styles/workspace.css';

type Screen = 'dashboard' | 'releases' | 'release-detail' | 'feedback' | 'emails' | 'team' | 'audit' | 'settings';
type FeedbackCategory = 'QUALITY' | 'COMMUNICATION' | 'DELIVERY_SPEED' | 'OTHER';
type FeedbackState = 'OPEN' | 'ANSWERED' | 'EXPIRED';
type PublicFeedback = { releaseId: string | null; summary: string | null; expiresAt: string; stakeholderType: string | null; state: FeedbackState };
type Route = { screen: Screen; releaseId?: string };

const feedbackCategories: { value: FeedbackCategory; label: string }[] = [
  { value: 'QUALITY', label: 'Quality' },
  { value: 'COMMUNICATION', label: 'Communication' },
  { value: 'DELIVERY_SPEED', label: 'Delivery speed' },
  { value: 'OTHER', label: 'Other' },
];
const stakeholderTypes: StakeholderType[] = ['DEVELOPER', 'TESTER', 'SECURITY', 'CLIENT', 'EXECUTIVE', 'LEGAL'];
const mainNavigation: { path: string; label: string; glyph: string; admin?: boolean }[] = [
  { path: '/dashboard', label: 'Overview', glyph: '◫' },
  { path: '/releases', label: 'Releases', glyph: '↗' },
  { path: '/workspace/feedback', label: 'Feedback', glyph: '◌' },
  { path: '/emails', label: 'Email activity', glyph: '✉', admin: true },
  { path: '/team', label: 'Team', glyph: '◎' },
  { path: '/audit', label: 'Audit trail', glyph: '≋', admin: true },
  { path: '/settings', label: 'Settings', glyph: '⌘' },
];

function routeFromPath(path: string): Route {
  if (path === '/releases' || path === '/releases/') return { screen: 'releases' };
  const release = path.match(/^\/releases\/([^/]+)\/?$/);
  if (release) {
    try { return { screen: 'release-detail', releaseId: decodeURIComponent(release[1]) }; }
    catch { return { screen: 'releases' }; }
  }
  if (path === '/workspace/feedback' || path === '/workspace/feedback/') return { screen: 'feedback' };
  if (path === '/emails' || path === '/emails/') return { screen: 'emails' };
  if (path === '/team' || path === '/team/') return { screen: 'team' };
  if (path === '/audit' || path === '/audit/') return { screen: 'audit' };
  if (path === '/settings' || path === '/settings/') return { screen: 'settings' };
  return { screen: 'dashboard' };
}

function pathForScreen(screen: Screen): string {
  return ({ dashboard: '/dashboard', releases: '/releases', 'release-detail': '/releases', feedback: '/workspace/feedback', emails: '/emails', team: '/team', audit: '/audit', settings: '/settings' })[screen];
}

function formatDate(value: string | null | undefined, options?: Intl.DateTimeFormatOptions): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, options ?? { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function shortSha(sha: string): string { return sha.length > 12 ? `${sha.slice(0, 7)}…${sha.slice(-4)}` : sha; }
function displayProvider(value: string): string { return value.replace(/[-_]/g, ' '); }
function titleCase(value: string): string { return value.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, letter => letter.toUpperCase()); }

type Theme = 'cream' | 'ink';
const themeStorageKey = 'release-trace:theme';
const roles: Role[] = ['ADMIN', 'DEVELOPER', 'SECURITY', 'CLIENT', 'VIEWER'];

function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'ink' ? '#12141C' : '#FBF7EE');
}

function initialTheme(): Theme {
  try {
    const saved = window.localStorage.getItem(themeStorageKey);
    if (saved === 'cream' || saved === 'ink') return saved;
  } catch { /* Storage can be disabled; fall back to the system preference. */ }
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'ink' : 'cream';
}

function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(initialTheme);
  useEffect(() => { applyTheme(theme); try { window.localStorage.setItem(themeStorageKey, theme); } catch { /* Preference stays in memory only. */ } }, [theme]);
  const next: Theme = theme === 'ink' ? 'cream' : 'ink';
  return <button className="theme-toggle" type="button" onClick={() => setTheme(next)} aria-label={`Switch to ${next} theme`} title={`Switch to the ${next} theme`}><span aria-hidden="true">{theme === 'ink' ? '☾' : '☀'}</span><span>{theme === 'ink' ? 'Ink' : 'Cream'}</span></button>;
}

function AddTeammateForm({ canManage, onCreated }: { canManage: boolean; onCreated: (member: UserSummary) => void }) {
  const [open, setOpen] = useState(false);
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<Role>('DEVELOPER');
  const [stakeholderType, setStakeholderType] = useState<StakeholderType>('DEVELOPER');
  const [notificationsEnabled, setNotificationsEnabled] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const created = await api.createUser({ fullName: fullName.trim(), email: email.trim(), password, role, stakeholderType, notificationsEnabled });
      onCreated(created); setOpen(false); setFullName(''); setEmail(''); setPassword('');
    } catch (problem) { setError(problem instanceof Error ? problem.message : 'The teammate could not be created.'); }
    finally { setBusy(false); }
  }

  if (!canManage) return <div className="section-heading"><div><p className="eyebrow">People</p><h2>Team members</h2></div><span className="read-only-chip">Admin manages members</span></div>;
  if (!open) return <div className="section-heading"><div><p className="eyebrow">People</p><h2>Team members</h2></div><button className="button button-primary" type="button" onClick={() => setOpen(true)}>Add teammate</button></div>;
  return <form className="teammate-form" onSubmit={submit}>
    <div className="teammate-form-head"><div><p className="eyebrow">New member</p><h2>Add a teammate</h2></div><button className="button button-quiet" type="button" onClick={() => { setOpen(false); setError(''); }}>Cancel</button></div>
    <div className="teammate-grid">
      <label className="form-field" htmlFor="teammate-name"><span>Full name</span><input id="teammate-name" required maxLength={160} value={fullName} onChange={event => setFullName(event.target.value)} autoComplete="name" /></label>
      <label className="form-field" htmlFor="teammate-email"><span>Email</span><input id="teammate-email" type="email" required value={email} onChange={event => setEmail(event.target.value)} autoComplete="off" /></label>
      <label className="form-field" htmlFor="teammate-password"><span>Temporary password</span><input id="teammate-password" type="password" required minLength={12} maxLength={128} value={password} onChange={event => setPassword(event.target.value)} autoComplete="new-password" /><small className="field-hint">At least 12 characters. Share it out of band.</small></label>
      <label className="form-field" htmlFor="teammate-role"><span>RBAC role</span><select id="teammate-role" value={role} onChange={event => setRole(event.target.value as Role)}>{roles.map(value => <option key={value} value={value}>{titleCase(value)}</option>)}</select></label>
      <label className="form-field" htmlFor="teammate-stakeholder"><span>Stakeholder type</span><select id="teammate-stakeholder" value={stakeholderType} onChange={event => setStakeholderType(event.target.value as StakeholderType)}>{stakeholderTypes.map(value => <option key={value} value={value}>{titleCase(value)}</option>)}</select></label>
      <label className="toggle-field" htmlFor="teammate-notifications"><input id="teammate-notifications" type="checkbox" checked={notificationsEnabled} onChange={event => setNotificationsEnabled(event.target.checked)} /><span>Include in feedback email routing</span></label>
    </div>
    {error && <p className="form-error" role="alert">{error}</p>}
    <div className="modal-actions"><button className="button button-primary" type="submit" disabled={busy}>{busy ? 'Creating…' : 'Create teammate'}</button></div>
  </form>;
}

function DevToolsCard({ role }: { role: string }) {
  const [busy, setBusy] = useState<'push' | 'failed-pipeline' | ''>('');
  const [result, setResult] = useState<SampleEventResult | null>(null);
  const [error, setError] = useState('');
  const isLocalHost = ['localhost', '127.0.0.1'].includes(window.location.hostname);
  if (!isLocalHost || role !== 'ADMIN') return null;

  async function send(kind: 'push' | 'failed-pipeline') {
    setBusy(kind); setError(''); setResult(null);
    try { setResult(await api.sampleGitHubEvent(kind)); }
    catch (problem) { setError(problem instanceof Error ? problem.message : 'The sample event could not be queued.'); }
    finally { setBusy(''); }
  }

  return <section className="section-card glass-card">
    <div className="section-heading"><div><p className="eyebrow">Developer tools</p><h2>Send a sample GitHub event</h2></div><span className="record-chip">Local development only</span></div>
    <p className="section-copy">Queues a signed-schema GitHub payload through the real webhook ingestion path so the worker, receipts and audit trail can be exercised without a tunnel. Requires <code>DEV_SAMPLE_EVENTS=true</code> on the API.</p>
    <div className="modal-actions"><button className="button button-secondary" type="button" disabled={busy !== ''} onClick={() => void send('push')}>{busy === 'push' ? 'Queuing…' : 'Send push event'}</button><button className="button button-quiet" type="button" disabled={busy !== ''} onClick={() => void send('failed-pipeline')}>{busy === 'failed-pipeline' ? 'Queuing…' : 'Send failed pipeline event'}</button></div>
    {error && <p className="form-error" role="alert">{error}</p>}
    {result && <div className="notice notice-info" role="status"><p>Queued <strong>{result.eventType}</strong> as <code>{result.deliveryId}</code>. Duplicate: {String(result.duplicate)}.</p></div>}
  </section>;
}

function PageHeader({ eyebrow, title, description, action }: { eyebrow: string; title: string; description: string; action?: ReactNode }) {
  return <div className="page-heading"><div><p className="eyebrow">{eyebrow}</p><h1>{title}</h1><p className="page-description">{description}</p></div>{action && <div className="page-heading-action">{action}</div>}</div>;
}

function LoadingState({ label = 'Loading workspace data…' }: { label?: string }) {
  return <div className="state-card" role="status"><span className="loading-mark" aria-hidden="true" /><span>{label}</span></div>;
}

function EmptyState({ title, detail, action }: { title: string; detail: string; action?: ReactNode }) {
  return <div className="empty-panel"><span className="empty-symbol" aria-hidden="true">◇</span><h3>{title}</h3><p>{detail}</p>{action}</div>;
}

function ErrorState({ message, retry }: { message: string; retry: () => void }) {
  return <div className="notice notice-error" role="alert"><div><strong>We couldn’t load this view.</strong><p>{message}</p></div><button className="button button-quiet" type="button" onClick={retry}>Try again</button></div>;
}

function MetricCard({ label, value, note, glyph }: { label: string; value: string | number; note: string; glyph: string }) {
  return <article className="metric-card glass-card"><div className="metric-top"><span className="metric-label">{label}</span><span className="metric-glyph" aria-hidden="true">{glyph}</span></div><strong className="metric-value">{value}</strong><span className="metric-note">{note}</span></article>;
}

function StatusPill({ status }: { status: string }) {
  const tone = status === 'SENT' || status === 'ANSWERED' ? 'positive' : status === 'FAILED' || status === 'EXPIRED' ? 'negative' : status === 'PENDING' || status === 'RETRYING' ? 'pending' : 'neutral';
  return <span className={`status-pill ${tone}`}><span className="status-pill-dot" aria-hidden="true" />{titleCase(status)}</span>;
}

function PublicFeedbackPage({ token }: { token: string }) {
  const [feedback, setFeedback] = useState<PublicFeedback | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [rating, setRating] = useState<number | null>(null);
  const [category, setCategory] = useState<FeedbackCategory>('QUALITY');
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [submitted, setSubmitted] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    async function loadFeedback() {
      try {
        const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}`, { signal: controller.signal, headers: { Accept: 'application/json' } });
        if (!response.ok) throw new Error(response.status === 404 ? 'This feedback link is invalid or no longer available.' : 'We could not load this feedback link. Please try again.');
        setFeedback(await response.json() as PublicFeedback);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setLoadError(error instanceof Error ? error.message : 'We could not load this feedback link.');
      } finally { if (!controller.signal.aborted) setLoading(false); }
    }
    void loadFeedback();
    return () => controller.abort();
  }, [token]);

  async function submitFeedback(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (rating === null) { setSubmitError('Choose a rating before submitting.'); return; }
    setSubmitting(true); setSubmitError('');
    try {
      const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}/response`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ rating, category, comment: comment.trim() || null }),
      });
      if (response.status === 410) { setFeedback(current => current ? { ...current, state: 'EXPIRED' } : current); throw new Error('This feedback link has expired and can no longer be used.'); }
      if (response.status === 409) { setFeedback(current => current ? { ...current, state: 'ANSWERED' } : current); throw new Error('Feedback has already been submitted for this link.'); }
      if (!response.ok) throw new Error('Your feedback could not be submitted. Please try again.');
      setSubmitted(true);
    } catch (error) { setSubmitError(error instanceof Error ? error.message : 'Your feedback could not be submitted.'); }
    finally { setSubmitting(false); }
  }

  const expiryDate = feedback?.expiresAt ? formatDate(feedback.expiresAt, { year: 'numeric', month: 'long', day: 'numeric' }) : null;
  const isComplete = submitted || feedback?.state === 'ANSWERED';
  const isExpired = feedback?.state === 'EXPIRED';

  return <main className="app-shell feedback-shell">
    <header className="topbar glass-card"><a className="brand" href="/" aria-label="Release-Trace home"><span className="brand-mark" aria-hidden="true">RT</span><span><span className="brand-name">Release-Trace</span><span className="brand-caption">Evidence, from commit to report</span></span></a><span className="environment-tag"><span className="status-dot" /> Stakeholder feedback</span></header>
    <section className="feedback-layout" aria-labelledby="feedback-title">
      <div className="feedback-intro"><p className="eyebrow">Your perspective matters</p><h1 id="feedback-title">Help us make<br /><em>the next release better.</em></h1><p className="feedback-lede">A few thoughtful answers help the team understand what worked and where delivery can improve.</p></div>
      <section className="glass-card feedback-card" aria-live="polite">
        {loading && <div className="feedback-message"><span className="feedback-spinner" aria-hidden="true" /><p>Loading your feedback link…</p></div>}
        {!loading && loadError && <div className="feedback-message feedback-error" role="alert"><p className="eyebrow">Link unavailable</p><h2>We couldn’t open this request.</h2><p>{loadError}</p></div>}
        {!loading && !loadError && feedback && isExpired && <div className="feedback-message"><p className="eyebrow">Request closed</p><h2>This feedback link has expired.</h2><p>The link is no longer accepting responses. Please contact the release team if you still need to share feedback.</p></div>}
        {!loading && !loadError && feedback && isComplete && !isExpired && <div className="feedback-message feedback-success"><p className="eyebrow">Thank you</p><h2>Your feedback is recorded.</h2><p>Your response has been submitted successfully. This one-time link can’t be used again.</p></div>}
        {!loading && !loadError && feedback && feedback.state === 'OPEN' && !submitted && <>
          <div className="feedback-release"><span className="release-label">Release</span><strong>{feedback.releaseId}</strong>{expiryDate && <span className="expiry-note">Link expires {expiryDate}</span>}</div>
          <p className="release-summary">{feedback.summary}</p>
          <form className="feedback-form" onSubmit={submitFeedback}>
            <fieldset className="rating-fieldset"><legend>How would you rate this release experience?</legend><p className="field-hint">Choose a score from 1 (needs work) to 5 (excellent).</p><div className="rating-options" role="radiogroup" aria-label="Rating from 1 to 5">{[1, 2, 3, 4, 5].map(value => <button className={`rating-option${rating === value ? ' is-selected' : ''}`} key={value} type="button" role="radio" aria-checked={rating === value} aria-label={`${value} out of 5`} onClick={() => { setRating(value); setSubmitError(''); }}>{value}</button>)}</div><div className="rating-scale" aria-hidden="true"><span>Needs work</span><span>Excellent</span></div></fieldset>
            <label className="form-field" htmlFor="feedback-category"><span>What area best describes your feedback?</span><select id="feedback-category" value={category} onChange={event => setCategory(event.target.value as FeedbackCategory)}>{feedbackCategories.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}</select></label>
            <label className="form-field" htmlFor="feedback-comment"><span>Anything else you’d like us to know? <small>Optional</small></span><textarea id="feedback-comment" value={comment} onChange={event => setComment(event.target.value)} maxLength={1000} rows={4} placeholder="Share a note with the team…" /><span className="character-count">{comment.length}/1000</span></label>
            {submitError && <p className="form-error" role="alert">{submitError}</p>}<button className="feedback-submit" type="submit" disabled={submitting}>{submitting ? 'Submitting…' : 'Submit feedback'}</button><p className="privacy-note">Your response is linked to this release for the organization that invited you. Don’t include passwords or private credentials.</p>
          </form>
        </>}
      </section>
    </section>
    <footer className="footer"><span>RELEASE-TRACE</span><span>One-time feedback link</span></footer>
  </main>;
}

function LoginPage({ onAuthenticated }: { onAuthenticated: (session: AuthResponse) => void }) {
  const [registering, setRegistering] = useState(false);
  const [organization, setOrganization] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [stakeholderType, setStakeholderType] = useState<StakeholderType>('DEVELOPER');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const session = registering
        ? await api.register(organization.trim(), fullName.trim(), email.trim(), password, stakeholderType)
        : await api.login(email.trim(), password);
      onAuthenticated(session);
    } catch (problem) { setError(problem instanceof Error ? problem.message : 'Authentication failed. Please try again.'); }
    finally { setBusy(false); }
  }

  return <main className="login-layout"><ThemeToggle />
    <section className="login-story"><a className="brand brand-dark" href="/" aria-label="Release-Trace"><span className="brand-mark" aria-hidden="true">RT</span><span><span className="brand-name">Release-Trace</span><span className="brand-caption">Evidence, from commit to report</span></span></a><div className="login-story-copy"><p className="eyebrow">Release intelligence</p><h1>Every release has a story.<br /><em>Keep its evidence together.</em></h1><p>Bring delivery records, evidence, and stakeholder feedback into one calm workspace.</p></div><div className="login-story-foot"><span>01 / TRACE</span><span>Built for clear release records</span></div></section>
    <section className="login-panel-wrap"><div className="glass-card login-panel"><p className="eyebrow">{registering ? 'Start a workspace' : 'Welcome back'}</p><h2>{registering ? 'Create your account.' : 'Sign in to continue.'}</h2><p className="login-subtitle">{registering ? 'Set up your organization and begin with an evidence-ready workspace.' : 'Your release record is waiting where you left it.'}</p>
      <form className="login-form" onSubmit={submit}>
        {registering && <><label className="form-field" htmlFor="organization-name"><span>Organization</span><input id="organization-name" required maxLength={160} value={organization} onChange={event => setOrganization(event.target.value)} autoComplete="organization" /></label><label className="form-field" htmlFor="full-name"><span>Your name</span><input id="full-name" required maxLength={160} value={fullName} onChange={event => setFullName(event.target.value)} autoComplete="name" /></label></>}
        <label className="form-field" htmlFor="login-email"><span>Email address</span><input id="login-email" type="email" required value={email} onChange={event => setEmail(event.target.value)} autoComplete="email" /></label>
        <label className="form-field" htmlFor="login-password"><span>Password</span><input id="login-password" type="password" required minLength={registering ? 12 : undefined} maxLength={128} value={password} onChange={event => setPassword(event.target.value)} autoComplete={registering ? 'new-password' : 'current-password'} /></label>
        {registering && <label className="form-field" htmlFor="stakeholder-type"><span>Stakeholder type</span><select id="stakeholder-type" value={stakeholderType} onChange={event => setStakeholderType(event.target.value as StakeholderType)}>{stakeholderTypes.map(value => <option key={value} value={value}>{titleCase(value)}</option>)}</select></label>}
        {error && <p className="form-error" role="alert">{error}</p>}
        <button className="button button-primary button-wide" type="submit" disabled={busy}>{busy ? 'Please wait…' : registering ? 'Create workspace' : 'Sign in'}</button>
      </form>
      <p className="login-switch">{registering ? 'Already have an account?' : 'New to Release-Trace?'} <button className="text-button" type="button" onClick={() => { setRegistering(!registering); setError(''); }}>{registering ? 'Sign in' : 'Create a workspace'}</button></p>
      <p className="privacy-note">Access is protected by your organization’s account. Never share your password or access tokens.</p>
    </div><span className="login-footer">Private workspace · Tenant-scoped records</span></section>
  </main>;
}

function DashboardPage({ onOpenRelease, onAllReleases }: { onOpenRelease: (releaseId: string) => void; onAllReleases: () => void }) {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [releases, setReleases] = useState<Release[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let active = true; setLoading(true); setError('');
    Promise.all([api.dashboard(), api.releases()]).then(([metrics, list]) => { if (active) { setSummary(metrics); setReleases(list); } })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Dashboard data is unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [attempt]);
  return <>
    <PageHeader eyebrow="Your workspace" title="The release signal." description="An honest view of what has been recorded across your organization." action={<button className="button button-secondary" type="button" onClick={onAllReleases}>View release ledger <span aria-hidden="true">↗</span></button>} />
    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}
    {loading ? <LoadingState /> : summary && <>
      <div className="metrics-grid">
        <MetricCard label="Release records" value={summary.releaseCount} note="Recorded in this workspace" glyph="↗" />
        <MetricCard label="Evidence items" value={summary.evidenceCount} note="Append-only records" glyph="◇" />
        <MetricCard label="Emails sent" value={summary.emailsSent} note={`${summary.emailsFailed} failed attempts recorded`} glyph="✉" />
        <MetricCard label="Feedback rating" value={summary.averageFeedbackRating == null ? '—' : `${summary.averageFeedbackRating.toFixed(1)} / 5`} note={summary.feedbackResponseCount ? `${summary.feedbackResponseCount} real responses` : 'No responses recorded yet'} glyph="◌" />
      </div>
      <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Release ledger</p><h2>Recently recorded</h2></div><button className="text-button" type="button" onClick={onAllReleases}>All releases <span aria-hidden="true">→</span></button></div>
        {releases.length === 0 ? <EmptyState title="No release records yet" detail="A release will appear here after a real authenticated release record is created. Nothing is invented to fill this space." /> : <ReleaseTable releases={releases.slice(0, 6)} onOpen={onOpenRelease} />}
      </section>
      <p className="data-footnote"><span className="footnote-dot" /> Metrics reflect persisted API records. No lifecycle status is inferred where the backend has none.</p>
    </>}
  </>;
}

function ReleaseTable({ releases, onOpen }: { releases: Release[]; onOpen: (id: string) => void }) {
  return <div className="table-wrap"><table className="data-table"><thead><tr><th>Release</th><th>Repository</th><th>Provider</th><th>Commit</th><th>Recorded</th><th><span className="sr-only">Open</span></th></tr></thead><tbody>{releases.map(release => <tr key={release.id}><td><button className="table-link" type="button" onClick={() => onOpen(release.releaseId)}>{release.releaseId}</button></td><td>{release.repository}</td><td><span className="provider-tag">{displayProvider(release.provider)}</span></td><td><code>{shortSha(release.commitSha)}</code></td><td>{formatDate(release.createdAt)}</td><td><button className="icon-button" type="button" aria-label={`Open release ${release.releaseId}`} onClick={() => onOpen(release.releaseId)}>↗</button></td></tr>)}</tbody></table></div>;
}

function ReleasesPage({ onOpenRelease }: { onOpenRelease: (releaseId: string) => void }) {
  const [releases, setReleases] = useState<Release[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0);
  useEffect(() => { let active = true; setLoading(true); setError(''); api.releases().then(value => { if (active) setReleases(value); }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Release records are unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt]);
  return <><PageHeader eyebrow="Release ledger" title="Recorded releases." description="This list contains persisted records visible to your authenticated organization." />{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState /> : releases.length === 0 ? <EmptyState title="The ledger is empty" detail="No release records are available for this organization yet." /> : <section className="section-card glass-card"><ReleaseTable releases={releases} onOpen={onOpenRelease} /></section>}</>;
}

function ReleaseDetailPage({ releaseId, onBack }: { releaseId: string; onBack: () => void }) {
  const [release, setRelease] = useState<Release | null>(null); const [evidence, setEvidence] = useState<Evidence[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0);
  useEffect(() => { let active = true; setLoading(true); setError(''); Promise.all([api.release(releaseId), api.evidence(releaseId)]).then(([record, items]) => { if (active) { setRelease(record); setEvidence(items); } }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Release details are unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [releaseId, attempt]);
  return <><button className="back-link" type="button" onClick={onBack}>← Back to releases</button>{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState label="Loading release and evidence…" /> : release && <>
    <PageHeader eyebrow="Release record" title={release.releaseId} description={`${release.repository} · ${displayProvider(release.provider)}`} />
    <section className="detail-grid"><article className="section-card glass-card release-facts"><div className="section-heading"><div><p className="eyebrow">Recorded metadata</p><h2>Release facts</h2></div><span className="record-chip">Persisted record</span></div><dl className="fact-list"><div><dt>Repository</dt><dd>{release.repository}</dd></div><div><dt>Provider</dt><dd>{displayProvider(release.provider)}</dd></div><div><dt>Commit SHA</dt><dd><code className="break-code">{release.commitSha}</code></dd></div><div><dt>Pipeline ID</dt><dd>{release.pipelineId}</dd></div><div><dt>Recorded at</dt><dd>{formatDate(release.createdAt)}</dd></div></dl><p className="data-footnote">A lifecycle status is not stored on this release record, so none is displayed.</p></article>
    <article className="section-card glass-card evidence-panel"><div className="section-heading"><div><p className="eyebrow">Evidence chain</p><h2>{evidence.length} {evidence.length === 1 ? 'item' : 'items'}</h2></div><span className="hash-mark" aria-hidden="true">#</span></div>{evidence.length === 0 ? <EmptyState title="No evidence attached" detail="Evidence will appear when a pipeline or an authorized user submits a real evidence record." /> : <div className="evidence-list">{evidence.map(item => <EvidenceCard key={item.id} item={item} />)}</div>}</article></section>
  </>}</>;
}

function EvidenceCard({ item }: { item: Evidence }) {
  let formattedPayload: string;
  try { formattedPayload = JSON.stringify(JSON.parse(item.payloadJson) as unknown, null, 2); } catch { formattedPayload = item.payloadJson; }
  return <details className="evidence-card"><summary><span className="evidence-type">{titleCase(item.type)}</span><span className="evidence-version">v{item.evidenceVersion}</span><time>{formatDate(item.collectedAt)}</time></summary><div className="evidence-meta"><span>Source: {item.source} · {item.sourceIdentifier}</span><span>SHA-256: <code>{item.sha256Checksum}</code></span></div><pre className="evidence-payload">{formattedPayload}</pre></details>;
}

function FeedbackPage({ role, onOpenRelease }: { role: string; onOpenRelease: (id: string) => void }) {
  const [summary, setSummary] = useState<FeedbackSummary | null>(null); const [releases, setReleases] = useState<Release[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0); const [pendingRelease, setPendingRelease] = useState(''); const [sending, setSending] = useState(false); const [notice, setNotice] = useState('');
  useEffect(() => { if (role !== 'ADMIN') { setLoading(false); return; } let active = true; setLoading(true); setError(''); Promise.all([api.feedbackSummary(), api.releases()]).then(([result, records]) => { if (active) { setSummary(result); setReleases(records); } }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Feedback data is unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt, role]);
  async function confirmRequest() { if (!pendingRelease) return; setSending(true); setNotice(''); try { const result = await api.requestFeedback(pendingRelease); setNotice(`${result.requested} requests created; ${result.emailSent} sent and ${result.emailFailed} failed. ${result.alreadyActive} recipients already had an active or answered request.`); setPendingRelease(''); } catch (problem) { setNotice(problem instanceof Error ? problem.message : 'The request could not be sent.'); } finally { setSending(false); } }
  if (role !== 'ADMIN') return <><PageHeader eyebrow="Stakeholder voice" title="Feedback." description="Feedback summaries and request delivery are restricted to workspace administrators." /><EmptyState title="Admin access required" detail="Your role can use the rest of the workspace, but cannot view organization-wide feedback or send requests." /></>;
  return <><PageHeader eyebrow="Stakeholder voice" title="Feedback, from the people who ship." description="Summaries are calculated from actual one-time feedback responses in this organization." />{notice && <div className="notice notice-info" role="status"><p>{notice}</p><button className="icon-button" type="button" aria-label="Dismiss notification" onClick={() => setNotice('')}>×</button></div>}{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState /> : summary && <>
    <div className="metrics-grid feedback-metrics"><MetricCard label="Average rating" value={summary.responseCount ? `${summary.averageRating.toFixed(1)} / 5` : '—'} note={summary.responseCount ? `${summary.responseCount} completed responses` : 'No feedback responses yet'} glyph="◌" /><MetricCard label="Responses" value={summary.responseCount} note="One-time links answered" glyph="↙" /><MetricCard label="Releases with responses" value={summary.perRelease.length} note="Distinct release records" glyph="↗" /><MetricCard label="Reported categories" value={summary.mostReportedCategories.length} note="Categories with real answers" glyph="⌁" /></div>
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Release response</p><h2>Feedback by release</h2></div></div>{summary.perRelease.length === 0 ? <EmptyState title="No responses to summarize" detail="When a stakeholder completes a feedback request, the real response will appear here." /> : <div className="feedback-release-list">{summary.perRelease.map(item => <div className="feedback-release-row" key={item.releaseId}><button className="table-link" type="button" onClick={() => onOpenRelease(item.releaseId)}>{item.releaseId}</button><span>{item.averageRating.toFixed(1)} / 5</span><span>{item.responseCount} {item.responseCount === 1 ? 'response' : 'responses'}</span></div>)}</div>}</section>
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Request feedback</p><h2>Choose a recorded release</h2></div></div>{releases.length === 0 ? <EmptyState title="No releases available" detail="A feedback request must be linked to a real release record." /> : <div className="request-release-list">{releases.slice(0, 12).map(item => <div className="request-release-row" key={item.id}><div><strong>{item.releaseId}</strong><span>{item.repository} · {formatDate(item.createdAt)}</span></div><button className="button button-secondary" type="button" onClick={() => setPendingRelease(item.releaseId)}>Review send</button></div>)}</div>}</section>
    {pendingRelease && <div className="modal-backdrop" role="presentation" onMouseDown={event => { if (event.target === event.currentTarget && !sending) setPendingRelease(''); }}><section className="confirm-modal glass-card" role="dialog" aria-modal="true" aria-labelledby="confirm-email-title"><p className="eyebrow">External email action</p><h2 id="confirm-email-title">Send real feedback requests?</h2><p>This creates one-time links for notification-enabled stakeholders on release <strong>{pendingRelease}</strong>. The API will attempt SMTP delivery. No message is sent until you confirm.</p><div className="modal-actions"><button className="button button-quiet" type="button" disabled={sending} onClick={() => setPendingRelease('')}>Cancel</button><button className="button button-primary" type="button" disabled={sending} onClick={() => void confirmRequest()}>{sending ? 'Sending…' : 'Confirm and send'}</button></div></section></div>}
  </>}</>;
}

function EmailsPage({ role }: { role: string }) {
  const [summary, setSummary] = useState<EmailSummary | null>(null); const [deliveries, setDeliveries] = useState<EmailDelivery[]>([]); const [users, setUsers] = useState<UserSummary[]>([]); const [releases, setReleases] = useState<Release[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0); const [releaseId, setReleaseId] = useState(''); const [userId, setUserId] = useState(''); const [preview, setPreview] = useState<EmailPreview | null>(null); const [previewBusy, setPreviewBusy] = useState(false); const [previewError, setPreviewError] = useState('');
  useEffect(() => { if (role !== 'ADMIN') { setLoading(false); return; } let active = true; setLoading(true); setError(''); Promise.all([api.emailSummary(), api.emailDeliveries(), api.users(), api.releases()]).then(([metrics, rows, team, records]) => { if (active) { setSummary(metrics); setDeliveries(rows); setUsers(team); setReleases(records); setReleaseId(current => current || records[0]?.releaseId || ''); setUserId(current => current || team.find(user => user.stakeholderType)?.id || ''); } }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Email delivery data is unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt, role]);
  async function loadPreview() { if (!releaseId || !userId) return; setPreviewBusy(true); setPreviewError(''); setPreview(null); try { setPreview(await api.emailPreview(releaseId, userId)); } catch (problem) { setPreviewError(problem instanceof Error ? problem.message : 'The preview could not be generated.'); } finally { setPreviewBusy(false); } }
  if (role !== 'ADMIN') return <><PageHeader eyebrow="Delivery activity" title="Email activity." description="Delivery history and message previews are restricted to administrators." /><EmptyState title="Admin access required" detail="Email activity contains recipient routing information and is available only to administrators." /></>;
  return <><PageHeader eyebrow="Delivery activity" title="Email, without guesswork." description="Delivery counts and history are read from persisted attempts; preview content comes from the real release and stakeholder template." />{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState /> : summary && <>
    <div className="metrics-grid email-metrics"><MetricCard label="Attempts" value={summary.total} note="Persisted delivery attempts" glyph="✉" /><MetricCard label="Sent" value={summary.sent} note="Marked sent by SMTP client" glyph="✓" /><MetricCard label="Failed" value={summary.failed} note="Persisted failures" glyph="!" /><MetricCard label="Pending / retrying" value={summary.pending + summary.retrying} note={`${summary.pending} pending · ${summary.retrying} retrying`} glyph="◷" /></div>
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Message preview</p><h2>Preview from real records</h2></div></div>{releases.length === 0 || users.length === 0 ? <EmptyState title="Preview unavailable" detail="A release and stakeholder must exist in this organization before a real message preview can be generated." /> : <><div className="preview-controls"><label className="form-field" htmlFor="preview-release"><span>Release</span><select id="preview-release" value={releaseId} onChange={event => { setReleaseId(event.target.value); setPreview(null); }}>{releases.map(item => <option key={item.id} value={item.releaseId}>{item.releaseId} · {item.repository}</option>)}</select></label><label className="form-field" htmlFor="preview-recipient"><span>Stakeholder</span><select id="preview-recipient" value={userId} onChange={event => { setUserId(event.target.value); setPreview(null); }}>{users.filter(item => item.stakeholderType).map(item => <option key={item.id} value={item.id}>{item.fullName} · {titleCase(item.stakeholderType)}</option>)}</select></label><button className="button button-primary" type="button" onClick={() => void loadPreview()} disabled={previewBusy}>{previewBusy ? 'Preparing…' : 'Generate preview'}</button></div>{previewError && <p className="form-error" role="alert">{previewError}</p>}{preview && <article className="email-preview"><div className="preview-envelope"><span className="eyebrow">To</span><strong>{preview.recipientHint}</strong><span>{titleCase(preview.stakeholderType)} {preview.notificationsEnabled ? '· notifications enabled' : '· notifications disabled'}</span></div><div className="preview-subject"><span className="eyebrow">Subject</span><strong>{preview.subject}</strong></div><pre>{preview.body}</pre><p className="preview-note">Preview only. The single-use link is shown as a placeholder; this action does not send an email.</p></article>}</>}</section>
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Latest records</p><h2>Delivery history</h2></div></div>{deliveries.length === 0 ? <EmptyState title="No delivery attempts yet" detail="A persisted attempt will appear after an administrator requests stakeholder feedback." /> : <div className="table-wrap"><table className="data-table"><thead><tr><th>Release</th><th>Recipient</th><th>Subject</th><th>Status</th><th>Attempt</th><th>Created</th></tr></thead><tbody>{deliveries.map(item => <tr key={item.id}><td>{item.releaseId}</td><td>{item.recipientHint}</td><td>{item.subject}</td><td><StatusPill status={item.deliveryStatus} /></td><td>{item.attemptNumber}</td><td>{formatDate(item.createdAt)}</td></tr>)}</tbody></table></div>}</section>
  </>}</>;
}

function TeamPage({ user, onUserUpdated }: { user: UserSummary; onUserUpdated: (updated: UserSummary) => void }) {
  const [users, setUsers] = useState<UserSummary[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0); const [saving, setSaving] = useState(''); const [notice, setNotice] = useState('');
  useEffect(() => { let active = true; setLoading(true); setError(''); api.users().then(list => { if (active) setUsers(list); }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Team members are unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt]);
  async function toggle(member: UserSummary) { setSaving(member.id); setNotice(''); try { const updated = await api.updateNotifications(member.id, !member.notificationsEnabled); setUsers(current => current.map(item => item.id === updated.id ? updated : item)); if (updated.id === user.id) onUserUpdated(updated); } catch (problem) { setNotice(problem instanceof Error ? problem.message : 'The routing preference could not be updated.'); } finally { setSaving(''); } }
  return <><PageHeader eyebrow="People & routing" title="The people behind delivery." description="Team records are tenant-scoped. Notification routing is changed only through the ADMIN API." />{notice && <div className="notice notice-error" role="alert"><p>{notice}</p></div>}{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState /> : <section className="section-card glass-card"><AddTeammateForm canManage={user.role === 'ADMIN'} onCreated={member => setUsers(current => [...current, member])} />{users.length === 0 ? <EmptyState title="No team members found" detail="No users are visible in this organization." /> : <div className="team-list">{users.map(member => <article className="team-row" key={member.id}><div className="avatar-mark" aria-hidden="true">{member.fullName.trim().split(/\s+/).slice(0, 2).map(part => part[0]?.toUpperCase()).join('')}</div><div className="team-identity"><strong>{member.fullName}</strong><span>{member.email}</span></div><span className="role-chip">{titleCase(member.role)}</span><span className="stakeholder-chip">{titleCase(member.stakeholderType)}</span><label className="toggle-control"><input type="checkbox" checked={member.notificationsEnabled} disabled={user.role !== 'ADMIN' || saving === member.id} onChange={() => void toggle(member)} aria-label={`Enable notifications for ${member.fullName}`} /><span className="toggle-track" aria-hidden="true" /><span className="toggle-label">{saving === member.id ? 'Saving…' : member.notificationsEnabled ? 'Routed' : 'Muted'}</span></label></article>)}</div>}<p className="data-footnote">Only administrators can change notification routing. The server re-checks organization ownership for every update.</p></section>}</>;
}

function AuditPage({ role }: { role: string }) {
  const [events, setEvents] = useState<AuditEvent[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0);
  useEffect(() => { if (role !== 'ADMIN') { setLoading(false); return; } let active = true; setLoading(true); setError(''); api.auditEvents().then(list => { if (active) setEvents(list); }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Audit events are unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt, role]);
  if (role !== 'ADMIN') return <><PageHeader eyebrow="Workspace history" title="Audit trail." description="The event feed is administrator-only and derives from tenant-owned records." /><EmptyState title="Admin access required" detail="Your current role cannot view the organization-wide audit feed." /></>;
  return <><PageHeader eyebrow="Workspace history" title="A record of what happened." description="Events are assembled from tenant-scoped release, evidence, feedback, and email records. Global webhook receipts are intentionally excluded." />{error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}{loading ? <LoadingState /> : events.length === 0 ? <EmptyState title="No audit events yet" detail="Real events will appear when tenant-owned records are created. No sample history is shown." /> : <section className="section-card glass-card"><ol className="audit-list">{events.map((event, index) => <li className="audit-row" key={`${event.eventType}-${event.releaseId}-${event.occurredAt}-${index}`}><span className="audit-timeline-mark" aria-hidden="true" /><div className="audit-main"><div><StatusPill status={event.eventType} /><strong>{event.releaseId}</strong></div><p>{event.details}</p></div><time>{formatDate(event.occurredAt)}</time></li>)}</ol></section>}</>;
}

function SettingsPage({ user }: { user: UserSummary }) {
  const [integrations, setIntegrations] = useState<IntegrationStatus | null>(null); const [loading, setLoading] = useState(user.role === 'ADMIN'); const [error, setError] = useState(''); const [attempt, setAttempt] = useState(0); const [density, setDensity] = useState<'comfortable' | 'compact'>('comfortable');
  const preferenceKey = `release-trace:appearance:${user.id}`;
  useEffect(() => { try { const saved = window.localStorage.getItem(preferenceKey); if (saved === 'comfortable' || saved === 'compact') setDensity(saved); } catch { /* Browser storage can be disabled; keep the safe default. */ } }, [preferenceKey]);
  useEffect(() => { if (user.role !== 'ADMIN') { setLoading(false); return; } let active = true; setLoading(true); setError(''); api.integrationStatus().then(data => { if (active) setIntegrations(data); }).catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Integration status is unavailable.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [attempt, user.role]);
  function changeDensity(next: 'comfortable' | 'compact') { setDensity(next); try { window.localStorage.setItem(preferenceKey, next); } catch { /* Preference remains active for this page only. */ } }
  const items: { label: string; configured: boolean }[] = integrations ? [
    { label: 'GitHub webhook secret', configured: integrations.githubWebhookConfigured },
    { label: 'GitLab webhook token', configured: integrations.gitlabWebhookConfigured },
    { label: 'SMTP host', configured: integrations.smtpHostConfigured },
    { label: 'SMTP credentials', configured: integrations.smtpCredentialsConfigured },
  ] : [];
  return <><PageHeader eyebrow="Workspace preferences" title="Settings, kept safe." description="Personal appearance preferences stay on this browser. Integration secrets are never returned by the settings API." />
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Appearance</p><h2>Your reading comfort</h2></div><span className="record-chip">This browser only</span></div><p className="section-copy">This preference is stored locally under your account ID. It does not contain credentials or alter release data.</p><div className="density-options" role="group" aria-label="Content density"><button className={`density-option${density === 'comfortable' ? ' selected' : ''}`} type="button" aria-pressed={density === 'comfortable'} onClick={() => changeDensity('comfortable')}><strong>Comfortable</strong><span>More breathing room</span></button><button className={`density-option${density === 'compact' ? ' selected' : ''}`} type="button" aria-pressed={density === 'compact'} onClick={() => changeDensity('compact')}><strong>Compact</strong><span>More on each screen</span></button></div></section>
    <section className="section-card glass-card"><div className="section-heading"><div><p className="eyebrow">Integrations</p><h2>Configuration readiness</h2></div><span className="read-only-chip">Read-only status</span></div><p className="section-copy">Only configured / not configured booleans are exposed. To rotate a secret, change the deployment environment and restart the service; this UI cannot read or edit secret values.</p>{user.role !== 'ADMIN' ? <EmptyState title="Admin access required" detail="Integration readiness is restricted to administrators." /> : error ? <ErrorState message={error} retry={() => setAttempt(value => value + 1)} /> : loading ? <LoadingState label="Checking configured state…" /> : <div className="integration-grid">{items.map(item => <div className="integration-row" key={item.label}><span className="integration-mark" aria-hidden="true">{item.label.startsWith('GitHub') ? 'GH' : item.label.startsWith('GitLab') ? 'GL' : 'MX'}</span><div><strong>{item.label}</strong><span>Secret values are write-only outside this view</span></div><StatusPill status={item.configured ? 'CONFIGURED' : 'NOT_CONFIGURED'} /></div>)}</div>}</section>
    <DevToolsCard role={user.role} />
    <section className="section-card glass-card account-card"><div><p className="eyebrow">Account</p><h2>{user.fullName}</h2><p>{user.email} · {titleCase(user.role)} · {titleCase(user.stakeholderType)}</p></div><span className="record-chip">Organization-scoped</span></section>
  </>;
}

function WorkspaceApp({ user, onUserUpdated, onLogout, navigate, route }: { user: UserSummary; onUserUpdated: (updated: UserSummary) => void; onLogout: () => void; navigate: (path: string) => void; route: Route }) {
  const screen = route.screen;
  const path = screen === 'release-detail' && route.releaseId ? `/releases/${encodeURIComponent(route.releaseId)}` : pathForScreen(screen);
  return <div className="workspace" data-density={readDensity(user.id)}>
    <aside className="sidebar"><a className="brand sidebar-brand" href="/dashboard" onClick={event => { event.preventDefault(); navigate('/dashboard'); }}><span className="brand-mark" aria-hidden="true">RT</span><span><span className="brand-name">Release-Trace</span><span className="brand-caption">Evidence workspace</span></span></a>
      <div className="workspace-switch"><span className="workspace-avatar">{user.fullName.trim().slice(0, 1).toUpperCase()}</span><span><strong>{user.fullName}</strong><small>{titleCase(user.role)} workspace</small></span><span className="switch-chevron" aria-hidden="true">⌄</span></div>
      <p className="nav-caption">WORKSPACE</p><nav className="main-nav" aria-label="Workspace navigation">{mainNavigation.filter(item => !item.admin || user.role === 'ADMIN').map(item => <button key={item.path} className={`nav-item${path === item.path || (item.path === '/releases' && screen === 'release-detail') ? ' active' : ''}`} type="button" onClick={() => navigate(item.path)} aria-current={path === item.path ? 'page' : undefined}><span className="nav-glyph" aria-hidden="true">{item.glyph}</span><span>{item.label}</span>{item.path === '/releases' && <span className="nav-count" aria-hidden="true">›</span>}</button>)}</nav>
      <div className="sidebar-bottom"><div className="sidebar-status"><span className="status-dot" /><span>Authenticated session</span></div><button className="nav-item signout-button" type="button" onClick={onLogout}><span className="nav-glyph" aria-hidden="true">⇥</span><span>Sign out</span></button><span className="sidebar-version">RELEASE-TRACE · LOCAL</span></div>
    </aside>
    <div className="main-column"><header className="workspace-topbar"><div className="mobile-brand"><span className="brand-mark" aria-hidden="true">RT</span><span>Release-Trace</span></div><div className="breadcrumbs"><span>Workspace</span><span aria-hidden="true">/</span><strong>{screen === 'release-detail' ? 'Release detail' : screen === 'dashboard' ? 'Overview' : titleCase(screen)}</strong></div>      <ThemeToggle />
      <div className="topbar-user"><span className="online-indicator" /><span>{user.fullName}</span><button className="avatar-button" type="button" aria-label="Open account settings" onClick={() => navigate('/settings')}>{user.fullName.trim().slice(0, 1).toUpperCase()}</button></div></header>
      <main className="page-content" id="main-content">{screen === 'dashboard' && <DashboardPage onOpenRelease={id => navigate(`/releases/${encodeURIComponent(id)}`)} onAllReleases={() => navigate('/releases')} />}{screen === 'releases' && <ReleasesPage onOpenRelease={id => navigate(`/releases/${encodeURIComponent(id)}`)} />}{screen === 'release-detail' && route.releaseId && <ReleaseDetailPage releaseId={route.releaseId} onBack={() => navigate('/releases')} />}{screen === 'feedback' && <FeedbackPage role={user.role} onOpenRelease={id => navigate(`/releases/${encodeURIComponent(id)}`)} />}{screen === 'emails' && <EmailsPage role={user.role} />}{screen === 'team' && <TeamPage user={user} onUserUpdated={onUserUpdated} />}{screen === 'audit' && <AuditPage role={user.role} />}{screen === 'settings' && <SettingsPage user={user} />}</main>
      <footer className="workspace-footer"><span>Release-Trace</span><span>Real records · tenant-scoped access</span></footer>
    </div>
  </div>;
}

function readDensity(userId: string): 'comfortable' | 'compact' {
  try { return window.localStorage.getItem(`release-trace:appearance:${userId}`) === 'compact' ? 'compact' : 'comfortable'; }
  catch { return 'comfortable'; }
}

function App() {
  const [path, setPath] = useState(window.location.pathname);
  const [user, setUser] = useState<UserSummary | null>(null);
  const [sessionLoading, setSessionLoading] = useState(true);
  const feedbackMatch = useMemo(() => path.match(/^\/feedback\/([^/]+)\/?$/), [path]);
  const route = useMemo(() => routeFromPath(path), [path]);

  useEffect(() => {
    const onPopState = () => setPath(window.location.pathname);
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  useEffect(() => {
    let active = true;
    api.refresh().then(session => { if (active) { setAccessToken(session.accessToken); setUser(session.user); } })
      .catch(() => { if (active) { setAccessToken(null); setUser(null); } })
      .finally(() => { if (active) setSessionLoading(false); });
    return () => { active = false; };
  }, []);

  useEffect(() => { applyTheme(initialTheme()); }, []);

  function navigate(nextPath: string) {
    if (window.location.pathname !== nextPath) window.history.pushState({}, '', nextPath);
    setPath(nextPath);
  }
  function onAuthenticated(session: AuthResponse) { setAccessToken(session.accessToken); setUser(session.user); navigate('/dashboard'); }
  async function onLogout() { try { await api.logout(); } catch { /* Clear the local session even if the server is offline. */ } finally { setAccessToken(null); setUser(null); navigate('/'); } }
  function onUserUpdated(updated: UserSummary) { setUser(updated); }

  if (feedbackMatch) {
    let token = feedbackMatch[1];
    try { token = decodeURIComponent(token); } catch { /* The public endpoint will reject an invalid token. */ }
    return <PublicFeedbackPage token={token} />;
  }
  if (sessionLoading) return <main className="session-loading"><span className="loading-mark" aria-hidden="true" /><p>Restoring your secure session…</p></main>;
  if (!user) return <LoginPage onAuthenticated={onAuthenticated} />;
  return <WorkspaceApp user={user} onUserUpdated={onUserUpdated} onLogout={() => void onLogout()} navigate={navigate} route={route} />;
}

export default App;
