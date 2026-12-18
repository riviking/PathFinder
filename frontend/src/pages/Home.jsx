import Layout from '../Layout'
import StudentDashboard from './StudentDashboard'

// Original illustrations (inline SVG), so no photo files are needed.
const stroke = { fill: 'none', stroke: 'currentColor', strokeWidth: 1.6, strokeLinecap: 'round', strokeLinejoin: 'round' }

function CampusArt() {
    // A simple academic skyline: library with columns, clock tower and an open book.
    return (
        <svg className="hero-art" viewBox="0 0 520 260" aria-hidden="true">
            <g {...stroke} stroke="#f0d98a" opacity=".9">
                <path d="M20 230h480" />
                <path d="M60 230v-70h150v70M50 160l85-45 85 45M80 230v-60M110 230v-60M140 230v-60M170 230v-60M200 230v-60" />
                <path d="M250 230V90h50v140M244 90l31-30 31 30M275 60V40M262 120h26M262 150h26M262 180h26" />
                <circle cx="275" cy="105" r="9" />
                <path d="M340 230v-50h120v50M330 180l70-34 70 34M360 230v-30h24v30M410 230v-30h24v30" />
                <path d="M150 100c15-10 35-10 50 0v26c-15-10-35-10-50 0zM200 100c15-10 35-10 50 0v26c-15-10-35-10-50 0z" transform="translate(-40 -50)" />
            </g>
            <g fill="#f0d98a" opacity=".55">
                <circle cx="70" cy="50" r="2" /><circle cx="120" cy="30" r="1.6" /><circle cx="440" cy="40" r="2" /><circle cx="490" cy="80" r="1.6" /><circle cx="380" cy="24" r="1.6" />
            </g>
        </svg>
    )
}

const steps = [
    { title: 'Browse', text: 'Every internship notice published by the Career Guidance Unit, with the original company flyer.',
      icon: <svg viewBox="0 0 48 48" {...stroke}><circle cx="21" cy="21" r="12" /><path d="M30 30l11 11M15 21h12M21 15v12" /></svg> },
    { title: 'Save and plan', text: 'Save notices, set a reminder, and follow your deadlines on a calendar.',
      icon: <svg viewBox="0 0 48 48" {...stroke}><rect x="7" y="10" width="34" height="31" rx="3" /><path d="M7 19h34M16 6v8M32 6v8M16 28h6M26 28h6M16 34h6" /></svg> },
    { title: 'Apply', text: 'Open the notice, read the details and apply through the company link before the deadline.',
      icon: <svg viewBox="0 0 48 48" {...stroke}><path d="M10 6h20l8 8v28H10z" /><path d="M30 6v8h8M16 24h16M16 31h16M16 38h9" /></svg> },
]

export default function Home() {
    return (
        <Layout title="Internship Opportunities" subtitle="Browse published internships and upcoming application deadlines.">
            <section className="hero">
                <div className="hero-text">
                    <div className="eyebrow">Career Guidance Unit</div>
                    <h2>Internship opportunities for the students of the University of Kelaniya</h2>
                    <p>One place for every notice from the Career Guidance Unit, with the company flyer and the deadline.</p>
                    <a className="btn" href="#notices">View opportunities</a>
                </div>
                <CampusArt />
            </section>
            <nav className="quick-tabs reveal" aria-label="Quick links">
                <a className="primary" href="#notices">Internships</a>
                <a href="/deadlines">My deadlines</a>
                <a href="/profile">My profile</a>
                <a href="https://www.kln.ac.lk/" target="_blank" rel="noreferrer">University site</a>
            </nav>
            <div id="notices"><StudentDashboard /></div>
            <h2 className="section-title reveal">How it works</h2>
            <div className="steps">
                {steps.map((s, i) => (
                    <div className="step reveal" style={{ transitionDelay: `${i * 90}ms` }} key={s.title}>
                        <div className="step-icon">{s.icon}</div>
                        <h3>{s.title}</h3>
                        <p>{s.text}</p>
                    </div>
                ))}
            </div>
        </Layout>
    )
}
