import { useEffect, useId, useRef, useState, type CSSProperties, type ReactNode } from 'react';
import { useReducedMotion } from './appearance';

/* ---------- icons: inline SVG, currentColor, no icon library ---------- */

export type IconName =
  | 'dashboard' | 'releases' | 'team' | 'emails' | 'feedback' | 'audit'
  | 'settings' | 'check' | 'half' | 'cross' | 'dot' | 'sparkle' | 'search'
  | 'copy' | 'chevron' | 'external' | 'lock' | 'signout' | 'clock';

const paths: Record<IconName, ReactNode> = {
  dashboard: <><rect x="2.5" y="2.5" width="5" height="5" rx="1.2" /><rect x="8.5" y="2.5" width="5" height="5" rx="1.2" /><rect x="2.5" y="8.5" width="5" height="5" rx="1.2" /><rect x="8.5" y="8.5" width="5" height="5" rx="1.2" /></>,
  releases: <><path d="M2.5 8h6" /><path d="M6.5 4.5 10 8l-3.5 3.5" /><path d="M13 2.5v11" /></>,
  team: <><circle cx="6" cy="5.5" r="2.5" /><path d="M2 13c0-2.2 1.8-3.5 4-3.5s4 1.3 4 3.5" /><path d="M11 6.5a2 2 0 1 0 0-4" /><path d="M11.5 9.6c1.5.2 2.5 1.3 2.5 3" /></>,
  emails: <><rect x="2" y="3.5" width="12" height="9" rx="1.5" /><path d="m2.6 4.4 5.4 4 5.4-4" /></>,
  feedback: <><path d="M8 2.5 9.6 6l3.9.4-2.9 2.6.8 3.8L8 11l-3.4 1.8.8-3.8L2.5 6.4 6.4 6z" /></>,
  audit: <><path d="M3 2.5h7l3 3v8H3z" /><path d="M5.2 6.5h5.6M5.2 9h5.6M5.2 11.5h3.4" /></>,
  settings: <><circle cx="8" cy="8" r="2.1" /><path d="M8 1.6v1.6M8 12.8v1.6M1.6 8h1.6M12.8 8h1.6M3.5 3.5l1.1 1.1M11.4 11.4l1.1 1.1M12.5 3.5l-1.1 1.1M4.6 11.4l-1.1 1.1" /></>,
  check: <path d="m3 8.4 3.2 3.1L13 4.6" />,
  half: <><circle cx="8" cy="8" r="5.2" /><path d="M8 2.8v10.4" /><path d="M8 2.8a5.2 5.2 0 0 1 0 10.4z" fill="currentColor" stroke="none" /></>,
  cross: <><circle cx="8" cy="8" r="5.2" /><path d="m6 6 4 4M10 6l-4 4" /></>,
  dot: <circle cx="8" cy="8" r="3.4" fill="currentColor" stroke="none" />,
  sparkle: <><path d="M8 2v3M8 11v3M2 8h3M11 8h3" /><path d="m4.4 4.4 1.5 1.5M10.1 10.1l1.5 1.5M11.6 4.4l-1.5 1.5M5.9 10.1l-1.5 1.5" /></>,
  search: <><circle cx="7.2" cy="7.2" r="4.2" /><path d="m10.4 10.4 3 3" /></>,
  copy: <><rect x="5.5" y="5.5" width="8" height="8" rx="1.4" /><path d="M3.5 10.5H3a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1h6.5a1 1 0 0 1 1 1v.5" /></>,
  chevron: <path d="m5 6.5 3 3 3-3" />,
  external: <><path d="M6 3.5H3.5v9h9V10" /><path d="M9 3.5h3.5V7" /><path d="m8 8 4.2-4.2" /></>,
  lock: <><rect x="3" y="7" width="10" height="6.5" rx="1.4" /><path d="M5.5 7V5.5a2.5 2.5 0 0 1 5 0V7" /></>,
  signout: <><path d="M6.5 14H3.5v-12h3" /><path d="M10 5.5 12.5 8 10 10.5" /><path d="M6 8h6.5" /></>,
  clock: <><circle cx="8" cy="8" r="5.4" /><path d="M8 5v3.3l2.2 1.3" /></>,
};

export function Icon({ name, size = 16, className = '' }: { name: IconName; size?: number; className?: string }) {
  return <svg aria-hidden="true" className={`icon ${className}`.trim()} width={size} height={size} viewBox="0 0 16 16"
    fill="none" stroke="currentColor" strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round">{paths[name]}</svg>;
}

/* ---------- layout primitives ---------- */

export function Card({ children, solid = false, className = '', style }: { children: ReactNode; solid?: boolean; className?: string; style?: CSSProperties }) {
  return <section className={`card ${solid ? 'card-solid' : 'card-glass'} ${className}`.trim()} style={style}>{children}</section>;
}

