const KEY = 'pathfinder_token'

export const getToken = () => sessionStorage.getItem(KEY)
export const setToken = (t) => sessionStorage.setItem(KEY, t)
export const clearToken = () => sessionStorage.removeItem(KEY)

// හැම API ඇමතුමක්ම මෙතනින්: token එක ඉබේම එකතු වෙනවා, වැරදි JSON පණිවිඩයෙන් error එකක් ලැබෙනවා
export async function api(path, { method = 'GET', body } = {}) {
    const headers = {}
    const isFormData = typeof FormData !== 'undefined' && body instanceof FormData
    if (body && !isFormData) headers['Content-Type'] = 'application/json'
    const token = getToken()
    if (token) headers.Authorization = `Bearer ${token}`

    const res = await fetch(path, {
        method,
        headers,
        body: body ? (isFormData ? body : JSON.stringify(body)) : undefined,
    })
    const data = res.status === 204 ? null : await res.json().catch(() => null)
    if (!res.ok) {
        // token තිබියදී 401 ආවොත් = session කල් ඉකුත් (වැරදි password ඇමතුමට token නෑ, ඒ නිසා බලපෑමක් නෑ)
        if (res.status === 401 && token) window.dispatchEvent(new Event('pathfinder:unauthorized'))
        const err = new Error(data?.message || `Request failed (${res.status})`)
        err.status = res.status
        err.code = data?.code
        err.deadline = data?.deadline
        throw err
    }
    return data
}

export async function apiBlob(path) {
    const token = getToken()
    const headers = token ? { Authorization: `Bearer ${token}` } : {}
    const res = await fetch(path, { headers })
    if (!res.ok) {
        const data = await res.json().catch(() => null)
        if (res.status === 401 && token) window.dispatchEvent(new Event('pathfinder:unauthorized'))
        const err = new Error(data?.message || `Request failed (${res.status})`)
        err.status = res.status
        err.code = data?.code
        throw err
    }
    return res.blob()
}