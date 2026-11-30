import { useEffect, useState } from 'react';
import { api, type AuditEvent } from '../api';
import { Card, CardHead, EmptyState, ErrorState, LoadingBlock, PageHead, StatusChip, stagger } from '../ui';

function when(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export function Audit({ role }: { role: string }) {
  const [events, setEvents] = useState<AuditEvent[]>([]);
  const [loading, setLoading] = useState(role === 'ADMIN');
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (role !== 'ADMIN') return;
    let active = true;
    setLoading(true);
    setError('');
    api.auditEvents()
      .then(list => { if (active) setEvents(list); })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Audit events are unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [attempt, role]);

  if (role !== 'ADMIN') {
    return <>
      <PageHead title="Audit log" subtitle="The event feed is administrator-only." />
      <Card><EmptyState title="Administrators only" detail="Your current role cannot view the organization-wide audit feed." /></Card>
    </>;
  }

  return <>
    <PageHead title="Audit log" subtitle="Assembled from tenant-scoped records. Global webhook receipts are excluded." />
    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}
    <Card solid className="panel">
      <CardHead title="Events" hint={loading ? 'Loading…' : `${events.length} recorded`} />
      {loading ? <LoadingBlock label="Loading audit events" rows={5} />
        : events.length === 0 ? <EmptyState title="No audit events yet" detail="Real events appear when tenant-owned records are created. No sample history is shown." />
          : <ol className="audit">{events.map((event, index) => <li key={`${event.eventType}-${event.releaseId}-${event.occurredAt}-${index}`} className="reveal" style={stagger(index)}>
            <StatusChip status={event.eventType} />
            <p>{event.details}</p>
            <time>{when(event.occurredAt)}</time>
          </li>)}</ol>}
    </Card>
  </>;
}
