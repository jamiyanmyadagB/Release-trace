import { useCallback, useEffect, useRef, useState } from 'react';
import { api, type AuditEvent, type EmailDelivery, type Evidence, type FeedbackSummary, type Release, type UserSummary } from '../api';
import { useAppearance, useVisibleInterval } from '../appearance';
import { buildJourney, isCollecting, releaseStatus, stageProgress, type Stage } from '../journey';
import { Card, CardHead, EmptyState, ErrorState, HashValue, Icon, LoadingBlock, StatusChip, Tabs, stagger } from '../ui';

type TabId = 'overview' | 'evidence' | 'documents' | 'emails' | 'feedback' | 'audit';

function when(value: string | null | undefined): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function prettyPayload(json: string): string {
  try { return JSON.stringify(JSON.parse(json) as unknown, null, 2); } catch { return json; }
}

export function ReleaseDetail({ releaseId, user, navigate }: { releaseId: string; user: UserSummary; navigate: (path: string) => void }) {
  const { liveRefresh } = useAppearance();
  const [release, setRelease] = useState<Release | null>(null);
  const [evidence, setEvidence] = useState<Evidence[]>([]);
  const [deliveries, setDeliveries] = useState<EmailDelivery[] | null>(null);
  const [feedback, setFeedback] = useState<FeedbackSummary | null>(null);
  const [audit, setAudit] = useState<AuditEvent[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [tab, setTab] = useState<TabId>('overview');
  const [flash, setFlash] = useState<Set<string>>(new Set());
  const [refreshedAt, setRefreshedAt] = useState<string>('');
  const known = useRef<Set<string>>(new Set());

  const load = useCallback(async () => {
    const [record, items] = await Promise.all([api.release(releaseId), api.evidence(releaseId)]);
    const extras = user.role === 'ADMIN';
    const [mail, voice, events] = extras
      ? await Promise.all([
        api.emailDeliveries().catch(() => null),
        api.feedbackSummaryForRelease(releaseId).catch(() => null),
        api.auditEvents().catch(() => null),
      ])
      : [null, null, null];
    return {
      record,
      items,
      mail: mail ? mail.filter(item => item.releaseId === releaseId) : null,
      voice,
      events: events ? events.filter(item => item.releaseId === releaseId) : null,
    };
  }, [releaseId, user.role]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    known.current = new Set();
    load()
      .then(result => {
        if (!active) return;
        known.current = new Set(result.items.map(item => item.id));
        setRelease(result.record);
        setEvidence(result.items);
        setDeliveries(result.mail);
        setFeedback(result.voice);
        setAudit(result.events);
      })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Release details are unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, attempt]);

  const journey: Stage[] = release ? buildJourney({
    release,
    evidence,
    deliveries: deliveries ? deliveries.length : null,
  }) : [];
  const status = release ? releaseStatus(release, journey, feedback ? feedback.responseCount : null) : null;
  const progress = stageProgress(journey);

  const refresh = useCallback(async () => {
    try {
      const result = await load();
      const changed = new Set(result.items.filter(item => !known.current.has(item.id)).map(item => item.id));
      known.current = new Set(result.items.map(item => item.id));
      setRelease(result.record);
      setEvidence(result.items);
      setDeliveries(result.mail);
      setFeedback(result.voice);
      setAudit(result.events);
      setRefreshedAt(new Date().toISOString());
      if (changed.size > 0) {
        setFlash(changed);
        window.setTimeout(() => setFlash(new Set()), 1200);
      }
    } catch { /* A background refresh keeps the last good data and stays silent. */ }
  }, [load]);

  const polling = liveRefresh && status !== null && isCollecting(status) ? 5000 : null;
  useVisibleInterval(() => { void refresh(); }, polling);

  const documents = evidence.filter(item => /artifact|document/i.test(item.type));

  const tabs: { id: TabId; label: string; count?: number }[] = [
    { id: 'overview', label: 'Overview' },
    { id: 'evidence', label: 'Evidence', count: evidence.length },
    { id: 'documents', label: 'Documents', count: documents.length },
    { id: 'emails', label: 'Emails', count: deliveries?.length },
    { id: 'feedback', label: 'Feedback', count: feedback?.responseCount },
    { id: 'audit', label: 'Audit', count: audit?.length },
  ];

  return <>
    <div className="detail-head">
      <button className="btn btn-quiet" type="button" onClick={() => navigate('/releases')}>← Releases</button>
      <span className="detail-meta">Recorded {when(release?.createdAt)}</span>
    </div>

    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}
    {loading && !release ? <Card><LoadingBlock label="Loading release and evidence" rows={4} /></Card> : release && <>
      <header className="page-head detail-title">
        <div>
          <p className="eyebrow">{release.repository} · {release.provider.replace(/[-_]/g, ' ')}</p>
          <h1>{release.releaseId}</h1>
          <p className="detail-sub">Commit <code>{release.commitSha.slice(0, 12)}</code> · Pipeline {release.pipelineId}</p>
        </div>
        <div className="detail-title-side">
          {status && <StatusChip status={status} />}
          <span className="detail-progress">{progress.done} / {progress.total} stages</span>
        </div>
      </header>

      <Card className="journey-card detail-journey">
        <ol className="journey" aria-label="Release journey">
          {journey.map((stage, index) => <li key={stage.id} className={`journey-step is-${stage.state}`} style={stagger(index)} title={stage.detail}>
            <span className="journey-dot" aria-hidden="true">
              {stage.state === 'done' ? <Icon name="check" size={14} /> : stage.state === 'failed' ? <Icon name="cross" size={14} /> : <span className="journey-index">{index + 1}</span>}
            </span>
            <span className="journey-label">{stage.label}</span>
            <span className="journey-state">{stage.state === 'unknown' ? 'Not tracked' : stage.state === 'active' ? 'Waiting' : stage.state}</span>
          </li>)}
        </ol>
        <p className="card-foot">
          {polling ? <>Live refresh every 5 seconds while records can still arrive{refreshedAt ? ` · last checked ${new Date(refreshedAt).toLocaleTimeString()}` : ''}.</> : 'Live refresh paused. Enable it in Settings → Appearance.'}
        </p>
      </Card>

      <div className="tabs-wrap">
        <Tabs tabs={tabs} active={tab} onChange={setTab} label="Release sections" />

        {tab === 'overview' && <div className="detail-grid">
          <Card className="panel">
            <CardHead title="Recorded metadata" hint="Fields the API persists for this release" />
            <dl className="facts">
              <div><dt>Repository</dt><dd>{release.repository}</dd></div>
              <div><dt>Provider</dt><dd>{release.provider.replace(/[-_]/g, ' ')}</dd></div>
              <div><dt>Commit SHA</dt><dd><code className="break">{release.commitSha}</code></dd></div>
              <div><dt>Pipeline ID</dt><dd>{release.pipelineId}</dd></div>
              <div><dt>Recorded at</dt><dd>{when(release.createdAt)}</dd></div>
            </dl>
          </Card>
          <Card className="panel">
            <CardHead title="Stage detail" hint="One line per stage, from real records" />
            <ul className="stage-notes">{journey.map(stage => <li key={stage.id}>
              <span className={`stage-dot is-${stage.state}`} aria-hidden="true" />
              <strong>{stage.label}</strong>
              <span>{stage.detail}</span>
            </li>)}</ul>
          </Card>
        </div>}

        {tab === 'evidence' && <Card solid className="panel">
          <CardHead title="Evidence timeline" hint="Append-only. Checksums are shown as their first 8 characters." />
          {evidence.length === 0
            ? <EmptyState title="No evidence attached" detail="Evidence appears when a pipeline or an authorised user submits a real record." />
            : <ol className="timeline">{evidence.map((item, index) => <li key={item.id} className={`timeline-item reveal${flash.has(item.id) ? ' is-new' : ''}`} style={stagger(index)}>
              <div className="timeline-head">
                <span className="timeline-type">{item.type.replace(/[-_]/g, ' ')}</span>
                <span className="timeline-version">v{item.evidenceVersion}</span>
                <time>{when(item.collectedAt)}</time>
              </div>
              <div className="timeline-meta"><span>{item.source} · {item.sourceIdentifier}</span></div>
              <HashValue value={item.sha256Checksum} />
              <details className="payload">
                <summary>Payload</summary>
                <pre>{prettyPayload(item.payloadJson)}</pre>
              </details>
            </li>)}</ol>}
        </Card>}

        {tab === 'documents' && <Card solid className="panel">
          <CardHead title="Documents" hint="Artifact manifests only — binaries are not uploaded by this API." />
          {documents.length === 0
            ? <EmptyState title="No artifact manifests" detail="A manifest records a name, media type, size and SHA-256. It is not the file itself." />
            : <ul className="doc-list">{documents.map((item, index) => <li key={item.id} className="doc-row reveal" style={stagger(index)}>
              <span className="doc-icon" aria-hidden="true"><Icon name="releases" size={16} /></span>
              <div><strong>{item.sourceIdentifier}</strong><span>{item.type} · collected {when(item.collectedAt)}</span></div>
              <HashValue value={item.sha256Checksum} />
            </li>)}</ul>}
        </Card>}

        {tab === 'emails' && <Card solid className="panel">
          <CardHead title="Emails for this release" hint="Persisted delivery attempts" />
          {user.role !== 'ADMIN' ? <EmptyState title="Administrators only" detail="Delivery routing is restricted to administrators." />
            : deliveries === null ? <ErrorState message="Delivery attempts could not be read." retry={() => setAttempt(value => value + 1)} />
              : deliveries.length === 0 ? <EmptyState title="No delivery attempts" detail="Request feedback from this release to create real attempts." action={<button className="btn btn-primary" type="button" onClick={() => navigate('/workspace/feedback')}>Request feedback</button>} />
                : <div className="table-scroll"><table className="table">
                  <thead><tr><th scope="col">Recipient</th><th scope="col">Stakeholder</th><th scope="col">Subject</th><th scope="col">Status</th><th scope="col">Attempt</th><th scope="col">Created</th></tr></thead>
                  <tbody>{deliveries.map((item, index) => <tr key={item.id} className="reveal" style={stagger(index)}>
                    <td>{item.recipientHint}</td><td>{item.stakeholderType.toLowerCase()}</td><td>{item.subject}</td>
                    <td><StatusChip status={item.deliveryStatus} /></td><td>{item.attemptNumber}</td><td>{when(item.createdAt)}</td>
                  </tr>)}</tbody></table></div>}
        </Card>}

        {tab === 'feedback' && <Card className="panel">
          <CardHead title="Feedback for this release" hint="One-time links; responses are counted, never edited" />
          {user.role !== 'ADMIN' ? <EmptyState title="Administrators only" detail="Release feedback summaries are restricted to administrators." />
            : feedback === null ? <ErrorState message="Feedback summary could not be read." retry={() => setAttempt(value => value + 1)} />
              : feedback.responseCount === 0 ? <EmptyState title="No responses yet" detail="A response appears once a stakeholder completes their one-time link." />
                : <>
                  <div className="feedback-top"><strong>{feedback.averageRating.toFixed(1)} / 5</strong><span>{feedback.responseCount} {feedback.responseCount === 1 ? 'response' : 'responses'}</span></div>
                  <ul className="bars">{feedback.mostReportedCategories.map(item => <li key={item.category}>
                    <span className="bar-label">{item.category.toLowerCase().replace(/_/g, ' ')}</span>
                    <span className="bar-value">{item.count}</span>
                  </li>)}</ul>
                  {feedback.latestComments.length > 0 && <ul className="comments">{feedback.latestComments.map((item, index) => <li key={`${item.answeredAt}-${index}`} className="reveal" style={stagger(index)}>
                    <span className="comment-meta">{item.stakeholderType.toLowerCase()} · {item.rating}/5 · {item.category.toLowerCase().replace(/_/g, ' ')}</span>
                    <p>{item.comment}</p>
                  </li>)}</ul>}
                </>}
        </Card>}

        {tab === 'audit' && <Card solid className="panel">
          <CardHead title="Audit events for this release" hint="Tenant-scoped records only" />
          {user.role !== 'ADMIN' ? <EmptyState title="Administrators only" detail="The audit feed is administrator-only." />
            : audit === null ? <ErrorState message="Audit events could not be read." retry={() => setAttempt(value => value + 1)} />
              : audit.length === 0 ? <EmptyState title="No audit events" detail="Events appear as tenant-owned records are created." />
                : <ol className="audit">{audit.map((event, index) => <li key={`${event.eventType}-${event.occurredAt}-${index}`} className="reveal" style={stagger(index)}>
                  <StatusChip status={event.eventType} />
                  <p>{event.details}</p>
                  <time>{when(event.occurredAt)}</time>
                </li>)}</ol>}
        </Card>}
      </div>
    </>}
  </>;
}
