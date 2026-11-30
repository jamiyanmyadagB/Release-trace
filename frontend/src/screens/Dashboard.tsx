import { useCallback, useEffect, useState } from 'react';
import { api, type DashboardSummary, type EmailDelivery, type Evidence, type FeedbackSummary, type Release, type UserSummary } from '../api';
import { buildJourney, releaseStatus, stageProgress, type ReleaseStatus, type Stage } from '../journey';
import { Card, CardHead, EmptyState, ErrorState, Icon, LoadingBlock, ProgressBar, StatCard, StatusChip, stagger } from '../ui';

type Row = { release: Release; status: ReleaseStatus; done: number; journey: Stage[] };

function greeting(): string {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 18) return 'Good afternoon';
  return 'Good evening';
}

function shortTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }).format(date);
}

/** Latest recorded delivery per stakeholder type — the newest attempt wins. */
function latestByStakeholder(deliveries: EmailDelivery[]): { type: string; status: string; at: string }[] {
  const map = new Map<string, EmailDelivery>();
  for (const delivery of deliveries) {
    const current = map.get(delivery.stakeholderType);
    if (!current || new Date(delivery.createdAt) > new Date(current.createdAt)) map.set(delivery.stakeholderType, delivery);
  }
  return [...map.values()]
    .sort((a, b) => a.stakeholderType.localeCompare(b.stakeholderType))
    .map(item => ({ type: item.stakeholderType, status: item.deliveryStatus, at: item.createdAt }));
}

