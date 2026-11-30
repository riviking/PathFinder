import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import Layout from '../Layout'

function startOfMonth(date) {
    return new Date(date.getFullYear(), date.getMonth(), 1)
}

function sameDay(a, b) {
    return a.getFullYear() === b.getFullYear()
        && a.getMonth() === b.getMonth()
        && a.getDate() === b.getDate()
}

export default function DeadlineCalendar() {
    const [items, setItems] = useState([])
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [month, setMonth] = useState(() => startOfMonth(new Date()))
    const [selected, setSelected] = useState(() => new Date())

    useEffect(() => {
        api('/api/profile/saved')
            .then(setItems)
            .catch((err) => setError(err.message))
            .finally(() => setLoading(false))
    }, [])

    const events = useMemo(() => {
        const result = new Map()
        items.forEach((item) => {
            if (!item.deadline) return
            const date = new Date(item.deadline)
            const key = `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`
            result.set(key, [...(result.get(key) || []), item])
        })
        return result
    }, [items])

    const monthStart = startOfMonth(month)
    const mondayOffset = (monthStart.getDay() + 6) % 7
    const gridStart = new Date(monthStart)
    gridStart.setDate(gridStart.getDate() - mondayOffset)
    const days = Array.from({ length: 42 }, (_, index) => {
        const date = new Date(gridStart)
        date.setDate(gridStart.getDate() + index)
        return date
    })

    const selectedKey = `${selected.getFullYear()}-${selected.getMonth()}-${selected.getDate()}`
    const selectedItems = events.get(selectedKey) || []

    function moveMonth(amount) {
        setMonth((current) => new Date(current.getFullYear(), current.getMonth() + amount, 1))
    }

    return (
        <Layout title="My deadlines" subtitle="Track application deadlines for internships in My Internships."
                back={{ to: '/profile', label: 'Back to Student Profile' }}>
            {error && <p className="msg error">{error}</p>}
            {loading ? <p>Loading deadlines...</p> : (
                <div className="calendar-layout">
                    <section className="calendar-panel">
                        <div className="calendar-toolbar">
                            <h2>{month.toLocaleDateString(undefined, { month: 'long', year: 'numeric' })}</h2>
                            <div className="btn-row">
                                <button className="btn secondary small" type="button" onClick={() => moveMonth(-1)}>Previous</button>
                                <button className="btn secondary small" type="button" onClick={() => { setMonth(startOfMonth(new Date())); setSelected(new Date()) }}>Today</button>
                                <button className="btn secondary small" type="button" onClick={() => moveMonth(1)}>Next</button>
                            </div>
                        </div>
                        <div className="calendar-weekdays">
                            {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map((day) => <span key={day}>{day}</span>)}
                        </div>
                        <div className="calendar-grid">
                            {days.map((date) => {
                                const key = `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`
                                const dayItems = events.get(key) || []
                                const outside = date.getMonth() !== month.getMonth()
                                return (
                                    <button
                                        type="button"
                                        key={key}
                                        className={`calendar-day${outside ? ' outside' : ''}${sameDay(date, selected) ? ' selected' : ''}`}
                                        onClick={() => setSelected(date)}
                                    >
                                        <strong>{date.getDate()}</strong>
                                        {dayItems.slice(0, 2).map((item) => (
                                            <span className="calendar-event" key={item.noticeId}>{item.title}</span>
                                        ))}
                                        {dayItems.length > 2 && <span className="calendar-event">+{dayItems.length - 2} more</span>}
                                    </button>
                                )
                            })}
                        </div>
                    </section>

                    <aside className="selected-deadlines">
                        <span className="hint">Closing on</span>
                        <h2>{selected.toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}</h2>
                        <p className="hint">{selectedItems.length} internship deadline{selectedItems.length === 1 ? '' : 's'}</p>
                        {selectedItems.map((item) => (
                            <article className="deadline-card" key={item.noticeId}>
                                <h3>{item.title}</h3>
                                <p className="hint">{item.company || 'Company not listed'}</p>
                                <Link className="btn small" to={`/internships/${encodeURIComponent(item.noticeId)}`}>View details</Link>
                            </article>
                        ))}
                        {selectedItems.length === 0 && <p className="hint">No saved internships close on this date.</p>}
                    </aside>
                </div>
            )}
        </Layout>
    )
}
