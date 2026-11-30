import { useEffect, useState, type FormEvent } from 'react';
import { api, type Role, type StakeholderType, type UserSummary } from '../api';
import { useAppearance } from '../appearance';
import { Avatar, Card, CardHead, EmptyState, ErrorState, LoadingBlock, PageHead, StatusChip, Toggle, stagger } from '../ui';

const roles: Role[] = ['ADMIN', 'DEVELOPER', 'SECURITY', 'CLIENT', 'VIEWER'];
const stakeholderTypes: StakeholderType[] = ['DEVELOPER', 'TESTER', 'SECURITY', 'CLIENT', 'EXECUTIVE', 'LEGAL'];

function pretty(value: string): string {
  return value.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase());
}

function InviteForm({ onCreated }: { onCreated: (member: UserSummary) => void }) {
  const { pushToast } = useAppearance();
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
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const created = await api.createUser({ fullName: fullName.trim(), email: email.trim(), password, role, stakeholderType, notificationsEnabled });
      onCreated(created);
      pushToast(`${created.fullName} was added and can sign in.`);
      setOpen(false);
      setFullName(''); setEmail(''); setPassword('');
    } catch (problem) {
      setError(problem instanceof Error ? problem.message : 'The teammate could not be created.');
    } finally { setBusy(false); }
  }

  if (!open) return <button className="btn btn-primary" type="button" onClick={() => setOpen(true)}>Add teammate</button>;

  return <form className="invite-form" onSubmit={submit}>
    <div className="invite-head">
      <h2>Add a teammate</h2>
      <button className="btn btn-quiet" type="button" onClick={() => { setOpen(false); setError(''); }}>Cancel</button>
    </div>
    <div className="field-grid">
      <label className="field"><span>Full name</span><input required maxLength={160} value={fullName} onChange={event => setFullName(event.target.value)} autoComplete="name" /></label>
      <label className="field"><span>Email</span><input type="email" required value={email} onChange={event => setEmail(event.target.value)} autoComplete="off" /></label>
      <label className="field"><span>Temporary password</span><input type="password" required minLength={12} maxLength={128} value={password} onChange={event => setPassword(event.target.value)} autoComplete="new-password" /><small>At least 12 characters. Share it out of band.</small></label>
      <label className="field"><span>RBAC role</span><select value={role} onChange={event => setRole(event.target.value as Role)}>{roles.map(value => <option key={value} value={value}>{pretty(value)}</option>)}</select></label>
      <label className="field"><span>Stakeholder type</span><select value={stakeholderType} onChange={event => setStakeholderType(event.target.value as StakeholderType)}>{stakeholderTypes.map(value => <option key={value} value={value}>{pretty(value)}</option>)}</select></label>
      <label className="field field-inline-check"><input type="checkbox" checked={notificationsEnabled} onChange={event => setNotificationsEnabled(event.target.checked)} /><span>Include in feedback email routing</span></label>
    </div>
    {error && <p className="form-error" role="alert">{error}</p>}
    <div className="invite-actions"><button className="btn btn-primary" type="submit" disabled={busy}>{busy ? 'Creating…' : 'Create teammate'}</button></div>
  </form>;
}

export function Team({ user, onUserUpdated }: { user: UserSummary; onUserUpdated: (member: UserSummary) => void }) {
  const { pushToast } = useAppearance();
  const [members, setMembers] = useState<UserSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [saving, setSaving] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    api.users()
      .then(list => { if (active) setMembers(list); })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Team members are unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [attempt]);

  async function toggle(member: UserSummary) {
    setSaving(member.id);
    try {
      const updated = await api.updateNotifications(member.id, !member.notificationsEnabled);
      setMembers(current => current.map(item => item.id === updated.id ? updated : item));
      if (updated.id === user.id) onUserUpdated(updated);
      pushToast(`${updated.fullName} is now ${updated.notificationsEnabled ? 'routed' : 'muted'}.`);
    } catch (problem) {
      pushToast(problem instanceof Error ? problem.message : 'The routing preference could not be updated.', 'error');
    } finally { setSaving(''); }
  }

  return <>
    <PageHead title="Team" subtitle="Tenant-scoped members. Routing changes go through the ADMIN notifications API."
      actions={<InviteForm onCreated={member => setMembers(current => [...current, member])} />} />

    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}

    <Card solid className="table-card">
      <CardHead title="Members" hint={loading ? 'Loading…' : `${members.length} ${members.length === 1 ? 'person' : 'people'} in this organization`} />
      {loading ? <LoadingBlock label="Loading team members" rows={4} />
        : members.length === 0 ? <EmptyState title="No team members yet" detail="Add the first teammate to begin routing feedback." />
          : <div className="table-scroll"><table className="table">
            <thead><tr><th scope="col">Name</th><th scope="col">Email</th><th scope="col">Role</th><th scope="col">Stakeholder</th><th scope="col">Email routing</th></tr></thead>
            <tbody>{members.map((member, index) => <tr key={member.id} className="reveal" style={stagger(index)}>
              <td><span className="cell-person"><Avatar name={member.fullName} size={28} />{member.fullName}</span></td>
              <td>{member.email}</td>
              <td><span className="tag">{pretty(member.role)}</span></td>
              <td>{pretty(member.stakeholderType)}</td>
              <td><span className="cell-toggle">
                <Toggle checked={member.notificationsEnabled} disabled={user.role !== 'ADMIN' || saving === member.id}
                  label={`Enable notifications for ${member.fullName}`} onChange={() => void toggle(member)} />
                {saving === member.id ? <span className="muted">Saving…</span> : <StatusChip status={member.notificationsEnabled ? 'CONFIGURED' : 'NOT_CONFIGURED'} label={member.notificationsEnabled ? 'Routed' : 'Muted'} />}
              </span></td>
            </tr>)}</tbody></table></div>}
    </Card>
    <p className="data-note">Only administrators can change routing. The server re-checks organization ownership on every update.</p>
  </>;
}
