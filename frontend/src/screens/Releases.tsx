import { useCallback, useEffect, useState } from 'react';
import { api, type Evidence, type Release } from '../api';
import { buildJourney, releaseStatus, stageProgress, type ReleaseStatus } from '../journey';
import { Card, EmptyState, ErrorState, Icon, LoadingBlock, PageHead, StatusChip, stagger } from '../ui';

type Row = { release: Release; status: ReleaseStatus; done: number };

export function Releases({ navigate }: { navigate: (path: string) => void }) {
  const [rows, setRows] = useState<Row[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const [query, setQuery] = useState('');

  const load = useCallback(async () => {
    const releases = await api.releases();
    const evidenceLists = await Promise.all(releases.map(item => api.evidence(item.releaseId).catch(() => [] as Evidence[])));
    return releases.map((release, index) => {
      const journey = buildJourney({ release, evidence: evidenceLists[index], deliveries: null });
      return { release, status: releaseStatus(release, journey, null), done: stageProgress(journey).done };
    });
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    load()
      .then(value => { if (active) setRows(value); })
      .catch(problem => { if (active) setError(problem instanceof Error ? problem.message : 'Release records are unavailable.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, attempt]);

  const needle = query.trim().toLowerCase();
  const visible = needle
    ? rows.filter(row => row.release.releaseId.toLowerCase().includes(needle)
      || row.release.repository.toLowerCase().includes(needle)
      || row.release.commitSha.toLowerCase().includes(needle))
    : rows;

  return <>
    <PageHead title="Releases" subtitle="Every row is a persisted release record visible to your organization."
      actions={<label className="field field-inline">
        <span className="sr-only">Filter releases</span>
        <Icon name="search" size={14} />
        <input value={query} onChange={event => setQuery(event.target.value)} placeholder="Filter by ID, repo or commit" />
      </label>} />
    {error && <ErrorState message={error} retry={() => setAttempt(value => value + 1)} />}
    <Card solid className="table-card">
      {loading ? <LoadingBlock label="Loading releases" rows={5} /> : rows.length === 0
        ? <EmptyState title="No releases recorded" detail="Create a release through the API and it will appear here with its real evidence progress." />
        : visible.length === 0
          ? <EmptyState title="Nothing matches that filter" detail="Try a release ID, a repository or a commit prefix." action={<button className="btn btn-quiet" type="button" onClick={() => setQuery('')}>Clear filter</button>} />
          : <div className="table-scroll"><table className="table">
            <thead><tr><th scope="col">Release ID</th><th scope="col">Repository</th><th scope="col">Provider</th><th scope="col">Commit</th><th scope="col">Status</th><th scope="col">Evidence</th></tr></thead>
            <tbody>{visible.map((row, index) => <tr key={row.release.id} className="reveal" style={stagger(index)}>
              <td><button className="link-btn" type="button" onClick={() => navigate(`/releases/${encodeURIComponent(row.release.releaseId)}`)}>{row.release.releaseId}</button></td>
              <td>{row.release.repository}</td>
              <td>{row.release.provider.replace(/[-_]/g, ' ')}</td>
              <td><code>{row.release.commitSha.slice(0, 7)}</code></td>
              <td><StatusChip status={row.status} /></td>
              <td><span className="evidence-count">{row.done} / 5</span></td>
            </tr>)}</tbody>
          </table></div>}
    </Card>
    <p className="data-note">Status is derived from recorded evidence only. “Not tracked” stages are excluded from the count.</p>
  </>;
}
