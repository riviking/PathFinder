import { useEffect, useMemo, useRef, useState } from 'react'
import { api } from '../api'
import Layout from '../Layout'
import {
    deleteAdminFlyer,
    getAdminFlyer,
    getAdminFlyerContent,
    getCategories,
    replaceAdminFlyer,
    uploadAdminFlyer,
} from '../noticeApi'

const configuredFlyerLimit = Number(import.meta.env.VITE_FLYER_MAX_SIZE_BYTES)
const MAX_FLYER_SIZE_BYTES = Number.isFinite(configuredFlyerLimit) && configuredFlyerLimit > 0
    ? configuredFlyerLimit
    : 10 * 1024 * 1024
const FLYER_MIME_TYPES = ['application/pdf', 'image/jpeg', 'image/png']
const FLYER_EXTENSIONS = ['.pdf', '.jpg', '.jpeg', '.png']

function formatDate(value) {
    return value ? new Date(value).toLocaleDateString(undefined, { day: '2-digit', month: 'short', year: 'numeric' }) : 'Not set'
}

function emptyNoticeForm() {
    return {
        title: '', company: '', description: '', categoryId: '', workMode: '', location: '',
        duration: '', compensation: '', compensationDetail: '', deadline: '',
        applicationLink: '', applicationEmail: '', applicationInstructions: '',
        eligibleYears: '', eligibleFaculties: '',
    }
}

function toLocalDateTime(value) {
    if (!value) return ''
    const date = new Date(value)
    return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16)
}

function formatFileSize(size) {
    return `${(size / (1024 * 1024)).toFixed(2)} MB`
}

