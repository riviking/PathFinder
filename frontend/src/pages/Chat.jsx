import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { useAuth } from '../AuthContext'
import { api } from '../api'
import Layout from '../Layout'

const initials = (name = 'User') => name.split(' ').map(part => part[0]).join('').slice(0, 2).toUpperCase()
const timeLabel = value => value ? new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' }).format(new Date(value)) : ''

function internshipReference(content) {
    const title = content.match(/internship:\s*(.+?)(?:\. Company:|$)/i)?.[1]
    const company = content.match(/Company:\s*(.+)/i)?.[1]
    const deadline = content.match(/Application deadline:\s*(.+)/i)?.[1]
    const link = content.match(/View internship:\s*(https?:\/\/\S+)/i)?.[1]
    if (!title || !company) return null
    return { title, company, deadline, link, note: content.split('\n').find(line => /^Please let me know/i.test(line)) }
}

function MessageContent({ content }) {
    const reference = internshipReference(content)
    if (!reference) return <span className="message-text">{content}</span>
    return <>
        <div className="internship-reference-card">
            <div className="reference-label">Internship inquiry</div>
            <strong>{reference.title}</strong>
            <span>{reference.company}</span>
            {reference.deadline && <small>Deadline: {reference.deadline}</small>}
            {reference.link && <a href={reference.link} target="_blank" rel="noreferrer">Open internship <span aria-hidden="true">→</span></a>}
        </div>
        {reference.note && <div className="message-text reference-note">{reference.note}</div>}
    </>
}

