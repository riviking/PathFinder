// Left panel of the login and register pages: original illustration, no photo files needed.
const line = { fill: 'none', stroke: '#f0d98a', strokeWidth: 1.8, strokeLinecap: 'round', strokeLinejoin: 'round' }

export default function AuthArt({ note, admin }) {
    return (
        <aside className="auth-art">
            <div className="auth-art-text">
                <div className="eyebrow">University of Kelaniya</div>
                <h2>PathFinder</h2>
                <p>{admin ? "Administrator access" : "Career Guidance Unit internship platform"}</p>
            </div>
            <svg viewBox="0 0 520 300" className="auth-art-svg" aria-hidden="true">
                <g {...line}>
                    <path d="M20 270h480" />
                    <path d="M70 270v-80h170v80M58 190l97-52 97 52M90 270v-70M122 270v-70M154 270v-70M186 270v-70M218 270v-70" />
                    <path d="M290 270V110h54v160M283 110l34-32 34 32M317 78V54M303 140h28M303 172h28M303 204h28" />
                    <circle cx="317" cy="126" r="10" />
                    <path d="M380 270v-58h110v58M370 212l65-38 65 38M405 270v-34h26v34" />
                    <path d="M120 96c18-12 40-12 58 0v30c-18-12-40-12-58 0zM178 96c18-12 40-12 58 0v30c-18-12-40-12-58 0z" />
                </g>
                <g fill="#f0d98a" opacity=".6">
                    <circle cx="60" cy="50" r="2" /><circle cx="150" cy="30" r="1.6" /><circle cx="430" cy="48" r="2" /><circle cx="490" cy="100" r="1.6" /><circle cx="360" cy="26" r="1.6" />
                </g>
            </svg>
            {note && <p className="auth-art-note">{note}</p>}
        </aside>
    )
}
