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
export const getCategories = () => get('/api/categories')
