import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api'
import { getNotice } from '../noticeApi'
import { useAuth } from '../AuthContext'
import Layout from '../Layout'

function formatDeadline(value) {
    if (!value) return 'No deadline provided'
    return new Date(value).toLocaleDateString(undefined, {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
    })
}

function getApplicationUrl(value) {
    if (!value) return ''
    try {
        const url = new URL(value)
        return url.protocol === 'http:' || url.protocol === 'https:' ? url.href : ''
    } catch {
        return ''
    }
}

export default function InternshipDetails() {
    const { noticeId } = useParams()
    const { user } = useAuth()
    const isStudent = user?.role === 'STUDENT'
    const [notice, setNotice] = useState(null)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [saved, setSaved] = useState(false)
    const [saving, setSaving] = useState(false)
    const [message, setMessage] = useState('')
    const [saveError, setSaveError] = useState('')
    const [flyerOpen, setFlyerOpen] = useState(false)
    const [flyerError, setFlyerError] = useState(false)
    const applicationUrl = getApplicationUrl(notice?.applicationLink)
    const flyerIsImage = !notice?.flyerContentType || notice.flyerContentType.startsWith('image/')
    const flyerIsPdf = notice?.flyerContentType === 'application/pdf'
    const flyerDownloadUrl = notice?.flyerDownloadUrl
        || notice?.flyerImageUrl?.replace(/\/image$/, '/download')

    useEffect(() => {
        let active = true
        getNotice(noticeId)
            .then((item) => {
                if (active) setNotice(item)
            })
            .catch((err) => {
                if (active) setError(err.message)
            })
            .finally(() => {
                if (active) setLoading(false)
            })
        if (isStudent) {
            api('/api/profile/saved')
                .then((items) => {
                    if (active) setSaved(items.some((item) => item.noticeId === noticeId))
                })
                .catch((err) => {
                    if (active) setSaveError(err.message)
                })
        }
        return () => { active = false }
    }, [noticeId, isStudent])

    useEffect(() => {
        if (!flyerOpen) return undefined
        const closeOnEscape = (event) => {
            if (event.key === 'Escape') setFlyerOpen(false)
        }
        window.addEventListener('keydown', closeOnEscape)
        return () => window.removeEventListener('keydown', closeOnEscape)
    }, [flyerOpen])

    async function toggleSaved() {
        if (!notice) return
        setSaving(true)
        setSaveError('')
        setMessage('')
        try {
            if (saved) {
                await api(`/api/saved/${encodeURIComponent(notice.id)}`, { method: 'DELETE' })
                setSaved(false)
                setMessage('Removed from My Internships.')
            } else {
                await api(`/api/saved/${encodeURIComponent(notice.id)}`, {
                    method: 'PUT',
                    body: {
                        title: notice.title,
                        company: notice.company,
                        deadline: notice.deadline,
                        reminderAt: null,
                    },
                })
                setSaved(true)
                setMessage('Added to My Internships.')
            }
        } catch (err) {
            setSaveError(err.message)
        } finally {
            setSaving(false)
        }
    }

    return (
        <Layout
            title={notice?.title || 'Internship details'}
            subtitle={notice?.company}
            back={{ to: '/', label: 'All internships' }}
        >
            {loading && <section className="card"><p>Loading internship...</p></section>}
            {error && <section className="card"><p className="msg error">{error}</p></section>}
            {notice && (
                <>
                    <section className="card">
                        <div className="detail-summary">
                            <div>
                                <h2>{notice.company || 'Company not listed'}</h2>
                                <p className="hint">
                                    {[notice.categoryName, notice.workMode, notice.location].filter(Boolean).join(' · ') || 'Opportunity details'}
                                </p>
                            </div>
                            <div className="deadline-callout">
                                <span className="label">Application deadline</span>
                                <strong>{formatDeadline(notice.deadline)}</strong>
                            </div>
                        </div>
                        <div className="btn-row">
                            {isStudent ? (
                                <>
                                    <button className="btn" onClick={toggleSaved} disabled={saving}>
                                        {saving ? 'Saving...' : saved ? 'Remove from My Internships' : 'Add to My Internships'}
                                    </button>
                                    <a className="btn secondary" href="/profile#my-internships">My deadlines and reminders</a>
                                </>
                            ) : (
                                <Link className="btn" to="/login">Log in as a student to save this internship</Link>
                            )}
                        </div>
                        {saveError && <p className="msg error">{saveError}</p>}
                        {message && <p className="msg ok">{message}</p>}
                    </section>

                    <section className="card detail-grid">
                        <div>
                            <h2>About this internship</h2>
                            <p>{notice.description || 'No description provided.'}</p>
                        </div>
                        <div className="detail-facts">
                            <div className="kv"><span className="label">Duration</span><span className="value">{notice.duration || 'Not specified'}</span></div>
                            <div className="kv"><span className="label">Compensation</span><span className="value">{notice.compensationDetail || notice.compensation || 'Not specified'}</span></div>
                            <div className="kv"><span className="label">Eligible years</span><span className="value">{notice.eligibleYears?.length ? notice.eligibleYears.join(', ') : 'Not specified'}</span></div>
                            <div className="kv"><span className="label">Eligible faculties</span><span className="value">{notice.eligibleFaculties?.length ? notice.eligibleFaculties.join(', ') : 'Not specified'}</span></div>
                        </div>
                    </section>

                    <section className="card">
                        <h2>How to apply</h2>
                        <p>{notice.applicationInstructions || 'Follow the application link or contact the organization for details.'}</p>
                        <div className="btn-row">
                            {applicationUrl && (
                                <a className="btn" href={applicationUrl} target="_blank" rel="noreferrer">Open application</a>
                            )}
                            {notice.applicationEmail && (
                                <a className="btn secondary" href={`mailto:${notice.applicationEmail}`}>Email {notice.applicationEmail}</a>
                            )}
                        </div>
                        {notice.applicationLink && !applicationUrl && <p className="hint">The application link is invalid and cannot be opened.</p>}
                        {!notice.applicationLink && !notice.applicationEmail && <p className="hint">No application link or email was provided.</p>}
                    </section>

                    <section className="card">
                        <h2>Internship flyer</h2>
                        {!notice.flyerImageUrl && <p className="hint">No flyer is available for this internship.</p>}
                        {notice.flyerImageUrl && flyerError && <p className="msg error">The flyer preview could not be loaded.</p>}
                        {notice.flyerImageUrl && (
                            <div className="btn-row">
                                <a className="btn secondary" href={notice.flyerImageUrl} target="_blank" rel="noreferrer">Preview original flyer</a>
                                {flyerDownloadUrl && <a className="btn" href={flyerDownloadUrl}>Download original flyer</a>}
                            </div>
                        )}
                        {notice.flyerImageUrl && flyerIsImage && !flyerError && (
                            <button className="flyer-preview" type="button" onClick={() => setFlyerOpen(true)} aria-label="Enlarge internship flyer">
                                <img src={notice.flyerImageUrl} alt={`${notice.title} flyer`} onError={() => setFlyerError(true)} />
                                <span>Open flyer</span>
                            </button>
                        )}
                        {notice.flyerImageUrl && flyerIsPdf && !flyerError && (
                            <iframe
                                className="flyer-document-preview"
                                src={notice.flyerImageUrl}
                                title={`${notice.title} flyer`}
                                onError={() => setFlyerError(true)}
                            />
                        )}
                    </section>
                </>
            )}
            {flyerOpen && notice?.flyerImageUrl && flyerIsImage && (
                <div className="flyer-overlay" role="presentation" onClick={() => setFlyerOpen(false)}>
                    <div className="flyer-dialog" role="dialog" aria-modal="true" aria-label={`${notice.title} flyer`} onClick={(event) => event.stopPropagation()}>
                        <button className="btn secondary small flyer-close" type="button" onClick={() => setFlyerOpen(false)}>Close flyer</button>
                        <img src={notice.flyerImageUrl} alt={`${notice.title} flyer enlarged`} />
                    </div>
                </div>
            )}
        </Layout>
    )
}
