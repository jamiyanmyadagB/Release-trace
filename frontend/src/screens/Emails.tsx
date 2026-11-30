import { useCallback, useEffect, useState } from 'react';
import { api, type EmailDelivery, type EmailPreview, type EmailSummary, type Release, type StakeholderType, type UserSummary } from '../api';
import { Card, CardHead, EmptyState, ErrorState, LoadingBlock, PageHead, StatCard, StatusChip, Tabs, stagger } from '../ui';

function when(value: string | null | undefined): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function pretty(value: string): string {
  return value.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase());
}

export function Emails({ role }: { role: string }) {
  const [summary, setSummary] = useState<EmailSummary | null>(null);
  const [deliveries, setDeliveries] = useState<EmailDelivery[]>([]);
  const [people, setPeople] = useState<UserSummary[]>([]);
  const [releases, setReleases] = useState<Release[]>([]);
  const [releaseId, setReleaseId] = useState('');
  const [stakeholder, setStakeholder] = useState<StakeholderType | ''>('');
  const [preview, setPreview] = useState<EmailPreview | null>(null);
  const [previewError, setPreviewError] = useState('');
  const [previewBusy, setPreviewBusy] = useState(false);
  const [loading, setLoading] = useState(role === 'ADMIN');
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  const load = useCallback(async () => {
    const [metrics, rows, team, records] = await Promise.all([api.emailSummary(), api.emailDeliveries(), api.users(), api.releases()]);
    const stakeholders = team.filter(member => member.stakeholderType);
    return {
      metrics,
      rows,
      team: stakeholders,
      records,
      release: records[0]?.releaseId ?? '',
      type: stakeholders[0]?.stakeholderType ?? '',
    };
  }, []);

  useEffect(() => {
    if (role !== 'ADMIN') return;
    let active = true;
    setLoading(true);
    setError('');
    load().then(result => {
      if (!active) return;
      setSummary(result.metrics);
      setDeliveries(result.rows);
      setPeople(result.team);
      setReleases(result.records);
      setReleaseId(current => current || result.release);
      setStakeholder(current => current || result.type);
    }).catch(problem => {
      if (active) setError(problem instanceof Error ? problem.message : 'Email delivery data is unavailable.');
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, role, attempt]);

  async function generate() {
    const recipient = people.find(member => member.stakeholderType === stakeholder);
    if (!releaseId || !recipient) return;
    setPreviewBusy(true);
    setPreviewError('');
    setPreview(null);
    try { setPreview(await api.emailPreview(releaseId, recipient.id)); }
    catch (problem) { setPreviewError(problem instanceof Error ? problem.message : 'The preview could not be generated.'); }
    finally { setPreviewBusy(false); }
  }

  if (role !== 'ADMIN') {
    return <>
      <PageHead title="Emails" subtitle="Delivery history and message previews are administrator-only." />
      <Card><EmptyState title="Administrators only" detail="Email activity contains recipient routing information, so it is restricted to administrators." /></Card>
    </>;
  }

  const types = [...new Set(people.map(member => member.stakeholderType))];
  const tabs = types.map(type => ({ id: type, label: pretty(type) }));

  return <>
    <PageHead title="Emails" subtitle="Counts and history are persisted attempts. Previews use the real release and stakeholder template." />

    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}

    {loading && !summary ? <div className="stat-grid">{Array.from({ length: 4 }, (_, index) => <div className="stat card card-glass" key={index}><LoadingBlock label="Loading metric" rows={2} /></div>)}</div>
      : summary && <div className="stat-grid">
        <StatCard label="Attempts" value={summary.total} note="Persisted delivery attempts" />
        <StatCard label="Sent" value={summary.sent} note="Confirmed by the SMTP client" />
        <StatCard label="Failed" value={summary.failed} note="Recorded failures, never hidden" />
        <StatCard label="Pending / retrying" value={summary.pending + summary.retrying} note={`${summary.pending} pending · ${summary.retrying} retrying`} />
      </div>}

    <Card className="panel">
      <CardHead title="Preview" hint="Rendered from a real release and a real stakeholder record" />
      {loading ? <LoadingBlock label="Loading preview options" rows={3} />
        : releases.length === 0 || people.length === 0
          ? <EmptyState title="Nothing to preview yet" detail="A release and a stakeholder must exist in this organization." />
          : <>
            {types.length > 1 && <Tabs tabs={tabs} active={(stakeholder || types[0]) as string} onChange={next => { setStakeholder(next as StakeholderType); setPreview(null); }} label="Stakeholder type" />}
            <div className="preview-controls">
              <label className="field"><span>Release</span>
                <select value={releaseId} onChange={event => { setReleaseId(event.target.value); setPreview(null); }}>
                  {releases.map(item => <option key={item.id} value={item.releaseId}>{item.releaseId} · {item.repository}</option>)}
                </select>
              </label>
              <label className="field"><span>Recipient</span>
                <select value={people.find(member => member.stakeholderType === stakeholder)?.id ?? ''} onChange={event => {
                  const member = people.find(item => item.id === event.target.value);
                  if (member) { setStakeholder(member.stakeholderType); setPreview(null); }
                }}>
                  {people.filter(member => !stakeholder || member.stakeholderType === stakeholder).map(member => <option key={member.id} value={member.id}>{member.fullName} · {pretty(member.stakeholderType)}</option>)}
                </select>
              </label>
              <button className="btn btn-primary" type="button" onClick={() => void generate()} disabled={previewBusy}>{previewBusy ? 'Preparing…' : 'Generate preview'}</button>
            </div>
            {previewError && <p className="form-error" role="alert">{previewError}</p>}
            {preview && <article className="email-preview card-solid">
              <div className="email-meta"><span className="field-label">To</span><strong>{preview.recipientHint}</strong><span>{pretty(preview.stakeholderType)} · {preview.notificationsEnabled ? 'notifications enabled' : 'notifications disabled'}</span></div>
              <div className="email-meta"><span className="field-label">Subject</span><strong>{preview.subject}</strong></div>
              <pre>{preview.body}</pre>
              <p className="data-note">Preview only. The single-use link is a placeholder; nothing is sent.</p>
            </article>}
          </>}
    </Card>

    <Card solid className="table-card">
      <CardHead title="Delivery history" hint="Newest attempts first" />
      {loading ? <LoadingBlock label="Loading deliveries" rows={5} />
        : deliveries.length === 0
          ? <EmptyState title="No delivery attempts yet" detail="An attempt appears after an administrator requests stakeholder feedback." />
          : <div className="table-scroll"><table className="table">
            <thead><tr><th scope="col">Release</th><th scope="col">Recipient</th><th scope="col">Subject</th><th scope="col">Status</th><th scope="col">Attempt</th><th scope="col">Created</th></tr></thead>
            <tbody>{deliveries.map((item, index) => <tr key={item.id} className="reveal" style={stagger(index)}>
              <td>{item.releaseId}</td><td>{item.recipientHint}</td><td>{item.subject}</td>
              <td><StatusChip status={item.deliveryStatus} /></td><td>{item.attemptNumber}</td><td>{when(item.createdAt)}</td>
            </tr>)}</tbody></table></div>}
    </Card>
  </>;
}