export function CardHead({ title, hint, action, id }: { title: string; hint?: string; action?: ReactNode; id?: string }) {
  return <div className="card-head">
    <div>
      <h2 id={id}>{title}</h2>
      {hint && <p className="card-hint">{hint}</p>}
    </div>
    {action}
  </div>;
}

export function PageHead({ title, subtitle, actions }: { title: string; subtitle?: string; actions?: ReactNode }) {
  return <header className="page-head">
    <div>
      <h1>{title}</h1>
      {subtitle && <p>{subtitle}</p>}
    </div>
    {actions && <div className="page-head-actions">{actions}</div>}
  </header>;
}

/* ---------- status ---------- */

export type ChipStatus = 'COMPLETE' | 'PARTIAL' | 'FAILED' | 'PENDING' | 'COLLECTING'
  | 'SENT' | 'RETRYING' | 'ANSWERED' | 'EXPIRED' | 'OPEN' | 'CONFIGURED' | 'NOT_CONFIGURED';

const chipMeta: Record<ChipStatus, { icon: IconName; label: string; tone: string }> = {
  COMPLETE: { icon: 'check', label: 'Complete', tone: 'complete' },
  PARTIAL: { icon: 'half', label: 'Partial', tone: 'partial' },
  FAILED: { icon: 'cross', label: 'Failed', tone: 'failed' },
  PENDING: { icon: 'dot', label: 'Pending', tone: 'pending' },
  COLLECTING: { icon: 'sparkle', label: 'Collecting', tone: 'collecting' },
  SENT: { icon: 'check', label: 'Sent', tone: 'complete' },
  RETRYING: { icon: 'clock', label: 'Retrying', tone: 'partial' },
  ANSWERED: { icon: 'check', label: 'Answered', tone: 'complete' },
  EXPIRED: { icon: 'cross', label: 'Expired', tone: 'failed' },
  OPEN: { icon: 'dot', label: 'Open', tone: 'collecting' },
  CONFIGURED: { icon: 'check', label: 'Configured', tone: 'complete' },
  NOT_CONFIGURED: { icon: 'cross', label: 'Not configured', tone: 'failed' },
};

/** Every status is icon + text; colour is never the only signal. */
export function StatusChip({ status, label }: { status: ChipStatus | string; label?: string }) {
  const key = (status.toUpperCase().replace(/[\s-]/g, '_') as ChipStatus);
  const meta = chipMeta[key];
  const tone = meta?.tone ?? 'pending';
  const text = label ?? meta?.label ?? status.toLowerCase().replace(/_/g, ' ').replace(/^\w/, letter => letter.toUpperCase());
  return <span className={`chip chip-${tone}`}>
    <Icon name={meta?.icon ?? 'dot'} size={13} />
    <span>{text}</span>
  </span>;
}

/* ---------- numbers ---------- */

function formatNumber(value: number, decimals: number): string {
  return new Intl.NumberFormat(undefined, { minimumFractionDigits: decimals, maximumFractionDigits: decimals }).format(value);
}

/** Counts up once on mount. Instant when motion is reduced. */
export function CountUp({ value, decimals = 0, suffix = '' }: { value: number; decimals?: number; suffix?: string }) {
  const reduced = useReducedMotion();
  const [shown, setShown] = useState(reduced ? value : 0);
  const frame = useRef(0);
  useEffect(() => {
    if (reduced) { setShown(value); return; }
    const start = performance.now();
    const from = 0;
    const step = (now: number) => {
      const progress = Math.min(1, (now - start) / 420);
      const eased = 1 - Math.pow(1 - progress, 3);
      setShown(from + (value - from) * eased);
      if (progress < 1) frame.current = requestAnimationFrame(step);
    };
    frame.current = requestAnimationFrame(step);
    return () => cancelAnimationFrame(frame.current);
  }, [value, reduced]);
  return <>{formatNumber(shown, decimals)}{suffix}</>;
}

export function StatCard({ label, value, note, decimals = 0, suffix = '', href }: { label: string; value: number | null; note: string; decimals?: number; suffix?: string; href?: string }) {
  const content = <>
    <span className="stat-label">{label}</span>
    <strong className="stat-value">{value === null ? '—' : <CountUp value={value} decimals={decimals} suffix={suffix} />}</strong>
    <span className="stat-note">{note}</span>
  </>;
  return href
    ? <a className="stat card card-glass" href={href}>{content}</a>
    : <div className="stat card card-glass">{content}</div>;
}

export function ProgressBar({ value, label }: { value: number; label: string }) {
  const clamped = Math.max(0, Math.min(100, value));
  return <div className="bar" role="progressbar" aria-label={label} aria-valuenow={Math.round(clamped)} aria-valuemin={0} aria-valuemax={100}>
    <span style={{ width: `${clamped}%` }} />
  </div>;
}