export default function AdminNotices() {
    const [notices, setNotices] = useState([])
    const [query, setQuery] = useState('')
    const [status, setStatus] = useState('ALL')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')
    const [categories, setCategories] = useState([])
    const [creating, setCreating] = useState(false)
    const [editingId, setEditingId] = useState('')
    const [statusChangeId, setStatusChangeId] = useState('')
    const [form, setForm] = useState(emptyNoticeForm)
    const [flyer, setFlyer] = useState(null)
    const [flyerFile, setFlyerFile] = useState(null)
    const [flyerPreviewUrl, setFlyerPreviewUrl] = useState('')
    const [flyerLoading, setFlyerLoading] = useState(false)
    const [flyerBusy, setFlyerBusy] = useState(false)
    const [flyerError, setFlyerError] = useState('')
    const flyerInputRef = useRef(null)
    const flyerRequestRef = useRef(0)

    useEffect(() => {
        if (!flyerPreviewUrl) return undefined
        return () => URL.revokeObjectURL(flyerPreviewUrl)
    }, [flyerPreviewUrl])

    async function load() {
        setLoading(true)
        setError('')
        try {
            setNotices(await api('/api/admin/notices'))
        } catch (err) {
            setError(err.message)
        } finally {
            setLoading(false)
        }
    }

    useEffect(() => {
        let active = true
        api('/api/admin/notices')
            .then((items) => { if (active) setNotices(items) })
            .catch((err) => { if (active) setError(err.message) })
            .finally(() => { if (active) setLoading(false) })
        return () => { active = false }
    }, [])

    useEffect(() => {
        let active = true
        getCategories()
            .then((items) => { if (active) setCategories(items) })
            .catch((err) => { if (active) setError(err.message) })
        return () => { active = false }
    }, [])

    const filtered = useMemo(() => notices.filter((notice) => {
        const matchesStatus = status === 'ALL' || notice.status === status
        const text = `${notice.title || ''} ${notice.company || ''}`.toLowerCase()
        return matchesStatus && text.includes(query.trim().toLowerCase())
    }), [notices, query, status])

    async function changeStatus(notice, nextStatus) {
        if (nextStatus === 'PUBLISHED') {
            await publishNotice(notice)
            return
        }
        setError('')
        setMessage('')
        setStatusChangeId(notice.id)
        try {
            await api(`/api/admin/notices/${encodeURIComponent(notice.id)}/${nextStatus.toLowerCase()}`, { method: 'PATCH' })
            setMessage(`Notice ${nextStatus.toLowerCase()} successfully.`)
            await load()
        } catch (err) {
            setError(err.message)
        } finally {
            setStatusChangeId('')
        }
    }

    async function publishNotice(notice) {
        if (!window.confirm(`Confirm that "${notice.title}" is ready for publication and should become visible to students?`)) return
        setError('')
        setMessage('')
        setStatusChangeId(notice.id)
        const publish = (confirmExpiredDeadline) => api(
            `/api/admin/notices/${encodeURIComponent(notice.id)}/publish`,
            {
                method: 'PATCH',
                body: { confirmed: true, confirmExpiredDeadline },
            },
        )
        try {
            try {
                await publish(false)
            } catch (err) {
                if (err.code !== 'EXPIRED_DEADLINE_CONFIRMATION_REQUIRED') throw err
                const deadline = err.deadline
                    ? new Date(err.deadline).toLocaleString()
                    : 'the stated deadline'
                const warning = `${err.message}\n\nDeadline: ${deadline}\n\nPublish anyway?`
                if (!window.confirm(warning)) {
                    setMessage('Publication cancelled.')
                    return
                }
                await publish(true)
            }
            setMessage('Notice published successfully.')
            await load()
        } catch (err) {
            setError(err.message)
        } finally {
            setStatusChangeId('')
        }
    }

    async function remove(notice) {
        if (!window.confirm(`Delete draft notice "${notice.title}"?`)) return
        setError('')
        setMessage('')
        try {
            await api(`/api/admin/notices/${encodeURIComponent(notice.id)}`, { method: 'DELETE' })
            setMessage('Draft notice deleted.')
            await load()
        } catch (err) {
            setError(err.message)
        }
    }

    function updateForm(event) {
        setForm((current) => ({ ...current, [event.target.name]: event.target.value }))
    }

    function resetFlyerState() {
        flyerRequestRef.current += 1
        setFlyer(null)
        setFlyerFile(null)
        setFlyerPreviewUrl('')
        setFlyerLoading(false)
        setFlyerBusy(false)
        setFlyerError('')
        if (flyerInputRef.current) flyerInputRef.current.value = ''
    }

    async function loadFlyer(noticeId) {
        const requestId = ++flyerRequestRef.current
        setFlyer(null)
        setFlyerPreviewUrl('')
        setFlyerFile(null)
        setFlyerLoading(true)
        setFlyerError('')
        try {
            const metadata = await getAdminFlyer(noticeId)
            if (requestId !== flyerRequestRef.current) return
            setFlyer(metadata)
            try {
                const content = await getAdminFlyerContent(noticeId)
                if (requestId === flyerRequestRef.current) {
                    setFlyerPreviewUrl(URL.createObjectURL(content))
                }
            } catch (err) {
                if (requestId === flyerRequestRef.current) setFlyerError(err.message)
            }
        } catch (err) {
            if (requestId === flyerRequestRef.current && err.status !== 404) {
                setFlyerError(err.message)
            }
        } finally {
            if (requestId === flyerRequestRef.current) setFlyerLoading(false)
        }
    }

    function chooseFlyer(event) {
        const selected = event.target.files?.[0] || null
        setFlyerError('')
        if (!selected) {
            setFlyerFile(null)
            return
        }
        const extension = `.${selected.name.split('.').pop()}`.toLowerCase()
        if (selected.size === 0) {
            setFlyerFile(null)
            setFlyerError('Choose a non-empty flyer file.')
        } else if (selected.size > MAX_FLYER_SIZE_BYTES) {
            setFlyerFile(null)
            setFlyerError(`Flyer exceeds the ${formatFileSize(MAX_FLYER_SIZE_BYTES)} size limit.`)
        } else if (!FLYER_MIME_TYPES.includes(selected.type) && !FLYER_EXTENSIONS.includes(extension)) {
            setFlyerFile(null)
            setFlyerError('Only PDF, JPEG, and PNG flyers are supported.')
        } else {
            setFlyerFile(selected)
        }
    }

    async function saveFlyer() {
        if (!editingId || !flyerFile) return
        setFlyerBusy(true)
        setFlyerError('')
        setMessage('')
        try {
            if (flyer) {
                await replaceAdminFlyer(editingId, flyerFile)
            } else {
                await uploadAdminFlyer(editingId, flyerFile)
            }
            setFlyerFile(null)
            if (flyerInputRef.current) flyerInputRef.current.value = ''
            setMessage(flyer ? 'Flyer replaced successfully.' : 'Flyer uploaded successfully.')
            await loadFlyer(editingId)
            await load()
        } catch (err) {
            setFlyerError(err.message)
        } finally {
            setFlyerBusy(false)
        }
    }

    async function removeFlyer() {
        if (!editingId || !flyer || !window.confirm('Remove the original flyer from this draft?')) return
        setFlyerBusy(true)
        setFlyerError('')
        setMessage('')
        try {
            await deleteAdminFlyer(editingId)
            resetFlyerState()
            setMessage('Flyer removed from the draft.')
            await load()
        } catch (err) {
            setFlyerError(err.message)
        } finally {
            setFlyerBusy(false)
        }
    }

    async function createNotice(event) {
        event.preventDefault()
        setError('')
        setMessage('')
        try {
            const saved = await api(editingId ? `/api/admin/notices/${encodeURIComponent(editingId)}` : '/api/admin/notices', {
                method: editingId ? 'PUT' : 'POST',
                body: {
                    ...form,
                    deadline: form.deadline ? new Date(form.deadline).toISOString() : null,
                    eligibleYears: form.eligibleYears.split(',').map((value) => Number(value.trim())).filter(Number.isInteger),
                    eligibleFaculties: form.eligibleFaculties.split(',').map((value) => value.trim()).filter(Boolean),
                },
            })
            if (!editingId) {
                if (!saved?.id) throw new Error('Draft was created, but its identifier was not returned.')
                setEditingId(saved.id)
                setMessage('Draft created. Upload the original flyer before publishing.')
                await load()
                return
            }
            setMessage('Draft notice updated.')
            setCreating(false)
            setEditingId('')
            setForm(emptyNoticeForm())
            resetFlyerState()
            await load()
        } catch (err) {
            setError(err.message)
        }
    }

    function editNotice(notice) {
        setEditingId(notice.id)
        setForm({
            title: notice.title || '',
            company: notice.company || '',
            description: notice.description || '',
            categoryId: notice.categoryId || '',
            workMode: notice.workMode || '',
            location: notice.location || '',
            duration: notice.duration || '',
            compensation: notice.compensation || '',
            compensationDetail: notice.compensationDetail || '',
            deadline: toLocalDateTime(notice.deadline),
            applicationLink: notice.applicationLink || '',
            applicationEmail: notice.applicationEmail || '',
            applicationInstructions: notice.applicationInstructions || '',
            eligibleYears: (notice.eligibleYears || []).join(', '),
            eligibleFaculties: (notice.eligibleFaculties || []).join(', '),
        })
        setCreating(true)
        void loadFlyer(notice.id)
    }

    function toggleNoticeForm() {
        if (creating) {
            setCreating(false)
            setEditingId('')
            setForm(emptyNoticeForm())
            resetFlyerState()
            return
        }
        setEditingId('')
        setForm(emptyNoticeForm())
        resetFlyerState()
        setCreating(true)
    }

    return (
        <Layout title="Admin Notice Management"
                subtitle="Manage draft, published and closed internship notices.">
            {error && <p className="msg error">{error}</p>}
            {message && <p className="msg ok">{message}</p>}

            <div className="btn-row">
                <button className="btn" type="button" onClick={toggleNoticeForm}>
                    {creating ? (editingId ? 'Close editor' : 'Cancel') : 'Create notice'}
                </button>
            </div>

            {creating && (
                <form className="card admin-notice-form" onSubmit={createNotice}>
                    <h2>{editingId ? 'Edit draft notice' : 'Create draft notice'}</h2>
                    <div className="form-grid-wide">
                        <div className="field"><label htmlFor="notice-title">Title</label><input id="notice-title" name="title" value={form.title} onChange={updateForm} required /></div>
                        <div className="field"><label htmlFor="notice-company">Company</label><input id="notice-company" name="company" value={form.company} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-category">Job category</label><select id="notice-category" name="categoryId" value={form.categoryId} onChange={updateForm} required>
                            <option value="">Select a category</option>
                            {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
                        </select></div>
                        <div className="field"><label htmlFor="notice-location">Location</label><input id="notice-location" name="location" value={form.location} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-work-mode">Work mode</label><input id="notice-work-mode" name="workMode" value={form.workMode} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-duration">Duration</label><input id="notice-duration" name="duration" value={form.duration} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-deadline">Application deadline</label><input id="notice-deadline" type="datetime-local" name="deadline" value={form.deadline} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-compensation">Compensation</label><input id="notice-compensation" name="compensation" value={form.compensation} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-compensation-detail">Compensation details</label><input id="notice-compensation-detail" name="compensationDetail" value={form.compensationDetail} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-years">Eligible years (comma separated)</label><input id="notice-years" name="eligibleYears" value={form.eligibleYears} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-faculties">Eligible faculties (comma separated)</label><input id="notice-faculties" name="eligibleFaculties" value={form.eligibleFaculties} onChange={updateForm} /></div>
                        <div className="field field-full"><label htmlFor="notice-description">Description</label><textarea id="notice-description" name="description" value={form.description} onChange={updateForm} /></div>
                        <div className="field field-full"><label htmlFor="notice-instructions">Application instructions</label><textarea id="notice-instructions" name="applicationInstructions" value={form.applicationInstructions} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-link">Application link</label><input id="notice-link" type="url" name="applicationLink" value={form.applicationLink} onChange={updateForm} /></div>
                        <div className="field"><label htmlFor="notice-email">Application email</label><input id="notice-email" type="email" name="applicationEmail" value={form.applicationEmail} onChange={updateForm} /></div>
                    </div>
                    <div className="field field-full admin-flyer-field">
                        <label htmlFor="notice-flyer">Original internship flyer</label>
                        {!editingId ? (
                            <p className="hint">Save the draft first, then attach its original PDF or image flyer.</p>
                        ) : (
                            <>
                                {flyerLoading && <p className="hint">Loading flyer...</p>}
                                {flyer && (
                                    <div className="admin-flyer-summary">
                                        <span>{flyer.fileName} · {formatFileSize(flyer.size)}</span>
                                        <button className="btn danger small" type="button" disabled={flyerBusy} onClick={removeFlyer}>
                                            Remove flyer
                                        </button>
                                    </div>
                                )}
                                {!flyerLoading && !flyer && <p className="hint">No flyer uploaded. A flyer is required before publication.</p>}
                                <input
                                    ref={flyerInputRef}
                                    id="notice-flyer"
                                    type="file"
                                    accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                                    onChange={chooseFlyer}
                                    disabled={flyerBusy || flyerLoading}
                                />
                                <p className="hint">PDF, JPEG, or PNG · Maximum {formatFileSize(MAX_FLYER_SIZE_BYTES)}.</p>
                                <div className="btn-row">
                                    <button className="btn secondary" type="button" disabled={!flyerFile || flyerBusy || flyerLoading} onClick={saveFlyer}>
                                        {flyerBusy ? 'Saving flyer...' : flyer ? 'Replace flyer' : 'Upload flyer'}
                                    </button>
                                </div>
                                {flyerPreviewUrl && flyer?.contentType === 'application/pdf' && (
                                    <iframe className="flyer-admin-preview" src={flyerPreviewUrl} title={`${flyer.fileName} preview`} />
                                )}
                                {flyerPreviewUrl && flyer?.contentType?.startsWith('image/') && (
                                    <img className="flyer-admin-image-preview" src={flyerPreviewUrl} alt={`${flyer.fileName} preview`} />
                                )}
                                {flyerError && <p className="msg error">{flyerError}</p>}
                            </>
                        )}
                    </div>
                    <div className="btn-row"><button className="btn" type="submit">{editingId ? 'Save draft' : 'Create draft'}</button></div>
                </form>
            )}

            <section className="card admin-notice-search">
                <div className="filter-row">
                    <input type="search" placeholder="Search by title or company" value={query}
                           onChange={(event) => setQuery(event.target.value)} />
                    <select value={status} onChange={(event) => setStatus(event.target.value)}>
                        <option value="ALL">All statuses</option>
                        <option value="DRAFT">Draft</option>
                        <option value="PUBLISHED">Published</option>
                        <option value="CLOSED">Closed</option>
                    </select>
                </div>
            </section>

            <section className="card">
                {loading ? <p>Loading notices...</p> : (
                    <>
                        <p className="hint">{filtered.length} notice{filtered.length === 1 ? '' : 's'} found</p>
                        <div className="table-wrap">
                            <table className="table admin-notice-table">
                                <thead>
                                    <tr>
                                        <th>Notice / Company</th>
                                        <th>Status</th>
                                        <th>Deadline</th>
                                        <th>Created</th>
                                        <th>Readiness</th>
                                        <th>Targeted</th>
                                        <th>Viewed</th>
                                        <th>Actions</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {filtered.map((notice) => (
                                        <tr key={notice.id}>
                                            <td><strong>{notice.title}</strong><span className="sub">{notice.company || 'Company not listed'}</span></td>
                                            <td><span className={`badge ${notice.status === 'PUBLISHED' ? 'ok' : 'off'}`}>{notice.status}</span></td>
                                            <td>{formatDate(notice.deadline)}</td>
                                            <td>{formatDate(notice.createdAt)}</td>
                                            <td>
                                                <span className="sub">Deadline: {notice.deadline ? 'set' : 'required'}</span>
                                                <span className="sub">Flyer: {notice.flyerAvailable ? 'uploaded' : 'required'}</span>
                                            </td>
                                            <td>{notice.targetedCount ?? 0}</td>
                                            <td>{notice.viewedCount ?? 0}</td>
                                            <td>
                                                <div className="btn-row">
                                                    {notice.status === 'DRAFT' && (
                                                        <>
                                                            <button className="btn secondary small" onClick={() => editNotice(notice)}>Edit</button>
                                                            <button className="btn small" disabled={statusChangeId === notice.id} onClick={() => changeStatus(notice, 'PUBLISHED')}>
                                                                {statusChangeId === notice.id ? 'Publishing...' : 'Publish'}
                                                            </button>
                                                            <button className="btn danger small" onClick={() => remove(notice)}>Delete</button>
                                                        </>
                                                    )}
                                                    {notice.status === 'PUBLISHED' && (
                                                        <button className="btn secondary small" disabled={statusChangeId === notice.id} onClick={() => changeStatus(notice, 'CLOSED')}>
                                                            {statusChangeId === notice.id ? 'Closing...' : 'Close'}
                                                        </button>
                                                    )}
                                                </div>
                                            </td>
                                        </tr>
                                    ))}
                                    {filtered.length === 0 && (
                                        <tr><td colSpan="8" className="hint">No internship notices match this search.</td></tr>
                                    )}
                                </tbody>
                            </table>
                        </div>
                    </>
                )}
            </section>
        </Layout>
    )
}
