import { useCallback, useEffect, useState } from 'react';
import { api, type IntegrationStatus, type StakeholderType, type UserSummary } from '../api';
import { useAppearance } from '../appearance';
import { Avatar, Card, CardHead, CopyButton, EmptyState, ErrorState, Icon, LoadingBlock, StatusChip, Tabs, Toggle, stagger } from '../ui';
import { ThemeSwitch } from '../shell';

type TabId = 'profile' | 'team' | 'notifications' | 'integrations' | 'appearance' | 'security';

const stakeholderOrder: StakeholderType[] = ['DEVELOPER', 'TESTER', 'SECURITY', 'CLIENT', 'EXECUTIVE', 'LEGAL'];

function pretty(value: string): string {
  return value.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase());
}

export function Settings({ user, navigate, onLogout }: { user: UserSummary; navigate: (path: string) => void; onLogout: () => void }) {
  const { theme, glass, setGlass, reduceMotion, setReduceMotion, liveRefresh, setLiveRefresh, pushToast } = useAppearance();
  const [tab, setTab] = useState<TabId>('appearance');
  const [integrations, setIntegrations] = useState<IntegrationStatus | null>(null);
  const [integrationsError, setIntegrationsError] = useState('');
  const [team, setTeam] = useState<UserSummary[]>([]);
  const [teamError, setTeamError] = useState('');
  const [loading, setLoading] = useState(true);
  const [attempt, setAttempt] = useState(0);
  const [revealed, setRevealed] = useState(false);
  const [saving, setSaving] = useState<string>('');

  const load = useCallback(async () => {
    const isAdmin = user.role === 'ADMIN';
    const statusPromise = isAdmin ? api.integrationStatus().then(value => ({ value, error: '' })).catch(problem => ({
      value: null, error: problem instanceof Error ? problem.message : 'Integration status is unavailable.',
    })) : Promise.resolve({ value: null, error: '' });
    const teamPromise = api.users().then(value => ({ value, error: '' })).catch(problem => ({
      value: [] as UserSummary[], error: problem instanceof Error ? problem.message : 'Team members are unavailable.',
    }));
    const [status, members] = await Promise.all([statusPromise, teamPromise]);
    return { status, members };
  }, [user.role]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    load().then(({ status, members }) => {
      if (!active) return;
      setIntegrations(status.value);
      setIntegrationsError(status.error);
      setTeam(members.value);
      setTeamError(members.error);
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, attempt]);

  async function setRouting(type: StakeholderType, enabled: boolean) {
    const targets = team.filter(member => member.stakeholderType === type);
    if (targets.length === 0) {
      pushToast(`No team member is recorded as ${pretty(type)} yet.`, 'error');
      return;
    }
    setSaving(type);
    try {
      const updated = await Promise.all(targets.map(member => api.updateNotifications(member.id, enabled)));
      setTeam(current => current.map(member => updated.find(item => item.id === member.id) ?? member));
      pushToast(`Routing ${enabled ? 'enabled' : 'muted'} for ${targets.length} ${pretty(type).toLowerCase()} ${targets.length === 1 ? 'member' : 'members'}.`);
    } catch (problem) {
      pushToast(problem instanceof Error ? problem.message : 'The routing preference could not be saved.', 'error');
    } finally { setSaving(''); }
  }

  const routingState = (type: StakeholderType) => {
    const members = team.filter(member => member.stakeholderType === type);
    if (members.length === 0) return { count: 0, enabled: false };
    return { count: members.length, enabled: members.every(member => member.notificationsEnabled) };
  };

  const webhookUrl = `${window.location.origin}/api/v1/webhooks/github`;
  const smtpReady = Boolean(integrations?.smtpHostConfigured && integrations?.smtpCredentialsConfigured);

  const tabs: { id: TabId; label: string }[] = [
    { id: 'profile', label: 'Profile' },
    { id: 'team', label: 'Team' },
    { id: 'notifications', label: 'Notifications' },
    { id: 'integrations', label: 'Integrations' },
    { id: 'appearance', label: 'Appearance' },
    { id: 'security', label: 'Security' },
  ];

  return <>
    <header className="page-head">
      <div>
        <h1>Settings</h1>
        <p>Appearance is stored on this browser. Routing and integration state come from the API.</p>
      </div>
    </header>

    <Tabs tabs={tabs} active={tab} onChange={setTab} label="Settings sections" />

    <div className="tabs-wrap">
      {tab === 'appearance' && <div className="settings-grid">
        <Card className="panel">
          <CardHead title="Appearance" hint="Beige is the default; Navy is the dark theme." />
          <div className="setting-row">
            <div><strong>Theme</strong><span>Applies immediately and is remembered.</span></div>
            <ThemeSwitch />
          </div>
          <div className="setting-row">
            <div><strong>Glass intensity</strong><span>Lower it on slower laptops.</span></div>
            <div className="slider-wrap">
              <input type="range" min={0} max={100} step={10} value={glass} aria-label="Glass intensity"
                onChange={event => setGlass(Number(event.target.value))} />
              <span className="slider-value">{glass}%</span>
            </div>
          </div>
          <div className="setting-row">
            <div><strong>Reduce motion</strong><span>Turns decorative animation off.</span></div>
            <Toggle checked={reduceMotion} onChange={setReduceMotion} label="Reduce motion" />
          </div>
          <div className="setting-row">
            <div><strong>Live refresh every 5 seconds</strong><span>Only while a release can still receive records.</span></div>
            <Toggle checked={liveRefresh} onChange={setLiveRefresh} label="Live refresh" />
          </div>
        </Card>

        <Card className="panel">
          <CardHead title="Preview" hint="Floating cards use glass; dense tables stay solid." />
          <div className="preview-stack">
            <div className="preview-glass"><strong>Glass card</strong><span>{theme === 'navy' ? 'Navy' : 'Beige'} · blur {Math.round(6 + (glass / 100) * 20)}px</span></div>
            <div className="preview-solid"><strong>Solid surface</strong><span>Tables and email previews</span></div>
            <div className="chips-preview">
              <StatusChip status="COMPLETE" /><StatusChip status="PARTIAL" /><StatusChip status="FAILED" /><StatusChip status="PENDING" /><StatusChip status="COLLECTING" />
            </div>
          </div>
        </Card>
      </div>}

      {tab === 'integrations' && <div className="settings-grid">
        <Card className="panel">
          <CardHead title="Integration" hint="Secrets are write-only: the API returns booleans only." />
          <label className="field-label" htmlFor="webhook-url">GitHub webhook URL</label>
          <div className="copy-row">
            <input id="webhook-url" readOnly value={webhookUrl} onFocus={event => event.currentTarget.select()} />
            <CopyButton value={webhookUrl} />
          </div>

          <label className="field-label" htmlFor="webhook-secret">Webhook secret</label>
          <div className="copy-row">
            <input id="webhook-secret" readOnly value={revealed ? 'Not readable — the API never returns secret values' : '••••••••••••••••••••'} />
            <button className="btn btn-quiet" type="button" aria-pressed={revealed} onClick={() => setRevealed(value => !value)}>
              <Icon name={revealed ? 'lock' : 'external'} size={14} />{revealed ? 'Hide' : 'Reveal'}
            </button>
          </div>
          <p className="field-note">A secret can be rotated only in the deployment environment, then the service restarted.</p>

          {loading ? <LoadingBlock label="Checking integration status" rows={2} />
            : integrationsError ? <ErrorState message={integrationsError} retry={() => setAttempt(value => value + 1)} />
              : !integrations ? <EmptyState title="Administrators only" detail="Integration readiness is visible to administrators." />
                : <>
                  <div className={`banner ${smtpReady ? 'banner-ok' : 'banner-warn'}`} role="status">
                    <Icon name={smtpReady ? 'check' : 'cross'} size={15} />
                    <span>{smtpReady
                      ? 'SMTP is configured. Delivery is still recorded per attempt, so failures stay visible.'
                      : 'SMTP not configured. Emails show Failed until you add credentials.'}</span>
                  </div>
                  <ul className="check-list">
                    <li><StatusChip status={integrations.githubWebhookConfigured ? 'CONFIGURED' : 'NOT_CONFIGURED'} /><span>GitHub webhook secret</span></li>
                    <li><StatusChip status={integrations.gitlabWebhookConfigured ? 'CONFIGURED' : 'NOT_CONFIGURED'} /><span>GitLab webhook token</span></li>
                    <li><StatusChip status={integrations.smtpHostConfigured ? 'CONFIGURED' : 'NOT_CONFIGURED'} /><span>SMTP host</span></li>
                    <li><StatusChip status={integrations.smtpCredentialsConfigured ? 'CONFIGURED' : 'NOT_CONFIGURED'} /><span>SMTP credentials</span></li>
                  </ul>
                  <p className="data-note">Configure these in the environment file, then restart the API. This screen cannot read or write the values.</p>
                </>}
        </Card>

        <Card className="panel">
          <CardHead title="How routing works" hint="Each switch saves through the existing notifications API." />
          <p className="panel-copy">A stakeholder type is routed when every teammate of that type has notifications enabled. Toggling a type updates each of those members individually through <code>PATCH /api/v1/users/&#123;id&#125;/notifications</code>.</p>
          <ul className="routing-summary">{stakeholderOrder.map(type => {
            const state = routingState(type);
            return <li key={type}><span>{pretty(type)}</span><span>{state.count === 0 ? 'no members' : `${state.count} ${state.count === 1 ? 'member' : 'members'} · ${state.enabled ? 'routed' : 'muted'}`}</span></li>;
          })}</ul>
        </Card>
      </div>}

      {tab === 'notifications' && <Card className="panel">
        <CardHead title="Stakeholder routing" hint="Which stakeholder types receive feedback requests" />
        {teamError ? <ErrorState message={teamError} retry={() => setAttempt(value => value + 1)} />
          : loading ? <LoadingBlock label="Loading team routing" rows={4} />
            : <ul className="routing-list">{stakeholderOrder.map((type, index) => {
              const state = routingState(type);
              return <li key={type} className="routing-row reveal" style={stagger(index)}>
                <div>
                  <strong>{pretty(type)}</strong>
                  <span>{state.count === 0 ? 'No teammate has this stakeholder type yet.' : `${state.count} ${state.count === 1 ? 'member' : 'members'} · ${state.enabled ? 'receiving requests' : 'muted'}`}</span>
                </div>
                <Toggle checked={state.enabled} disabled={user.role !== 'ADMIN' || saving === type} label={`Route ${pretty(type)}`}
                  onChange={next => void setRouting(type, next)} />
              </li>;
            })}</ul>}
        <p className="data-note">{user.role === 'ADMIN' ? 'Saving updates each member of that type through the notifications API.' : 'Only administrators can change routing.'}</p>
      </Card>}

      {tab === 'profile' && <Card className="panel">
        <CardHead title="Profile" hint="Read from the authenticated session" />
        <div className="profile-head">
          <Avatar name={user.fullName} size={56} />
          <div><strong>{user.fullName}</strong><span>{user.email}</span></div>
        </div>
        <dl className="facts">
          <div><dt>Role</dt><dd>{pretty(user.role)}</dd></div>
          <div><dt>Stakeholder type</dt><dd>{pretty(user.stakeholderType)}</dd></div>
          <div><dt>Notifications</dt><dd>{user.notificationsEnabled ? 'Enabled' : 'Muted'}</dd></div>
          <div><dt>Organization</dt><dd><code className="break">{user.organizationId}</code></dd></div>
        </dl>
        <p className="data-note">The API has no profile-edit endpoint. Ask an administrator to change your name, role or routing.</p>
      </Card>}

      {tab === 'team' && <Card solid className="panel">
        <CardHead title="Team" hint="Members visible to your organization"
          action={<button className="btn btn-primary" type="button" onClick={() => navigate('/team')}>Open team screen</button>} />
        {teamError ? <ErrorState message={teamError} retry={() => setAttempt(value => value + 1)} />
          : loading ? <LoadingBlock label="Loading team" rows={4} />
            : team.length === 0 ? <EmptyState title="No team members" detail="No users are visible in this organization." />
              : <div className="table-scroll"><table className="table">
                <thead><tr><th scope="col">Name</th><th scope="col">Email</th><th scope="col">Role</th><th scope="col">Stakeholder</th><th scope="col">Routing</th></tr></thead>
                <tbody>{team.map((member, index) => <tr key={member.id} className="reveal" style={stagger(index)}>
                  <td>{member.fullName}</td><td>{member.email}</td><td>{pretty(member.role)}</td><td>{pretty(member.stakeholderType)}</td>
                  <td><StatusChip status={member.notificationsEnabled ? 'CONFIGURED' : 'NOT_CONFIGURED'} label={member.notificationsEnabled ? 'Routed' : 'Muted'} /></td>
                </tr>)}</tbody></table></div>}
      </Card>}

      {tab === 'security' && <div className="settings-grid">
        <Card className="panel">
          <CardHead title="Session" hint="Cookie-backed refresh, in-memory access token" />
          <dl className="facts">
            <div><dt>Signed in as</dt><dd>{user.email}</dd></div>
            <div><dt>Tenant scope</dt><dd><code className="break">{user.organizationId}</code></dd></div>
            <div><dt>Refresh cookie</dt><dd>HttpOnly, same-site, rotated on each refresh</dd></div>
          </dl>
          <div className="setting-row">
            <div><strong>Sign out</strong><span>Ends this session on the server and clears the cookie.</span></div>
            <button className="btn btn-danger" type="button" onClick={onLogout}>Sign out</button>
          </div>
        </Card>
        <Card className="panel">
          <CardHead title="What this screen cannot do" hint="Honest limits of the current API" />
          <ul className="plain-list">
            <li>No password change endpoint exists; credentials are managed by the API owner.</li>
            <li>Webhook secrets and SMTP passwords are write-only and are never returned.</li>
            <li>Audit and email views are administrator-only and enforced server-side.</li>
          </ul>
        </Card>
      </div>}
    </div>
  </>;
}
