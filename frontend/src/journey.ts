import type { Evidence, Release } from './api';

/** The six journey stages shown on the dashboard and the release detail strip. */
export type StageId = 'commit' | 'ci' | 'webhook' | 'evidence' | 'documents' | 'emails';
export type StageState = 'done' | 'active' | 'pending' | 'unknown' | 'failed';
export type ReleaseStatus = 'COMPLETE' | 'PARTIAL' | 'FAILED' | 'PENDING' | 'COLLECTING';

export type Stage = {
  id: StageId;
  label: string;
  state: StageState;
  /** Short, factual explanation shown in the tooltip and the legend. */
  detail: string;
};

export type JourneyInput = {
  release: Release;
  evidence: Evidence[];
  /** Delivery attempts for this release, or null when the caller cannot read them (non-admin). */
  deliveries: number | null;
};

const labels: Record<StageId, string> = {
  commit: 'Commit',
  ci: 'CI',
  webhook: 'Webhook',
  evidence: 'Evidence',
  documents: 'Documents',
  emails: 'Emails',
};

const pipelinePattern = /pipeline/i;
const documentPattern = /artifact|document/i;

function isPipelineFailure(value: Evidence): boolean {
  const payload = value.payloadJson.toLowerCase();
  return /"?(status|result|conclusion)"?\s*[:=]\s*"?(failure|failed|error)/.test(payload);
}

/**
 * Every stage is a statement about a persisted record. Nothing is inferred and
 * nothing is invented: when the API cannot answer for a stage the stage is
 * "unknown" and says so.
 */
export function buildJourney({ release, evidence, deliveries }: JourneyInput): Stage[] {
  const pipeline = evidence.filter(item => pipelinePattern.test(item.type));
  const documents = evidence.filter(item => documentPattern.test(item.type));
  const failed = pipeline.some(isPipelineFailure);

  const states: Record<StageId, { state: StageState; detail: string }> = {
    commit: release.commitSha
      ? { state: 'done', detail: `Commit ${release.commitSha.slice(0, 7)} is recorded on this release.` }
      : { state: 'unknown', detail: 'The release record has no commit SHA.' },
    ci: pipeline.length > 0
      ? { state: failed ? 'failed' : 'done', detail: failed
          ? 'A recorded pipeline evidence item reports a failed result.'
          : `${pipeline.length} pipeline evidence ${pipeline.length === 1 ? 'item' : 'items'} recorded.` }
      : { state: 'pending', detail: 'No pipeline evidence has been submitted yet.' },
    webhook: { state: 'unknown', detail: 'Webhook receipts are global and excluded from tenant records, so this stage is not tracked here.' },
    evidence: evidence.length > 0
      ? { state: 'done', detail: `${evidence.length} evidence ${evidence.length === 1 ? 'item' : 'items'} in the append-only chain.` }
      : { state: 'pending', detail: 'No evidence has been attached yet.' },
    documents: documents.length > 0
      ? { state: 'done', detail: `${documents.length} artifact ${documents.length === 1 ? 'manifest' : 'manifests'} recorded (manifests only, no binaries).` }
      : { state: 'pending', detail: 'No artifact manifest has been recorded.' },
    emails: deliveries === null
      ? { state: 'unknown', detail: 'Delivery attempts are visible to administrators only.' }
      : deliveries > 0
        ? { state: 'done', detail: `${deliveries} delivery ${deliveries === 1 ? 'attempt' : 'attempts'} recorded.` }
        : { state: 'pending', detail: 'No feedback email has been attempted for this release.' },
  };

  const order: StageId[] = ['commit', 'ci', 'webhook', 'evidence', 'documents', 'emails'];
  const firstOpen = order.find(id => states[id].state === 'pending');
  return order.map(id => ({
    id,
    label: labels[id],
    state: states[id].state === 'pending' && id === firstOpen ? 'active' : states[id].state,
    detail: states[id].detail,
  }));
}

/** Number of stages the API can actually confirm as done (5, excluding untracked Webhook). */
export function stageProgress(journey: Stage[]): { done: number; total: number } {
  return { done: journey.filter(stage => stage.state === 'done').length, total: 5 };
}

function minutesSince(value: string): number {
  const time = new Date(value).getTime();
  if (Number.isNaN(time)) return Number.POSITIVE_INFINITY;
  return (Date.now() - time) / 60_000;
}

/**
 * COMPLETE means every confirmable stage is done. FAILED means a recorded
 * pipeline evidence item reports failure. COLLECTING is only claimed for a
 * release recorded in the last 15 minutes that is still incomplete.
 */
export function releaseStatus(release: Release, journey: Stage[], feedback: number | null): ReleaseStatus {
  if (journey.some(stage => stage.state === 'failed')) return 'FAILED';
  const { done, total } = stageProgress(journey);
  if (done >= total && (feedback === null || feedback > 0 || done === total)) return 'COMPLETE';
  if (done === 0) return minutesSince(release.createdAt) < 15 ? 'COLLECTING' : 'PENDING';
  return minutesSince(release.createdAt) < 15 ? 'COLLECTING' : 'PARTIAL';
}

/** Live refresh is only useful while a release can still gain records. */
export function isCollecting(status: ReleaseStatus): boolean {
  return status === 'COLLECTING' || status === 'PENDING' || status === 'PARTIAL';
}
