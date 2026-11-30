import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../AuthContext'
import { getCategories, getNotices } from '../noticeApi'

function formatDeadline(value) {
    if (!value) return 'No deadline provided'
    return new Date(value).toLocaleDateString(undefined, {
        day: 'numeric',
        month: 'short',
        year: 'numeric',
    })
}

function compareDeadlines(a, b) {
    if (!a.deadline) return b.deadline ? 1 : 0
    if (!b.deadline) return -1
    return new Date(a.deadline) - new Date(b.deadline)
}

export default function StudentDashboard() {
    const { user } = useAuth()
    const isStudent = user?.role === 'STUDENT'
    const [notices, setNotices] = useState([])
    const [categories, setCategories] = useState([])
    const [saved, setSaved] = useState([])
    const [query, setQuery] = useState('')
    const [categoryId, setCategoryId] = useState('')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [deadlineError, setDeadlineError] = useState('')

    useEffect(() => {
        let active = true
        Promise.all([getNotices(), getCategories()])
            .then(([noticeList, categoryList]) => {
                if (!active) return
                setNotices(noticeList)
                setCategories(categoryList)
            })
            .catch((err) => {
                if (active) setError(err.message)
            })
            .finally(() => {
                if (active) setLoading(false)
            })

        return () => { active = false }
    }, [])

    useEffect(() => {
        if (!isStudent) return undefined

        let active = true
        api('/api/profile/saved')
            .then((items) => {
                if (active) setSaved(items.sort(compareDeadlines))
            })
            .catch((err) => {
                if (active) setDeadlineError(err.message)
            })
        return () => { active = false }
    }, [isStudent])

    const categoryNames = useMemo(
        () => Object.fromEntries(categories.map((category) => [category.id, category.name])),
        [categories],
    )
    const filteredNotices = useMemo(() => {
        const normalizedQuery = query.trim().toLowerCase()
        return notices.filter((notice) => {
            const matchesCategory = !categoryId || notice.categoryId === categoryId
            const searchable = `${notice.title} ${notice.company} ${notice.location}`.toLowerCase()
            return matchesCategory && (!normalizedQuery || searchable.includes(normalizedQuery))
        })
    }, [notices, query, categoryId])

    return (
        <>
            {isStudent ? (
                <section className="card">
                    <h2>My deadlines</h2>
                    {deadlineError && <p className="msg error">{deadlineError}</p>}
                    {!deadlineError && saved.length === 0 && (
                        <p className="hint">Save an internship to keep its application deadline here.</p>
                    )}
                    {saved.slice(0, 3).map((item) => (
                        <div className="deadline-row" key={item.noticeId}>
                            <div>
                                <strong>{item.title}</strong>
                                <span className="sub">{item.company || 'Company not listed'}</span>
                            </div>
                            <span>{formatDeadline(item.deadline)}</span>
                        </div>
                    ))}
                    <Link to="/profile#my-internships">View My Internships and reminders</Link>
                </section>
            ) : !user ? (
                <section className="card guest-callout">
                    <div>
                        <h2>Track your deadlines</h2>
                        <p className="hint">Log in with a student account to save internships and set reminders.</p>
                    </div>
                    <Link className="btn small" to="/login">Login</Link>
                </section>
            ) : null}

            <section className="card">
                <div className="dashboard-heading">
                    <div>
                        <h2>Published internships</h2>
                        <p className="hint">Browse current opportunities from the Career Guidance Unit.</p>
                    </div>
                    <span className="badge off">{loading ? 'Loading' : `${filteredNotices.length} opportunities`}</span>
                </div>
                <div className="filter-row">
                    <label className="sr-only" htmlFor="notice-search">Search internships</label>
                    <input
                        id="notice-search"
                        type="search"
                        placeholder="Search title, company or location"
                        value={query}
                        onChange={(event) => setQuery(event.target.value)}
                    />
                    <label className="sr-only" htmlFor="notice-category">Filter by category</label>
                    <select id="notice-category" value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
                        <option value="">All categories</option>
                        {categories.map((category) => (
                            <option key={category.id} value={category.id}>{category.name}</option>
                        ))}
                    </select>
                </div>
                {error && <p className="msg error">{error}</p>}
                {loading && <p>Loading internships...</p>}
                {!loading && !error && filteredNotices.length === 0 && (
                    <p className="hint">{notices.length ? 'No internships match these filters.' : 'No published internships are available right now.'}</p>
                )}
                {!loading && !error && filteredNotices.length > 0 && (
                    <div className="notice-grid">
                        {filteredNotices.map((notice) => (
                            <article className="notice-card" key={notice.id}>
                                <div className="notice-card-heading">
                                    <div>
                                        <h3>{notice.title}</h3>
                                        <p>{notice.company || 'Company not listed'}</p>
                                    </div>
                                    {notice.flyerImageUrl && <span className="badge ok">Flyer</span>}
                                </div>
                                <p className="hint">{categoryNames[notice.categoryId] || 'Category not listed'} · {notice.workMode || 'Work mode not listed'}</p>
                                <div className="notice-card-footer">
                                    <span><strong>Apply by:</strong> {formatDeadline(notice.deadline)}</span>
                                    <Link className="btn small" to={`/internships/${encodeURIComponent(notice.id)}`}>View details</Link>
                                </div>
                            </article>
                        ))}
                    </div>
                )}
            </section>
        </>
    )
}
