import { useEffect, useState, type FormEvent } from 'react';
import './styles/tokens.css';
import './styles/motion.css';
import './styles/global.css';

type FeedbackCategory = 'QUALITY' | 'COMMUNICATION' | 'DELIVERY_SPEED' | 'OTHER';
type FeedbackState = 'OPEN' | 'ANSWERED' | 'EXPIRED';

type PublicFeedback = {
  releaseId: string | null;
  summary: string | null;
  expiresAt: string;
  stakeholderType: string | null;
  state: FeedbackState;
};

const categories: { value: FeedbackCategory; label: string }[] = [
  { value: 'QUALITY', label: 'Quality' },
  { value: 'COMMUNICATION', label: 'Communication' },
  { value: 'DELIVERY_SPEED', label: 'Delivery speed' },
  { value: 'OTHER', label: 'Other' },
];

function PublicFeedbackPage({ token }: { token: string }) {
  const [feedback, setFeedback] = useState<PublicFeedback | null>(null);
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
    async function loadFeedback() {
      try {
        const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}`, {
          signal: controller.signal,
          headers: { Accept: 'application/json' },
        });
        if (!response.ok) {
          throw new Error(response.status === 404
            ? 'This feedback link is invalid or no longer available.'
            : 'We could not load this feedback link. Please try again.');
        }
        const data = await response.json() as PublicFeedback;
        setFeedback(data);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setLoadError(error instanceof Error ? error.message : 'We could not load this feedback link.');
      } finally {
        if (!controller.signal.aborted) setLoading(false);
      }
    }
    void loadFeedback();
    return () => controller.abort();
  }, [token]);

  async function submitFeedback(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (rating === null) {
      setSubmitError('Choose a rating before submitting.');
      return;
    }
    setSubmitting(true);
    setSubmitError('');
    try {
      const response = await fetch(`/api/v1/feedback/public/${encodeURIComponent(token)}/response`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ rating, category, comment: comment.trim() || null }),
      });
      if (response.status === 410) {
        setFeedback(current => current ? { ...current, state: 'EXPIRED' } : current);
        throw new Error('This feedback link has expired and can no longer be used.');
      }
      if (response.status === 409) {
        setFeedback(current => current ? { ...current, state: 'ANSWERED' } : current);
        throw new Error('Feedback has already been submitted for this link.');
      }
      if (!response.ok) throw new Error('Your feedback could not be submitted. Please try again.');
      setSubmitted(true);
    } catch (error) {
      setSubmitError(error instanceof Error ? error.message : 'Your feedback could not be submitted.');
    } finally {
      setSubmitting(false);
    }
  }

  const expiryDate = feedback?.expiresAt
    ? new Date(feedback.expiresAt).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' })
    : null;
  const isComplete = submitted || feedback?.state === 'ANSWERED';
  const isExpired = feedback?.state === 'EXPIRED';

  return (
    <main className="app-shell feedback-shell">
      <header className="topbar glass-card">
        <a className="brand" href="/" aria-label="Release-Trace home">
          <span className="brand-mark" aria-hidden="true">RT</span>
          <span>
            <span className="brand-name">Release-Trace</span>
            <span className="brand-caption">Evidence, from commit to report</span>
          </span>
        </a>
        <span className="environment-tag"><span className="status-dot" /> Stakeholder feedback</span>
      </header>

      <section className="feedback-layout" aria-labelledby="feedback-title">
        <div className="feedback-intro">
          <p className="eyebrow">Your perspective matters</p>
          <h1 id="feedback-title">Help us make<br /><em>the next release better.</em></h1>
          <p className="feedback-lede">A few thoughtful answers help the team understand what worked and where delivery can improve.</p>
        </div>

        <section className="glass-card feedback-card" aria-live="polite">
          {loading && <div className="feedback-message"><span className="feedback-spinner" aria-hidden="true" /><p>Loading your feedback link…</p></div>}

          {!loading && loadError && (
            <div className="feedback-message feedback-error" role="alert">
              <p className="eyebrow">Link unavailable</p>
              <h2>We couldn’t open this request.</h2>
              <p>{loadError}</p>
            </div>
          )}

          {!loading && !loadError && feedback && isExpired && (
            <div className="feedback-message">
              <p className="eyebrow">Request closed</p>
              <h2>This feedback link has expired.</h2>
              <p>The link is no longer accepting responses. Please contact the release team if you still need to share feedback.</p>
            </div>
          )}

          {!loading && !loadError && feedback && isComplete && !isExpired && (
            <div className="feedback-message feedback-success">
              <p className="eyebrow">Thank you</p>
              <h2>Your feedback is recorded.</h2>
              <p>Your response has been submitted successfully. This one-time link can’t be used again.</p>
            </div>
          )}

          {!loading && !loadError && feedback && feedback.state === 'OPEN' && !submitted && (
            <>
              <div className="feedback-release">
                <span className="release-label">Release</span>
                <strong>{feedback.releaseId}</strong>
                {expiryDate && <span className="expiry-note">Link expires {expiryDate}</span>}
              </div>
              <p className="release-summary">{feedback.summary}</p>

              <form className="feedback-form" onSubmit={submitFeedback}>
                <fieldset className="rating-fieldset">
                  <legend>How would you rate this release experience?</legend>
                  <p className="field-hint">Choose a score from 1 (needs work) to 5 (excellent).</p>
                  <div className="rating-options" role="radiogroup" aria-label="Rating from 1 to 5">
                    {[1, 2, 3, 4, 5].map(value => (
                      <button
                        className={`rating-option${rating === value ? ' is-selected' : ''}`}
                        key={value}
                        type="button"
                        role="radio"
                        aria-checked={rating === value}
                        aria-label={`${value} out of 5`}
                        onClick={() => { setRating(value); setSubmitError(''); }}
                      >
                        {value}
                      </button>
                    ))}
                  </div>
                  <div className="rating-scale" aria-hidden="true"><span>Needs work</span><span>Excellent</span></div>
                </fieldset>

                <label className="form-field" htmlFor="feedback-category">
                  <span>What area best describes your feedback?</span>
                  <select id="feedback-category" value={category} onChange={event => setCategory(event.target.value as FeedbackCategory)}>
                    {categories.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}
                  </select>
                </label>

                <label className="form-field" htmlFor="feedback-comment">
                  <span>Anything else you’d like us to know? <small>Optional</small></span>
                  <textarea
                    id="feedback-comment"
                    value={comment}
                    onChange={event => setComment(event.target.value)}
                    maxLength={1000}
                    rows={4}
                    placeholder="Share a note with the team…"
                  />
                  <span className="character-count">{comment.length}/1000</span>
                </label>

                {submitError && <p className="form-error" role="alert">{submitError}</p>}
                <button className="feedback-submit" type="submit" disabled={submitting}>
                  {submitting ? 'Submitting…' : 'Submit feedback'}
                </button>
                <p className="privacy-note">Your response is linked to this release for the organization that invited you. Don’t include passwords or private credentials.</p>
              </form>
            </>
          )}
        </section>
      </section>

      <footer className="footer"><span>RELEASE-TRACE</span><span>One-time feedback link</span></footer>
    </main>
  );
}

function App() {
  const feedbackMatch = window.location.pathname.match(/^\/feedback\/([^/]+)\/?$/);
  if (feedbackMatch) return <PublicFeedbackPage token={decodeURIComponent(feedbackMatch[1])} />;

  return (
    <main className="app-shell">
      <header className="topbar glass-card">
        <a className="brand" href="/" aria-label="Release-Trace home">
          <span className="brand-mark" aria-hidden="true">RT</span>
          <span>
            <span className="brand-name">Release-Trace</span>
            <span className="brand-caption">Evidence, from commit to report</span>
          </span>
        </a>
        <span className="environment-tag"><span className="status-dot" /> Development foundation</span>
      </header>

      <section className="hero" aria-labelledby="welcome-title">
        <p className="eyebrow">Release intelligence</p>
        <h1 id="welcome-title">Every release has a story.<br /><em>Keep its evidence together.</em></h1>
        <p className="hero-copy">Release-Trace will connect delivery events, verified evidence, and stakeholder reports in one clear place.</p>
      </section>

      <section className="content-grid" aria-label="Release overview">
        <article className="glass-card intro-card">
          <div className="card-heading">
            <div>
              <p className="eyebrow">Workspace</p>
              <h2>Your release ledger</h2>
            </div>
            <span className="status-chip status-pending"><span aria-hidden="true">◷</span> Awaiting data</span>
          </div>
          <div className="empty-state">
            <span className="empty-orbit" aria-hidden="true"><span /></span>
            <h3>No release events yet</h3>
            <p>When a connected CI/CD pipeline reports an event, its release record and evidence will appear here. Nothing is shown until real data arrives.</p>
          </div>
        </article>

        <aside className="glass-card side-card">
          <p className="eyebrow">Foundation</p>
          <h2>Built for traceability</h2>
          <ul className="principles">
            <li><span className="principle-mark">01</span><span>Evidence is sourced, hashed, and versioned.</span></li>
            <li><span className="principle-mark">02</span><span>Missing information stays clearly unavailable.</span></li>
            <li><span className="principle-mark">03</span><span>Reports are tailored to their audience.</span></li>
          </ul>
          <p className="foundation-note">D0 foundation screen · release features are not enabled yet.</p>
        </aside>
      </section>

      <footer className="footer"><span>RELEASE-TRACE</span><span>Development workspace</span></footer>
    </main>
  );
}

export default App;
