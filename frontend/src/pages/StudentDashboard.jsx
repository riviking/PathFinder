import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../AuthContext'
import { getCategories, getNotices } from '../noticeApi'
import { messageAdminAboutInternship } from '../chatApi'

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
    const navigate = useNavigate()
    const isStudent = user?.role === 'STUDENT'
    const [notices, setNotices] = useState([])
    const [categories, setCategories] = useState([])
    const [saved, setSaved] = useState([])
    const [query, setQuery] = useState('')
    const [searchOpen, setSearchOpen] = useState(false)
    const [activeSuggestion, setActiveSuggestion] = useState(-1)
    const suggestionListRef = useRef(null)
    const [filters, setFilters] = useState({
        categoryId: '',
        year: '',
        faculty: '',
        workMode: '',
        location: '',
        compensation: '',
    })
    const [sortBy, setSortBy] = useState('deadline')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [deadlineError, setDeadlineError] = useState('')
    const [messagingId, setMessagingId] = useState('')
    const [messageStatus, setMessageStatus] = useState('')

    useEffect(() => {
        let active = true

        // Load categories first (smaller dataset, show sooner)
        getCategories()
            .then((categoryList) => {
                if (!active) return
                setCategories(categoryList)
            })
            .catch((err) => {
                if (active) setError(err.message)
            });

        // Load notices in parallel
        getNotices()
            .then((noticeList) => {
                if (!active) return
                setNotices(noticeList.sort((a, b) => new Date(b.publishedAt || 0) - new Date(a.publishedAt || 0)))
            })
            .catch((err) => {
                if (active) setError(err.message)
            })
            .finally(() => {
                if (active) setLoading(false)
            });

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
    const filterOptions = useMemo(() => ({
        years: [...new Set(notices.flatMap((notice) => notice.eligibleYears || []))].sort((a, b) => a - b),
        faculties: [...new Set(notices.flatMap((notice) => notice.eligibleFaculties || []))].sort(),
        workModes: [...new Set(notices.map((notice) => notice.workMode).filter(Boolean))].sort(),
        locations: [...new Set(notices.map((notice) => notice.location).filter(Boolean))].sort(),
        compensations: [...new Set(notices.map((notice) => notice.compensation).filter(Boolean))].sort(),
    }), [notices])
    const filteredNotices = useMemo(() => {
        const normalizedQuery = query.trim().toLowerCase()
        const filtered = notices.filter((notice) => {
            const matchesCategory = !filters.categoryId || notice.categoryId === filters.categoryId
            const matchesYear = !filters.year || (notice.eligibleYears || []).includes(Number(filters.year))
            const matchesFaculty = !filters.faculty || (notice.eligibleFaculties || []).includes(filters.faculty)
            const matchesMode = !filters.workMode || notice.workMode === filters.workMode
            const matchesLocation = !filters.location || notice.location === filters.location
            const matchesCompensation = !filters.compensation || notice.compensation === filters.compensation
            const searchable = `${notice.title} ${notice.company} ${notice.location}`.toLowerCase()
            return matchesCategory && matchesYear && matchesFaculty && matchesMode
                && matchesLocation && matchesCompensation
                && (!normalizedQuery || searchable.includes(normalizedQuery))
        })
        return filtered.sort((a, b) => {
            if (sortBy === 'newest') {
                return new Date(b.publishedAt || 0) - new Date(a.publishedAt || 0)
            }
            return compareDeadlines(a, b)
        })
    }, [notices, query, filters, sortBy])

    const suggestions = useMemo(() => {
        const normalizedQuery = query.trim().toLowerCase()
        if (!normalizedQuery) return []
        const scored = []
        for (const notice of notices) {
            const title = (notice.title || '').toLowerCase()
            const company = (notice.company || '').toLowerCase()
            const location = (notice.location || '').toLowerCase()
            let score = 0
            if (title.startsWith(normalizedQuery)) score = 4
            else if (title.includes(normalizedQuery)) score = 3
            else if (company.startsWith(normalizedQuery)) score = 2
            else if (company.includes(normalizedQuery) || location.includes(normalizedQuery)) score = 1
            if (score) scored.push({ notice, score })
        }
        return scored
            .sort((a, b) => b.score - a.score || compareDeadlines(a.notice, b.notice))
            .slice(0, 6)
            .map(({ notice }) => notice)
    }, [notices, query])

    const showSuggestions = searchOpen && query.trim().length > 0 && suggestions.length > 0

    useEffect(() => {
        if (!showSuggestions || activeSuggestion < 0) return
        suggestionListRef.current
            ?.querySelector(`[data-suggestion-index="${activeSuggestion}"]`)
            ?.scrollIntoView({ block: 'nearest' })
    }, [activeSuggestion, showSuggestions])

    function openSuggestion(notice) {
        setSearchOpen(false)
        setActiveSuggestion(-1)
        navigate(`/internships/${encodeURIComponent(notice.id)}`)
    }

    function handleSearchKeyDown(event) {
        if (event.key === 'Escape') {
            setSearchOpen(false)
            setActiveSuggestion(-1)
            return
        }
        if (!showSuggestions) return
        if (event.key === 'ArrowDown') {
            event.preventDefault()
            setActiveSuggestion((index) => (index + 1) % suggestions.length)
        } else if (event.key === 'ArrowUp') {
            event.preventDefault()
            setActiveSuggestion((index) => (index <= 0 ? suggestions.length - 1 : index - 1))
        } else if (event.key === 'Enter' && activeSuggestion >= 0) {
            event.preventDefault()
            openSuggestion(suggestions[Math.min(activeSuggestion, suggestions.length - 1)])
        }
    }

    function updateFilter(event) {
        setFilters((current) => ({ ...current, [event.target.name]: event.target.value }))
    }

    function resetFilters() {
        setQuery('')
        setSearchOpen(false)
        setActiveSuggestion(-1)
        setFilters({ categoryId: '', year: '', faculty: '', workMode: '', location: '', compensation: '' })
    }

    async function messageAdmin(notice) {
        setMessagingId(notice.id)
        setMessageStatus('')
        try {
            const conversation = await messageAdminAboutInternship(notice)
            navigate(`/chat?conversation=${encodeURIComponent(conversation.id)}`, {
                state: { conversation },
            })
        } catch (err) {
            setMessageStatus(err.message)
        } finally {
            setMessagingId('')
        }
    }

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
                    <Link to="/deadlines">View deadlines and reminders</Link>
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
                <div className="notice-browser-tools">
                    <div className="filter-row">
                        <div
                            className="search-suggest"
                            onFocus={() => setSearchOpen(true)}
                            onBlur={(event) => {
                                if (event.currentTarget.contains(event.relatedTarget)) return
                                setSearchOpen(false)
                                setActiveSuggestion(-1)
                            }}
                        >
                            <label className="sr-only" htmlFor="notice-search">Search internships</label>
                            <input
                                id="notice-search"
                                type="search"
                                placeholder="Search title, company or location"
                                value={query}
                                autoComplete="off"
                                role="combobox"
                                aria-expanded={showSuggestions}
                                aria-controls="notice-search-suggestions"
                                aria-autocomplete="list"
                                aria-activedescendant={showSuggestions && activeSuggestion >= 0
                                    ? `notice-search-option-${activeSuggestion}`
                                    : undefined}
                                onChange={(event) => {
                                    setQuery(event.target.value)
                                    setSearchOpen(true)
                                    setActiveSuggestion(-1)
                                }}
                                onKeyDown={handleSearchKeyDown}
                            />
                            {showSuggestions && (
                                <div
                                    className="search-suggest-list"
                                    id="notice-search-suggestions"
                                    role="listbox"
                                    aria-label="Matching internships"
                                    ref={suggestionListRef}
                                >
                                    <p className="search-suggest-caption">Matching internships</p>
                                    {suggestions.map((notice, index) => (
                                        <button
                                            key={notice.id}
                                            id={`notice-search-option-${index}`}
                                            type="button"
                                            role="option"
                                            aria-selected={index === activeSuggestion}
                                            data-suggestion-index={index}
                                            className={`search-suggest-item${index === activeSuggestion ? ' active' : ''}`}
                                            onMouseDown={(event) => event.preventDefault()}
                                            onMouseEnter={() => setActiveSuggestion(index)}
                                            onClick={() => openSuggestion(notice)}
                                        >
                                            <span className="search-suggest-main">
                                                <strong>{notice.title}</strong>
                                                <span>{notice.company || 'Company not listed'}</span>
                                            </span>
                                            <span className="search-suggest-meta">
                                                {notice.location || 'Location not listed'}
                                                <span>Apply by {formatDeadline(notice.deadline)}</span>
                                            </span>
                                        </button>
                                    ))}
                                </div>
                            )}
                        </div>
                    </div>
                    <div className="notice-filter-grid">
                        <label><span>Job category</span><select name="categoryId" value={filters.categoryId} onChange={updateFilter}>
                            <option value="">All categories</option>
                            {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
                        </select></label>
                        <label><span>Eligible year</span><select name="year" value={filters.year} onChange={updateFilter}>
                            <option value="">All years</option>
                            {filterOptions.years.map((year) => <option key={year} value={year}>Year {year}</option>)}
                        </select></label>
                        <label><span>Faculty</span><select name="faculty" value={filters.faculty} onChange={updateFilter}>
                            <option value="">All faculties</option>
                            {filterOptions.faculties.map((faculty) => <option key={faculty} value={faculty}>{faculty}</option>)}
                        </select></label>
                        <label><span>Work mode</span><select name="workMode" value={filters.workMode} onChange={updateFilter}>
                            <option value="">All work modes</option>
                            {filterOptions.workModes.map((mode) => <option key={mode} value={mode}>{mode}</option>)}
                        </select></label>
                        <label><span>Location</span><select name="location" value={filters.location} onChange={updateFilter}>
                            <option value="">All locations</option>
                            {filterOptions.locations.map((location) => <option key={location} value={location}>{location}</option>)}
                        </select></label>
                        <label><span>Compensation</span><select name="compensation" value={filters.compensation} onChange={updateFilter}>
                            <option value="">All compensation</option>
                            {filterOptions.compensations.map((value) => <option key={value} value={value}>{value.replaceAll('_', ' ')}</option>)}
                        </select></label>
                    </div>
                    <div className="notice-results-controls">
                        <span className="hint">{filteredNotices.length} available internships</span>
                        <label>Sort by <select value={sortBy} onChange={(event) => setSortBy(event.target.value)}>
                            <option value="deadline">Nearest deadline</option>
                            <option value="newest">Newest first</option>
                        </select></label>
                        <button className="text-button" type="button" onClick={resetFilters}>Clear search / filters</button>
                    </div>
                </div>
                {error && <p className="msg error">{error}</p>}
                {messageStatus && <p className="msg ok">{messageStatus}</p>}
                {loading && <p>Loading internships...</p>}
                {!loading && !error && filteredNotices.length === 0 && (
                    <p className="hint">{notices.length ? 'No internships match these filters.' : 'No published internships are available right now.'}</p>
                )}
                {!loading && !error && filteredNotices.length > 0 && (
                    <div className="notice-grid">
                        {filteredNotices.map((notice) => (
                            <article className="notice-card" key={notice.id}>
                                {notice.flyerImageUrl && (!notice.flyerContentType || notice.flyerContentType.startsWith('image/')) && (
                                    <img className="notice-flyer-thumb" src={notice.flyerImageUrl} alt={`${notice.title} flyer`} loading="lazy" />
                                )}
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
                                    <div className="btn-row">
                                        <Link className="btn small" to={`/internships/${encodeURIComponent(notice.id)}`}>View details</Link>
                                        {isStudent && <button className="icon-btn" type="button" onClick={() => messageAdmin(notice)} disabled={messagingId === notice.id} title="Message CGU Admin about this internship" aria-label={`Message CGU Admin about ${notice.title}`}>
                                            <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"><path d="M20 11.5a7.5 7.5 0 0 1-8 7.45 8.8 8.8 0 0 1-3.15-.58L4 20l1.63-3.7A7.32 7.32 0 0 1 4 11.5 7.5 7.5 0 0 1 12 4a7.5 7.5 0 0 1 8 7.5Z" /></svg>
                                            <span>{messagingId === notice.id ? 'Sending' : 'Message admin'}</span>
                                        </button>}
                                    </div>
                                </div>
                            </article>
                        ))}
                    </div>
                )}
            </section>
        </>
    )
}