export default function Chat() {
    const { user } = useAuth()
    const [searchParams] = useSearchParams()
    const location = useLocation()
    const requestedConversationId = searchParams.get('conversation')
    const initialConversation = requestedConversationId && location.state?.conversation?.id === requestedConversationId
        ? location.state.conversation
        : null
    const [conversations, setConversations] = useState(initialConversation ? [initialConversation] : []); const [selected, setSelected] = useState(initialConversation)
    const [messages, setMessages] = useState([]); const [content, setContent] = useState(''); const [people, setPeople] = useState([])
    const [showNew, setShowNew] = useState(false); const [search, setSearch] = useState(''); const [connection, setConnection] = useState('Connecting')
    const [sending, setSending] = useState(false); const [error, setError] = useState(''); const bottomRef = useRef(null)

    useEffect(() => {
        let active = true
        api('/api/chat/conversations')
            .then((items) => {
                if (!active) return
                setConversations(initialConversation && !items.some(item => item.id === initialConversation.id)
                    ? [initialConversation, ...items]
                    : items)
                if (requestedConversationId) {
                    const target = items.find(item => item.id === requestedConversationId)
                    if (target) setSelected(target)
                }
            })
            .catch(() => { if (active) setError('Unable to load your conversations.') })
        return () => { active = false }
    }, [requestedConversationId, initialConversation])
    useEffect(() => {
        let active = true
        api('/api/directory/users')
            .then((directory) => { if (active) setPeople(directory) })
            .catch(() => { if (active) setError('Unable to load users.') })
        return () => { active = false }
    }, [])
    const peopleById = useMemo(() => Object.fromEntries(people.map(p => [p.id, p])), [people])
    const otherId = c => c.participantIds.find(id => id !== user.id)
    const personLabel = c => peopleById[otherId(c)] || { name: 'User', role: '', email: otherId(c) }
    const unreadFor = c => c.participantIds?.indexOf(user.id) === 0 ? (c.unreadForA || 0) : (c.unreadForB || 0)
    const eligiblePeople = people.filter(p => user.role === 'STUDENT' ? ['STAFF', 'ADMIN'].includes(p.role) : p.role === 'STUDENT')
    const filteredPeople = eligiblePeople.filter(p => `${p.name} ${p.email} ${p.role}`.toLowerCase().includes(search.toLowerCase()))
    const filteredConversations = conversations.filter(c => { const p = personLabel(c); return `${p.name} ${p.email} ${p.role} ${c.lastMessage || ''}`.toLowerCase().includes(search.toLowerCase()) })

    useEffect(() => { if (!selected) return; setError(''); api(`/api/chat/conversations/${selected.id}/messages`).then(setMessages).catch(() => setError('Unable to load messages.')); api(`/api/chat/conversations/${selected.id}/read`, { method: 'POST' }).catch(() => {}); setConversations(items => items.map(item => item.id === selected.id ? { ...item, unreadForA: item.participantIds[0] === user.id ? 0 : item.unreadForA, unreadForB: item.participantIds[1] === user.id ? 0 : item.unreadForB } : item)) }, [selected, user.id])
    useEffect(() => { bottomRef.current?.scrollIntoView({ behavior: 'smooth' }) }, [messages])
    useEffect(() => {
        const token = sessionStorage.getItem('pathfinder_token'); if (!token) return undefined
        const ws = new WebSocket(`${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws/chat`)
        ws.onopen = () => { setConnection('Connecting'); ws.send(`CONNECT\naccept-version:1.2\nAuthorization:Bearer ${token}\n\n\0`) }
        ws.onclose = () => setConnection('Offline'); ws.onerror = () => setConnection('Offline')
        ws.onmessage = event => {
            if (event.data.startsWith('CONNECTED')) { setConnection('Connected'); ws.send('SUBSCRIBE\nid:chat-messages\ndestination:/user/queue/messages\n\n\0'); return }
            try { const body = event.data.split('\n\n')[1]?.replace('\0', ''); const message = JSON.parse(body); if (!message.conversationId) return
                setMessages(old => old.some(item => item.id === message.id) || selected?.id !== message.conversationId ? old : [...old, message])
                setConversations(old => old.map(c => c.id === message.conversationId ? { ...c, lastMessage: message.content, lastMessageAt: message.createdAt, ...(selected?.id === c.id ? {} : { unreadForA: c.participantIds[0] === user.id ? (c.unreadForA || 0) + 1 : c.unreadForA, unreadForB: c.participantIds[1] === user.id ? (c.unreadForB || 0) + 1 : c.unreadForB }) } : c))
            } catch { /* Ignore non-message STOMP frames. */ }
        }
        return () => ws.close()
    }, [selected?.id, user.id])

    async function send(event) { event.preventDefault(); const text = content.trim(); if (!selected || !text || sending) return; setSending(true); setError(''); try { const message = await api(`/api/chat/conversations/${selected.id}/messages`, { method: 'POST', body: { content: text } }); setMessages(old => old.some(item => item.id === message.id) ? old : [...old, message]); setConversations(old => old.map(c => c.id === selected.id ? { ...c, lastMessage: message.content, lastMessageAt: message.createdAt } : c)); setContent('') } catch { setError('Message could not be sent. Please try again.') } finally { setSending(false) } }
    async function start(personId) { try { const conversation = await api(`/api/chat/conversations?participantId=${encodeURIComponent(personId)}`, { method: 'POST' }); setConversations(old => [conversation, ...old.filter(item => item.id !== conversation.id)]); setSelected(conversation); setShowNew(false); setSearch('') } catch { setError('Could not start this conversation.') } }

    return <Layout title="Chat" subtitle={user.role === 'STUDENT' ? 'Contact staff or an administrator about internship opportunities.' : 'Reply to private student conversations.'}>
        {error && <div className="chat-alert" role="alert">{error}</div>}
        <div className="chat-layout">
            <aside className="card chat-sidebar"><div className="chat-heading"><div><h2>{user.role === 'STUDENT' ? 'Conversations' : 'Student conversations'}</h2><span className={`connection-status ${connection.toLowerCase()}`}><i />{connection}</span></div><button className="btn secondary small" onClick={() => { setShowNew(x => !x); setSearch('') }}>{showNew ? 'Cancel' : '+ New'}</button></div>
                <input className="chat-search" value={search} onChange={e => setSearch(e.target.value)} placeholder={showNew ? 'Search people...' : 'Search conversations...'} aria-label="Search chat" />
                {showNew ? <div className="new-chat-list">{filteredPeople.map(p => <button className="chat-conversation" key={p.id} onClick={() => start(p.id)}><span className="chat-person"><span className="chat-avatar">{initials(p.name)}</span><span><strong>{p.name}</strong><small>{p.role} · {p.email}</small></span></span></button>)}{!filteredPeople.length && <p className="chat-empty">No eligible users found.</p>}</div> : <div className="conversation-list">{filteredConversations.map(c => { const p = personLabel(c); const unread = unreadFor(c); return <button className={`chat-conversation ${selected?.id === c.id ? 'selected' : ''}`} key={c.id} onClick={() => setSelected(c)}><span className="chat-person"><span className="chat-avatar">{initials(p.name)}</span><span><strong>{p.name}</strong><small>{p.role} · {c.lastMessage || 'No messages yet'}</small></span></span><span className="chat-meta">{c.lastMessageAt && <time>{timeLabel(c.lastMessageAt)}</time>}{unread > 0 && <b className="unread-count">{unread}</b>}</span></button> })}{!filteredConversations.length && <p className="chat-empty">{search ? 'No conversations match your search.' : user.role === 'STUDENT' ? 'Click New to contact staff.' : 'Student conversations will appear here.'}</p>}</div>}
            </aside>
            <section className="card chat-panel">{selected ? <><div className="chat-thread-header"><span className="chat-avatar">{initials(personLabel(selected).name)}</span><div><h2>{personLabel(selected).name}</h2><small>{personLabel(selected).role} · {connection}</small></div></div><div className="chat-messages">{messages.length === 0 && <div className="thread-empty">No messages yet. Say hello to start the conversation.</div>}{messages.map(m => <div className={`message-row ${m.senderId === user.id ? 'mine' : ''}`} key={m.id}><div className="message-bubble"><MessageContent content={m.content} /></div><small className="message-meta">{timeLabel(m.createdAt)} {m.senderId === user.id && (m.readAt ? '· Read' : '· Sent')}</small></div>)}<div ref={bottomRef} /></div><form onSubmit={send} className="chat-compose"><textarea value={content} onChange={e => setContent(e.target.value)} onKeyDown={e => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(e) } }} maxLength={5000} rows={1} placeholder="Write a message..." aria-label="Message"/><span className="composer-hint">Enter to send · Shift+Enter for a new line</span><button className="btn" disabled={sending || !content.trim()}>{sending ? 'Sending...' : 'Send'}</button></form></> : <div className="chat-welcome"><div className="chat-welcome-icon"><svg viewBox="0 0 48 48" aria-hidden="true" fill="none"><path d="M39 23.5c0 8.56-7.61 15.5-17 15.5-2.36 0-4.61-.43-6.62-1.2L9 41l2.25-6.37C8.6 31.82 7 27.86 7 23.5 7 14.94 13.72 8 22 8s17 6.94 17 15.5Z" fill="currentColor" opacity=".14"/><path d="M39 23.5c0 8.56-7.61 15.5-17 15.5-2.36 0-4.61-.43-6.62-1.2L9 41l2.25-6.37C8.6 31.82 7 27.86 7 23.5 7 14.94 13.72 8 22 8s17 6.94 17 15.5Z" stroke="currentColor" strokeWidth="2.2" strokeLinejoin="round"/><path d="M15 23h.01M22 23h.01M29 23h.01" stroke="currentColor" strokeWidth="3.2" strokeLinecap="round"/></svg></div><h2>Your messages</h2><p>Select a conversation or start a new one.</p></div>}</section>
        </div>
    </Layout>
}
