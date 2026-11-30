import { useState, type FormEvent } from 'react';
import { api, type AuthResponse, type StakeholderType } from '../api';
import { ThemeSwitch } from '../shell';
import { Icon } from '../ui';

const stakeholderTypes: StakeholderType[] = ['DEVELOPER', 'TESTER', 'SECURITY', 'CLIENT', 'EXECUTIVE', 'LEGAL'];

function pretty(value: string): string {
  return value.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase());
}

export function Login({ onAuthenticated }: { onAuthenticated: (session: AuthResponse) => void }) {
  const [registering, setRegistering] = useState(false);
  const [organization, setOrganization] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [stakeholderType, setStakeholderType] = useState<StakeholderType>('DEVELOPER');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const session = registering
        ? await api.register(organization.trim(), fullName.trim(), email.trim(), password, stakeholderType)
        : await api.login(email.trim(), password);
      onAuthenticated(session);
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'Authentication failed. Please try again.');
    } finally { setBusy(false); }
  }

  return <main className="login">
    <div className="orb orb-rose" aria-hidden="true" />
    <div className="orb orb-orchid" aria-hidden="true" />

    <section className="login-story">
      <a className="side-brand login-brand" href="/" aria-label="Release-Trace">
        <span className="side-brand-mark" aria-hidden="true">RT</span>
        <span className="side-brand-name">Release-Trace</span>
      </a>
      <div className="login-copy">
        <p className="eyebrow">Release intelligence</p>
        <h1>Every release has a story.<br /><em>Keep its evidence together.</em></h1>
        <p>Delivery records, evidence and stakeholder feedback in one calm workspace. Nothing is inferred: missing records stay missing.</p>
      </div>
      <ul className="login-points">
        <li><Icon name="check" size={14} />Tenant-scoped release records</li>
        <li><Icon name="check" size={14} />Append-only evidence with checksums</li>
        <li><Icon name="check" size={14} />One-time stakeholder feedback links</li>
      </ul>
    </section>

    <section className="login-panel-wrap">
      <div className="login-panel card">
        <div className="login-panel-head">
          <h2>{registering ? 'Create your workspace' : 'Sign in'}</h2>
          <ThemeSwitch />
        </div>
        <p className="login-sub">{registering
          ? 'Set up an organization and start with an evidence-ready workspace.'
          : 'Your release record is where you left it.'}</p>
        <form className="login-form" onSubmit={submit}>
          {registering && <>
            <label className="field"><span>Organization</span><input required maxLength={160} value={organization} onChange={event => setOrganization(event.target.value)} autoComplete="organization" /></label>
            <label className="field"><span>Your name</span><input required maxLength={160} value={fullName} onChange={event => setFullName(event.target.value)} autoComplete="name" /></label>
          </>}
          <label className="field"><span>Email</span><input type="email" required value={email} onChange={event => setEmail(event.target.value)} autoComplete="email" /></label>
          <label className="field"><span>Password</span><input type="password" required minLength={registering ? 12 : undefined} maxLength={128} value={password} onChange={event => setPassword(event.target.value)} autoComplete={registering ? 'new-password' : 'current-password'} /></label>
          {registering && <label className="field"><span>Stakeholder type</span>
            <select value={stakeholderType} onChange={event => setStakeholderType(event.target.value as StakeholderType)}>
              {stakeholderTypes.map(value => <option key={value} value={value}>{pretty(value)}</option>)}
            </select>
          </label>}
          {error && <p className="form-error" role="alert">{error}</p>}
          <button className="btn btn-primary btn-wide" type="submit" disabled={busy}>{busy ? 'Please wait…' : registering ? 'Create workspace' : 'Sign in'}</button>
        </form>
        <p className="login-switch">
          {registering ? 'Already have an account?' : 'New to Release-Trace?'}{' '}
          <button className="link-btn" type="button" onClick={() => { setRegistering(!registering); setError(''); }}>{registering ? 'Sign in' : 'Create a workspace'}</button>
        </p>
        <p className="data-note">Access is protected by your organization’s account. Never share your password or access tokens.</p>
      </div>
      <span className="login-foot">Private workspace · Tenant-scoped records</span>
    </section>
  </main>;
}
