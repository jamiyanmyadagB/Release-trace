import { useCallback, useEffect, useState } from 'react';
import { api, type FeedbackSummary, type Release } from '../api';
import { useAppearance } from '../appearance';
import { Card, CardHead, EmptyState, ErrorState, LoadingBlock, PageHead, ProgressBar, StatCard, stagger } from '../ui';

function when(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date);
}

export function Feedback({ role, onOpenRelease }: { role: string; onOpenRelease: (id: string) => void }) {
  const { pushToast } = useAppearance();
  const [summary, setSummary] = useState<FeedbackSummary | null>(null);
  const [releases, setReleases] = useState<Release[]>([]);
  const [loading, setLoading] = useState(role === 'ADMIN');
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [pending, setPending] = useState('');
  const [sending, setSending] = useState(false);

  const load = useCallback(async () => {
    const [result, records] = await Promise.all([api.feedbackSummary(), api.releases()]);
    return { result, records };
  }, []);

  useEffect(() => {
    if (role !== 'ADMIN') return;
    let active = true;
    setLoading(true);
    setError('');
    load()
      .then(({ result, records }) => { if (active) { setSummary(result); setReleases(records); } })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Feedback data is unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, role, attempt]);

  async function confirm() {
    if (!pending) return;
    setSending(true);
    try {
      const result = await api.requestFeedback(pending);
      pushToast(`${result.requested} requests created · ${result.emailSent} sent · ${result.emailFailed} failed · ${result.alreadyActive} already active.`);
      setPending('');
    } catch (problem) {
      pushToast(problem instanceof Error ? problem.message : 'The request could not be sent.', 'error');
    } finally { setSending(false); }
  }

  if (role !== 'ADMIN') {
    return <>
      <PageHead title="Feedback" subtitle="Summaries and request delivery are restricted to workspace administrators." />
      <Card><EmptyState title="Administrators only" detail="Your role can use the rest of the workspace but cannot view organization-wide feedback." /></Card>
    </>;
  }

  const maxCategory = Math.max(1, ...(summary?.mostReportedCategories ?? []).map(item => item.count));

  return <>
    <PageHead title="Feedback" subtitle="Calculated from real one-time responses in this organization." />

    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}

    {loading && !summary ? <div className="stat-grid">{Array.from({ length: 4 }, (_, index) => <div className="stat card card-glass" key={index}><LoadingBlock label="Loading metric" rows={2} /></div>)}</div>
      : summary && <div className="stat-grid">
        <StatCard label="Average rating" value={summary.responseCount ? Number(summary.averageRating.toFixed(1)) : null} decimals={1} suffix=" / 5" note={summary.responseCount ? `${summary.responseCount} completed responses` : 'No responses yet'} />
        <StatCard label="Responses" value={summary.responseCount} note="One-time links answered" />
        <StatCard label="Releases with responses" value={summary.perRelease.length} note="Distinct release records" />
        <StatCard label="Reported categories" value={summary.mostReportedCategories.length} note="Categories with real answers" />
      </div>}

    <div className="dash-grid">
      <Card solid className="table-card">
        <CardHead title="Feedback by release" hint="Average of recorded responses" />
        {loading ? <LoadingBlock label="Loading responses" rows={4} />
          : !summary || summary.perRelease.length === 0
            ? <EmptyState title="No responses to summarise" detail="A completed stakeholder response will appear here with its real rating." />
            : <div className="table-scroll"><table className="table">
              <thead><tr><th scope="col">Release</th><th scope="col">Average</th><th scope="col">Responses</th><th scope="col"><span className="sr-only">Open</span></th></tr></thead>
              <tbody>{summary.perRelease.map((item, index) => <tr key={item.releaseId} className="reveal" style={stagger(index)}>
                <td>{item.releaseId}</td><td>{item.averageRating.toFixed(1)} / 5</td><td>{item.responseCount}</td>
                <td><button className="btn btn-quiet" type="button" onClick={() => onOpenRelease(item.releaseId)}>Open release</button></td>
              </tr>)}</tbody></table></div>}
      </Card>

      <Card className="panel">
        <CardHead title="Reported categories" hint="How many responses named each area" />
        {!summary || summary.mostReportedCategories.length === 0
          ? <EmptyState title="Nothing reported yet" detail="Category bars appear with the first completed response." />
          : <ul className="bars">{summary.mostReportedCategories.map((item, index) => <li key={item.category} className="reveal" style={stagger(index)}>
            <span className="bar-label">{item.category.toLowerCase().replace(/_/g, ' ')}</span>
            <ProgressBar value={(item.count / maxCategory) * 100} label={`${item.category}: ${item.count}`} />
            <span className="bar-value">{item.count}</span>
          </li>)}</ul>}
      </Card>
    </div>

    {summary && summary.latestComments.length > 0 && <Card className="panel">
      <CardHead title="Latest comments" hint="Quoted exactly as submitted" />
      <ul className="comments">{summary.latestComments.map((item, index) => <li key={`${item.answeredAt}-${index}`} className="reveal" style={stagger(index)}>
        <span className="comment-meta">{item.releaseId} · {item.stakeholderType.toLowerCase()} · {item.rating}/5 · {when(item.answeredAt)}</span>
        <p>{item.comment}</p>
      </li>)}</ul>
    </Card>}

    <Card solid className="table-card">
      <CardHead title="Request feedback" hint="Creates one-time links and attempts real email delivery" />
      {loading ? <LoadingBlock label="Loading releases" rows={3} />
        : releases.length === 0 ? <EmptyState title="No releases available" detail="A feedback request must be linked to a real release record." />
          : <div className="table-scroll"><table className="table">
            <thead><tr><th scope="col">Release</th><th scope="col">Repository</th><th scope="col">Recorded</th><th scope="col"><span className="sr-only">Action</span></th></tr></thead>
            <tbody>{releases.slice(0, 12).map((item, index) => <tr key={item.id} className="reveal" style={stagger(index)}>
              <td>{item.releaseId}</td><td>{item.repository}</td><td>{when(item.createdAt)}</td>
              <td><button className="btn btn-secondary" type="button" onClick={() => setPending(item.releaseId)}>Review send</button></td>
            </tr>)}</tbody></table></div>}
    </Card>

    {pending && <div className="modal-backdrop" role="presentation" onMouseDown={event => { if (event.target === event.currentTarget && !sending) setPending(''); }}>
      <div className="modal card" role="dialog" aria-modal="true" aria-labelledby="send-title">
        <h2 id="send-title">Send real feedback requests?</h2>
        <p>This creates one-time links for notification-enabled stakeholders on release <strong>{pending}</strong> and attempts SMTP delivery. Nothing is sent until you confirm.</p>
        <div className="modal-actions">
          <button className="btn btn-quiet" type="button" disabled={sending} onClick={() => setPending('')}>Cancel</button>
          <button className="btn btn-primary" type="button" disabled={sending} onClick={() => void confirm()}>{sending ? 'Sending…' : 'Confirm and send'}</button>
        </div>
      </div>
    </div>}
  </>;
}
