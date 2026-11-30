export type Role = 'ADMIN' | 'DEVELOPER' | 'SECURITY' | 'CLIENT' | 'VIEWER';
export type StakeholderType = 'DEVELOPER' | 'TESTER' | 'SECURITY' | 'CLIENT' | 'EXECUTIVE' | 'LEGAL';

export type UserSummary = {
  id: string;
  organizationId: string;
  fullName: string;
  email: string;
  role: Role;
  stakeholderType: StakeholderType;
  notificationsEnabled: boolean;
  createdAt: string;
};

export type AuthResponse = {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
};

export type Release = {
  id: string;
  releaseId: string;
  organizationId: string;
  provider: string;
  repository: string;
  commitSha: string;
  pipelineId: string;
  createdAt: string;
};

export type DashboardSummary = {
  releaseCount: number;
  evidenceCount: number;
  emailDeliveryAttempts: number;
  emailsSent: number;
  emailsFailed: number;
  averageFeedbackRating: number | null;
  feedbackResponseCount: number;
};

export type Evidence = {
  id: string;
  releaseRecordId: string;
  type: string;
  payloadJson: string;
  sha256Checksum: string;
  evidenceVersion: number;
  source: string;
  sourceIdentifier: string;
  collectedAt: string;
};

export type FeedbackSummary = {
  averageRating: number;
  responseCount: number;
  perRelease: { releaseId: string; averageRating: number; responseCount: number }[];
  mostReportedCategories: { category: string; count: number }[];
  latestComments: {
    releaseId: string;
    stakeholderType: StakeholderType;
    rating: number;
    category: string;
    comment: string;
    answeredAt: string;
  }[];
};

export type EmailSummary = {
  total: number;
  sent: number;
  failed: number;
  pending: number;
  retrying: number;
};

export type EmailDelivery = {
  id: string;
  releaseId: string;
  stakeholderType: string;
  recipientHint: string;
  subject: string;
  deliveryStatus: 'PENDING' | 'SENT' | 'FAILED' | 'RETRYING';
  attemptNumber: number;
  createdAt: string;
  sentAt: string | null;
};

export type EmailPreview = {
  releaseId: string;
  stakeholderType: string;
  recipientHint: string;
  subject: string;
  body: string;
  notificationsEnabled: boolean;
};

export type AuditEvent = {
  eventType: string;
  releaseId: string;
  details: string;
  occurredAt: string;
};

export type IntegrationStatus = {
  githubWebhookConfigured: boolean;
  gitlabWebhookConfigured: boolean;
  smtpHostConfigured: boolean;
  smtpCredentialsConfigured: boolean;
};

export type CreateUserPayload = {
  fullName: string;
  email: string;
  password: string;
  role: Role;
  stakeholderType: StakeholderType;
  notificationsEnabled: boolean;
};

export type SampleEventResult = {
  deliveryId: string;
  eventType: string;
  accepted: boolean;
  duplicate: boolean;
  publishedAt: string;
};

let accessToken: string | null = null;

export function setAccessToken(token: string | null): void {
  accessToken = token;
}

export class ApiError extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

async function request<T>(path: string, init: RequestInit = {}, authenticated = true): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json');
  if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  if (authenticated && accessToken) headers.set('Authorization', `Bearer ${accessToken}`);

  const response = await fetch(path, { ...init, headers, credentials: 'include' });
  if (!response.ok) {
    const problem = await response.json().catch(() => null) as { message?: string; error?: string; detail?: string } | null;
    const message = problem?.detail ?? problem?.message ?? problem?.error
      ?? (response.status === 401 ? 'Your session has expired. Sign in again.' : `Request failed (${response.status}).`);
    throw new ApiError(response.status, message);
  }
  if (response.status === 204) return undefined as T;
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  login: (email: string, password: string) => request<AuthResponse>('/api/v1/auth/login', {
    method: 'POST', body: JSON.stringify({ email, password }),
  }, false),
  register: (organizationName: string, fullName: string, email: string, password: string,
             stakeholderType: StakeholderType) => request<AuthResponse>('/api/v1/auth/register', {
    method: 'POST', body: JSON.stringify({ organizationName, fullName, email, password, stakeholderType }),
  }, false),
  refresh: () => request<AuthResponse>('/api/v1/auth/refresh', { method: 'POST' }, false),
  logout: () => request<void>('/api/v1/auth/logout', { method: 'POST' }, false),
  releases: () => request<Release[]>('/api/v1/releases'),
  release: (releaseId: string) => request<Release>(`/api/v1/releases/${encodeURIComponent(releaseId)}`),
  dashboard: () => request<DashboardSummary>('/api/v1/dashboard/summary'),
  evidence: (releaseId: string) => request<Evidence[]>(`/api/v1/releases/${encodeURIComponent(releaseId)}/evidence`),
  feedbackSummary: () => request<FeedbackSummary>('/api/v1/feedback/summary'),
  feedbackSummaryForRelease: (releaseId: string) => request<FeedbackSummary>(`/api/v1/releases/${encodeURIComponent(releaseId)}/feedback`),
  requestFeedback: (releaseId: string) => request<{ releaseId: string; eligibleRecipients: number; requested: number; alreadyActive: number; emailSent: number; emailFailed: number }>(
    `/api/v1/releases/${encodeURIComponent(releaseId)}/feedback-requests`, { method: 'POST' }),
  users: () => request<UserSummary[]>('/api/v1/users'),
  updateNotifications: (userId: string, enabled: boolean) => request<UserSummary>(
    `/api/v1/users/${encodeURIComponent(userId)}/notifications`, { method: 'PATCH', body: JSON.stringify({ enabled }) }),
  emailSummary: () => request<EmailSummary>('/api/v1/emails/summary'),
  emailDeliveries: () => request<EmailDelivery[]>('/api/v1/emails/deliveries?limit=100'),
  emailPreview: (releaseId: string, stakeholderUserId: string) => {
    const query = new URLSearchParams({ releaseId, stakeholderUserId });
    return request<EmailPreview>(`/api/v1/emails/preview?${query.toString()}`);
  },
  auditEvents: () => request<AuditEvent[]>('/api/v1/audit/events?limit=100'),
  integrationStatus: () => request<IntegrationStatus>('/api/v1/settings/integrations/status'),
  createUser: (payload: CreateUserPayload) => request<UserSummary>('/api/v1/users', {
    method: 'POST', body: JSON.stringify(payload),
  }),
  sampleGitHubEvent: (kind: 'push' | 'failed-pipeline') => request<SampleEventResult>(
    `/api/v1/dev/sample-events/github?kind=${kind}`, { method: 'POST' }),
};