export function Dashboard({ user, navigate }: { user: UserSummary; navigate: (path: string) => void }) {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [rows, setRows] = useState<Row[]>([]);
  const [deliveries, setDeliveries] = useState<EmailDelivery[] | null>(null);
  const [feedback, setFeedback] = useState<FeedbackSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  const load = useCallback(async () => {
    setError('');
    const [metrics, list] = await Promise.all([api.dashboard(), api.releases()]);
    setSummary(metrics);
    const top = list.slice(0, 3);
    const evidenceLists = await Promise.all(top.map(item => api.evidence(item.releaseId).catch(() => [] as Evidence[])));
    const perReleaseDeliveries = user.role === 'ADMIN' ? await api.emailDeliveries().catch(() => null) : null;
    const perReleaseFeedback = user.role === 'ADMIN' ? await api.feedbackSummary().catch(() => null) : null;
    setDeliveries(perReleaseDeliveries);
    setFeedback(perReleaseFeedback);
    setRows(top.map((release, index) => {
      const evidence = evidenceLists[index];
      const attempts = perReleaseDeliveries?.filter(item => item.releaseId === release.releaseId).length ?? null;
      const responses = perReleaseFeedback?.perRelease.find(item => item.releaseId === release.releaseId)?.responseCount ?? null;
      const journey = buildJourney({ release, evidence, deliveries: attempts });
      return { release, status: releaseStatus(release, journey, responses), done: stageProgress(journey).done, journey };
    }));
  }, [user.role]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    load()
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Dashboard data is unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, attempt]);

  const latest = rows[0];
  const journey: Stage[] = latest?.journey ?? [];

  const attention = rows.filter(row => row.status === 'PARTIAL' || row.status === 'FAILED' || row.status === 'PENDING').length;
  const ratings = feedback?.mostReportedCategories ?? [];
  const maxCategory = Math.max(1, ...ratings.map(item => item.count));
  const stakeholderRows = deliveries ? latestByStakeholder(deliveries) : [];

  return <>
    <header className="page-head dashboard-head">
      <div>
        <h1>{greeting()}, {user.fullName.trim().split(/\s+/)[0]}</h1>
        <p>{loading
          ? 'Reading recorded release state…'
          : rows.length === 0
            ? 'No release records yet. Nothing is shown that the API has not recorded.'
            : `${attention} of the last ${rows.length} recorded ${rows.length === 1 ? 'release still has' : 'releases still have'} open evidence stages.`}</p>
      </div>
    </header>

    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}

    {loading && !summary ? <div className="stat-grid">{Array.from({ length: 4 }, (_, index) => <div className="stat card card-glass" key={index}><LoadingBlock label="Loading metric" rows={2} /></div>)}</div>
      : summary && <div className="stat-grid">
        <StatCard label="Releases" value={summary.releaseCount} note="Recorded in this organization" />
        <StatCard label="Evidence verified" value={summary.evidenceCount} note="Append-only records with checksums" />
        <StatCard label="Emails delivered" value={summary.emailsSent} note={`${summary.emailsFailed} failed ${summary.emailsFailed === 1 ? 'attempt' : 'attempts'} recorded`} />
        <StatCard label="Avg feedback" value={summary.averageFeedbackRating} decimals={1} suffix=" / 5" note={summary.feedbackResponseCount ? `${summary.feedbackResponseCount} real responses` : 'No responses recorded yet'} />
      </div>}

    <div className="dash-grid">
      <div className="dash-main">
        <Card className="journey-card">
          <CardHead title="Release journey" id="journey-title"
            hint={latest ? latest.release.releaseId : 'No release recorded yet'}
            action={latest ? <StatusChip status={latest.status} /> : undefined} />
          {loading && !latest ? <LoadingBlock label="Reading journey" rows={2} /> : !latest
            ? <EmptyState title="No journey to show" detail="The journey appears as soon as a release record exists." action={<button className="btn btn-primary" type="button" onClick={() => navigate('/releases')}>Open releases</button>} />
            : <ol className="journey" aria-labelledby="journey-title">
              {journey.map((stage, index) => <li key={stage.id} className={`journey-step is-${stage.state}`} style={stagger(index)} title={stage.detail}>
                <span className="journey-dot" aria-hidden="true">
                  {stage.state === 'done' ? <Icon name="check" size={14} /> : stage.state === 'failed' ? <Icon name="cross" size={14} /> : <span className="journey-index">{index + 1}</span>}
                </span>
                <span className="journey-label">{stage.label}</span>
                <span className="journey-state">{stage.state === 'unknown' ? 'Not tracked' : stage.state === 'active' ? 'Waiting' : stage.state}</span>
              </li>)}
            </ol>}
          <p className="card-foot">Each stage is read from persisted records. “Not tracked” means the API holds no tenant-visible record for it, so none is claimed.</p>
        </Card>

        <Card solid className="table-card">
          <CardHead title="Recent releases" action={<button className="btn btn-quiet" type="button" onClick={() => navigate('/releases')}>All releases <Icon name="external" size={13} /></button>} />
          {loading && rows.length === 0 ? <LoadingBlock label="Loading releases" rows={4} /> : rows.length === 0
            ? <EmptyState title="No releases recorded" detail="A release appears here after a real authenticated release record is created." />
            : <div className="table-scroll"><table className="table">
              <thead><tr><th scope="col">Release ID</th><th scope="col">Repository</th><th scope="col">Status</th><th scope="col">Evidence</th></tr></thead>
              <tbody>
                {rows.map((row, index) => <tr key={row.release.id} className="reveal" style={stagger(index)}>
                  <td><button className="link-btn" type="button" onClick={() => navigate(`/releases/${encodeURIComponent(row.release.releaseId)}`)}>{row.release.releaseId}</button></td>
                  <td>{row.release.repository}</td>
                  <td><StatusChip status={row.status} /></td>
                  <td><span className="evidence-count">{row.done} / 5</span><span className="cell-note">{shortTime(row.release.createdAt)}</span></td>
                </tr>)}
              </tbody>
            </table></div>}
        </Card>
      </div>

      <div className="dash-side">
        <Card className="panel">
          <CardHead title="Emails by stakeholder" hint="Latest recorded attempt per type" />
          {user.role !== 'ADMIN'
            ? <EmptyState title="Administrators only" detail="Delivery routing is restricted to administrators, so nothing is shown here." />
            : deliveries === null
              ? <ErrorState message="Delivery attempts could not be read." retry={() => setAttempt(value => value + 1)} />
              : stakeholderRows.length === 0
                ? <EmptyState title="No delivery attempts" detail="Attempts appear after an administrator requests stakeholder feedback." />
                : <ul className="delivery-list">{stakeholderRows.map((row, index) => <li key={row.type} className="delivery-row reveal" style={stagger(index)}>
                  <span className="delivery-type">{row.type.toLowerCase().replace(/^\w/, letter => letter.toUpperCase())}</span>
                  <StatusChip status={row.status} />
                </li>)}</ul>}
        </Card>

        <Card className="panel">
          <CardHead title="Feedback" hint={feedback ? `${feedback.responseCount} recorded ${feedback.responseCount === 1 ? 'response' : 'responses'}` : 'Categories recorded by stakeholders'} />
          {user.role !== 'ADMIN'
            ? <EmptyState title="Administrators only" detail="Organization-wide feedback is restricted to administrators." />
            : feedback === null
              ? <ErrorState message="Feedback summary could not be read." retry={() => setAttempt(value => value + 1)} />
              : ratings.length === 0
                ? <EmptyState title="No feedback yet" detail="Category bars appear when a stakeholder completes a one-time feedback link." />
                : <ul className="bars">{ratings.slice(0, 4).map((item, index) => <li key={item.category} className="reveal" style={stagger(index)}>
                  <span className="bar-label">{item.category.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase())}</span>
                  <ProgressBar value={(item.count / maxCategory) * 100} label={`${item.category}: ${item.count} responses`} />
                  <span className="bar-value">{item.count}</span>
                </li>)}</ul>}
        </Card>
        <p className="data-note">Live API data only. Missing records stay missing.</p>
      </div>
    </div>
  </>;
}
