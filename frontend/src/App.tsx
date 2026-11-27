import './styles/tokens.css';
import './styles/motion.css';
import './styles/global.css';

function App() {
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
