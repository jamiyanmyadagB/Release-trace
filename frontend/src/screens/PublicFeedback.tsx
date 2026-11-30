import { useEffect, useState, type FormEvent } from 'react';
import { Icon } from '../ui';

type FeedbackCategory = 'QUALITY' | 'COMMUNICATION' | 'DELIVERY_SPEED' | 'OTHER';
type FeedbackState = 'OPEN' | 'ANSWERED' | 'EXPIRED';
type PublicFeedbackPayload = { releaseId: string | null; summary: string | null; expiresAt: string; stakeholderType: string | null; state: FeedbackState };

const categories: { value: FeedbackCategory; label: string }[] = [
  { value: 'QUALITY', label: 'Quality' },
  { value: 'COMMUNICATION', label: 'Communication' },
  { value: 'DELIVERY_SPEED', label: 'Delivery speed' },
  { value: 'OTHER', label: 'Other' },
];

function longDate(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return new Intl.DateTimeFormat(undefined, { year: 'numeric', month: 'long', day: 'numeric' }).format(date);
}

/** Public, unauthenticated page reached from a one-time email link. */
export function PublicFeedback({ token }: { token: string }) {
  const [feedback, setFeedback] = useState<PublicFeedbackPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [rating, setRating] = useState<number | null>(null);
  const [category, setCategory] = useState<FeedbackCategory>('QUALITY');
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [submitted, setSubmitted] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    async function load() {
      try {
        const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}`, {
          signal: controller.signal, headers: { Accept: 'application/json' },
        });
        if (!response.ok) throw new Error(response.status === 404
          ? 'This feedback link is invalid or no longer available.'
          : 'We could not load this feedback link. Please try again.');
        setFeedback(await response.json() as PublicFeedbackPayload);
      } catch (problem) {
        if (problem instanceof DOMException && problem.name === 'AbortError') return;
        setLoadError(problem instanceof Error ? problem.message : 'We could not load this feedback link.');
      } finally { if (!controller.signal.aborted) setLoading(false); }
    }
    void load();
    return () => controller.abort();
  }, [token]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (rating === null) { setSubmitError('Choose a rating before submitting.'); return; }
    setSubmitting(true);
    setSubmitError('');
    try {
      const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}/response`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ rating, category, comment: comment.trim() || null }),
      });
      if (response.status === 410) { setFeedback(current => current ? { ...current, state: 'EXPIRED' } : current); throw new Error('This feedback link has expired and can no longer be used.'); }
      if (response.status === 409) { setFeedback(current => current ? { ...current, state: 'ANSWERED' } : current); throw new Error('Feedback has already been submitted for this link.'); }
      if (!response.ok) throw new Error('Your feedback could not be submitted. Please try again.');
      setSubmitted(true);
    } catch (problem) {
      setSubmitError(problem instanceof Error ? problem.message : 'Your feedback could not be submitted.');
    } finally { setSubmitting(false); }
  }

  const expired = feedback?.state === 'EXPIRED';
  const answered = submitted || feedback?.state === 'ANSWERED';

  return <main className="public">
    <div className="orb orb-rose" aria-hidden="true" />
    <div className="orb orb-orchid" aria-hidden="true" />
    <header className="public-top">
      <span className="side-brand"><span className="side-brand-mark" aria-hidden="true">RT</span><span className="side-brand-name">Release-Trace</span></span>
      <span className="tag">Stakeholder feedback</span>
    </header>

    <div className="public-grid">
      <section className="public-intro">
        <p className="eyebrow">Your perspective matters</p>
        <h1>Help us make<br /><em>the next release better.</em></h1>
        <p>A few thoughtful answers help the team understand what worked and where delivery can improve.</p>
      </section>

      <section className="card public-card" aria-live="polite">
        {loading && <div className="public-state"><span className="spinner" aria-hidden="true" /><p>Loading your feedback link…</p></div>}
        {!loading && loadError && <div className="public-state">
          <h2>We couldn’t open this request</h2><p>{loadError}</p>
        </div>}
        {!loading && !loadError && feedback && expired && <div className="public-state">
          <h2>This link has expired</h2><p>The link no longer accepts responses. Contact the release team if you still need to share feedback.</p>
        </div>}
        {!loading && !loadError && feedback && answered && !expired && <div className="public-state">
          <span className="big-check" aria-hidden="true"><Icon name="check" size={22} /></span>
          <h2>Your feedback is recorded</h2><p>Your response is in. This one-time link can’t be used again.</p>
        </div>}
        {!loading && !loadError && feedback && feedback.state === 'OPEN' && !submitted && <>
          <div className="public-release">
            <span className="field-label">Release</span>
            <strong>{feedback.releaseId}</strong>
            <span className="data-note">Link expires {longDate(feedback.expiresAt)}</span>
          </div>
          {feedback.summary && <p className="public-summary">{feedback.summary}</p>}
          <form className="public-form" onSubmit={submit}>
            <fieldset className="rating">
              <legend>How would you rate this release experience?</legend>
              <p className="data-note">1 needs work · 5 excellent</p>
              <div className="rating-row" role="radiogroup" aria-label="Rating from 1 to 5">
                {[1, 2, 3, 4, 5].map(value => <button key={value} type="button" role="radio" aria-checked={rating === value}
                  aria-label={`${value} out of 5`} className={`rating-btn${rating === value ? ' is-selected' : ''}`}
                  onClick={() => { setRating(value); setSubmitError(''); }}>{value}</button>)}
              </div>
            </fieldset>
            <label className="field"><span>What is this about?</span>
              <select value={category} onChange={event => setCategory(event.target.value as FeedbackCategory)}>
                {categories.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
            <label className="field"><span>Anything else we should know? <small>Optional</small></span>
              <textarea value={comment} onChange={event => setComment(event.target.value)} maxLength={1000} rows={4} placeholder="Share a note with the team…" />
              <small>{comment.length}/1000</small>
            </label>
            {submitError && <p className="form-error" role="alert">{submitError}</p>}
            <button className="btn btn-primary btn-wide" type="submit" disabled={submitting}>{submitting ? 'Submitting…' : 'Submit feedback'}</button>
            <p className="data-note">Your response is linked to this release for the organization that invited you. Don’t include passwords or private credentials.</p>
          </form>
        </>}
      </section>
    </div>
    <footer className="public-foot"><span>RELEASE-TRACE</span><span>One-time feedback link</span></footer>
  </main>;
}