/* ---------- states ---------- */

export function Skeleton({ lines = 3, height = 14 }: { lines?: number; height?: number }) {
  return <div className="skeleton" aria-hidden="true">
    {Array.from({ length: lines }, (_, index) => (
      <span key={index} style={{ height, width: `${92 - index * 12}%`, animationDelay: `${index * 120}ms` }} />
    ))}
  </div>;
}

export function LoadingBlock({ label = 'Loading workspace data', rows = 3 }: { label?: string; rows?: number }) {
  return <div className="loading-block" role="status" aria-live="polite">
    <span className="sr-only">{label}</span>
    <Skeleton lines={rows} />
  </div>;
}

export function EmptyState({ title, detail, action }: { title: string; detail: string; action?: ReactNode }) {
  return <div className="state state-empty">
    <span className="state-mark" aria-hidden="true"><Icon name="sparkle" size={20} /></span>
    <h3>{title}</h3>
    <p>{detail}</p>
    {action && <div className="state-action">{action}</div>}
  </div>;
}

export function ErrorState({ message, retry }: { message: string; retry: () => void }) {
  return <div className="state state-error" role="alert">
    <span className="state-mark" aria-hidden="true"><Icon name="cross" size={20} /></span>
    <h3>We couldn’t load this view</h3>
    <p>{message}</p>
    <div className="state-action"><button className="btn btn-primary" type="button" onClick={retry}>Retry</button></div>
  </div>;
}

/* ---------- controls ---------- */

export function Toggle({ checked, onChange, label, disabled }: { checked: boolean; onChange: (next: boolean) => void; label: string; disabled?: boolean }) {
  return <button type="button" role="switch" aria-checked={checked} aria-label={label} disabled={disabled}
    className={`toggle${checked ? ' is-on' : ''}`} onClick={() => onChange(!checked)}>
    <span className="toggle-knob" aria-hidden="true" />
  </button>;
}

export function CopyButton({ value, label = 'Copy' }: { value: string; label?: string }) {
  const [copied, setCopied] = useState(false);
  async function copy() {
    try {
      await navigator.clipboard.writeText(value);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch { setCopied(false); }
  }
  return <button className="btn btn-quiet btn-copy" type="button" onClick={() => void copy()}>
    <Icon name={copied ? 'check' : 'copy'} size={14} />{copied ? 'Copied' : label}
  </button>;
}

/**
 * Checksums are shown as their first 8 characters; the full value is one
 * deliberate click away, and always copyable.
 */
export function HashValue({ value }: { value: string }) {
  const [full, setFull] = useState(false);
  const id = useId();
  return <span className="hash">
    <code id={id}>{full ? value : `${value.slice(0, 8)}…`}</code>
    <button className="hash-toggle" type="button" aria-expanded={full} onClick={() => setFull(current => !current)}>
      {full ? 'Show less' : 'Show full'}
    </button>
    <CopyButton value={value} label="Copy hash" />
  </span>;
}

export function Tabs<T extends string>({ tabs, active, onChange, label }: { tabs: { id: T; label: string; count?: number }[]; active: T; onChange: (id: T) => void; label: string }) {
  function onKeyDown(event: React.KeyboardEvent<HTMLDivElement>) {
    const index = tabs.findIndex(tab => tab.id === active);
    if (event.key !== 'ArrowRight' && event.key !== 'ArrowLeft') return;
    event.preventDefault();
    const next = event.key === 'ArrowRight' ? (index + 1) % tabs.length : (index - 1 + tabs.length) % tabs.length;
    onChange(tabs[next].id);
    const buttons = event.currentTarget.querySelectorAll<HTMLButtonElement>('[role="tab"]');
    buttons[next]?.focus();
  }
  return <div className="tabs" role="tablist" aria-label={label} onKeyDown={onKeyDown}>
    {tabs.map(tab => <button key={tab.id} role="tab" type="button" className={`tab${tab.id === active ? ' is-active' : ''}`}
      aria-selected={tab.id === active} tabIndex={tab.id === active ? 0 : -1} onClick={() => onChange(tab.id)}>
      {tab.label}{typeof tab.count === 'number' ? <span className="tab-count">{tab.count}</span> : null}
    </button>)}
  </div>;
}

export function Avatar({ name, size = 32 }: { name: string; size?: number }) {
  const initials = name.trim().split(/\s+/).slice(0, 2).map(part => part[0]?.toUpperCase() ?? '').join('');
  return <span className="avatar" style={{ width: size, height: size, fontSize: Math.round(size * 0.36) }} aria-hidden="true">{initials || '?'}</span>;
}

/** Staggers the reveal of list rows: 40ms apart, capped well under 400ms total. */
export function stagger(index: number): CSSProperties {
  return { animationDelay: `${Math.min(index, 8) * 40}ms` };
}
