import { Link, NavLink, useNavigate } from 'react-router-dom'
import { useEffect, useState } from 'react'
import useReveal from './useReveal'
import { useAuth } from './AuthContext'
import { api } from './api'
import './pages.css'

// හැම login වූ පිටුවකම header + මාතෘකාව
export default function Layout({ title, subtitle, back, children }) {
    const { user, logout } = useAuth()
    const navigate = useNavigate()
    const isStudent = user?.role === 'STUDENT'
    const [unread, setUnread] = useState(0)
    useReveal()
    const [scrolled, setScrolled] = useState(false)
    useEffect(() => {
        const onScroll = () => setScrolled(window.scrollY > 24)
        onScroll()
        window.addEventListener('scroll', onScroll, { passive: true })
        return () => window.removeEventListener('scroll', onScroll)
    }, [])
    useEffect(() => {
        if (!user) return
        api('/api/chat/conversations').then(items => setUnread(items.reduce((total, c) => {
            const index = c.participantIds?.indexOf(user.id)
            return total + (index === 0 ? (c.unreadForA || 0) : (c.unreadForB || 0))
        }, 0))).catch(() => setUnread(0))
    }, [user])

    function signOut() {
        logout()
        navigate('/', { replace: true })
    }

    return (
        <>
            <div className="top-ribbon">
                <div className="inner">
                    <span>University of Kelaniya, Sri Lanka</span>
                    <a href="https://www.kln.ac.lk/" target="_blank" rel="noreferrer">www.kln.ac.lk</a>
                </div>
            </div>
            <header className={`app-header${scrolled ? ' scrolled' : ''}`}>
                <div className="inner">
                    <Link className="brand-lockup" to="/">
                        <span className="brand-title">PathFinder
                            <small>Career Guidance Unit, University of Kelaniya</small>
                        </span>
                    </Link>
                    <nav>
                        <NavLink to="/" end>
                            Internship opportunities
                        </NavLink>
                        {isStudent && <NavLink to="/profile">My Profile</NavLink>}
                        {isStudent && <NavLink to="/deadlines">My deadlines</NavLink>}
                        {user?.role === 'ADMIN' && <NavLink to="/admin/staff">Staff accounts</NavLink>}
                        {(user?.role === 'ADMIN' || user?.role === 'STAFF') && <NavLink to="/admin/notices">Notice management</NavLink>}
                        {user ? (
                            <>
                                <span className="who">{user.role === 'ADMIN' ? 'Admin' : user.role === 'STAFF' ? 'Staff' : user.email}</span>
                                <NavLink className="chat-icon-link" to="/chat" aria-label="Open messages" title="Messages">
                                    <svg className="chat-icon" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"><path d="M20 11.5a7.5 7.5 0 0 1-8 7.45 8.8 8.8 0 0 1-3.15-.58L4 20l1.63-3.7A7.32 7.32 0 0 1 4 11.5 7.5 7.5 0 0 1 12 4a7.5 7.5 0 0 1 8 7.5Z" /></svg>
                                    {unread > 0 && <span className="chat-unread-badge">{unread > 9 ? '9+' : unread}</span>}
                                </NavLink>
                                <button className="btn secondary small" onClick={signOut}>Logout</button>
                            </>
                        ) : (
                            <Link className="btn small" to="/login">Login</Link>
                        )}
                    </nav>
                </div>
            </header>
            <main className="container">
                {back && <Link className="back-link" to={back.to}>{'< '}{back.label}</Link>}
                <div className="page-head">
                    <h1>{title}</h1>
                    {subtitle && <p>{subtitle}</p>}
                </div>
                {children}
            </main>
            <footer className="site-footer">
                <div className="inner">
                    <div>
                        <strong>PathFinder CGU Internship Platform</strong>
                        <div>Career Guidance Unit, University of Kelaniya</div>
                    </div>
                    <div>
                        <a href="https://www.kln.ac.lk/" target="_blank" rel="noreferrer">University website</a>
                    </div>
                </div>
            </footer>
        </>
    )
}
