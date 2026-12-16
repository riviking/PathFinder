import { api, apiBlob } from './api'

async function get(path) {
    const response = await fetch(path, { headers: { Accept: 'application/json' } })
    const data = await response.json().catch(() => null)
    if (!response.ok) {
        throw new Error(data?.message || `Request failed (${response.status})`)
    }
    return data
}

export const getNotices = () => get('/api/notices')
export const getNotice = (noticeId) => get(`/api/notices/${encodeURIComponent(noticeId)}`)
// SRS 3.8: tell the server a student opened this notice (only the first view counts)
export const recordNoticeView = (noticeId) =>
    api(`/api/notices/${encodeURIComponent(noticeId)}/view`, { method: 'POST' })
export const getCategories = () => get('/api/categories')

function flyerForm(file) {
    const formData = new FormData()
    formData.append('file', file)
    return formData
}

export const getAdminFlyer = (noticeId) =>
    api(`/api/admin/notices/${encodeURIComponent(noticeId)}/flyer`)

export const getAdminFlyerContent = (noticeId) =>
    apiBlob(`/api/admin/notices/${encodeURIComponent(noticeId)}/flyer/content`)

export const uploadAdminFlyer = (noticeId, file) =>
    api(`/api/admin/notices/${encodeURIComponent(noticeId)}/flyer`, {
        method: 'POST',
        body: flyerForm(file),
    })

export const replaceAdminFlyer = (noticeId, file) =>
    api(`/api/admin/notices/${encodeURIComponent(noticeId)}/flyer`, {
        method: 'PUT',
        body: flyerForm(file),
    })

export const deleteAdminFlyer = (noticeId) =>
    api(`/api/admin/notices/${encodeURIComponent(noticeId)}/flyer`, { method: 'DELETE' })
