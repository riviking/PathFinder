import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider, useAuth } from './AuthContext'
import Login from './pages/Login'
import Register from './pages/Register'
import Home from './pages/Home'
import Profile from './pages/Profile'
import ProfileSettings from './pages/ProfileSettings'
import StaffAccounts from './pages/StaffAccounts'
import InternshipDetails from './pages/InternshipDetails'
import DeadlineCalendar from './pages/DeadlineCalendar'
import AdminNotices from './pages/AdminNotices'
import Chat from './pages/Chat'

// login වී නැත්නම් /login වෙත; role නොගැළපෙනවා නම් Home වෙත
function RequireLogin({ children, roles }) {
    const { user, loading } = useAuth()
    if (loading) return <p>Loading...</p>
    if (!user) return <Navigate to="/login" replace />
    if (roles && !roles.includes(user.role)) return <Navigate to="/" replace />
    return children
}

export default function App() {
    return (
        <AuthProvider>
            <BrowserRouter useTransitions={false}>
                <Routes>
                    <Route path="/login" element={<Login />} />
                    <Route path="/admin/login" element={<Login admin />} />
                    <Route path="/register" element={<Register />} />
                    <Route path="/" element={<Home />} />
                    <Route path="/internships/:noticeId" element={<InternshipDetails />} />
                    <Route path="/profile" element={<RequireLogin roles={['STUDENT']}><Profile /></RequireLogin>} />
                    <Route path="/profile/settings" element={<RequireLogin roles={['STUDENT']}><ProfileSettings /></RequireLogin>} />
                    <Route path="/deadlines" element={<RequireLogin roles={['STUDENT']}><DeadlineCalendar /></RequireLogin>} />
                    <Route path="/saved" element={<Navigate to="/profile" replace />} />
                    <Route path="/admin/staff" element={<RequireLogin roles={['ADMIN']}><StaffAccounts /></RequireLogin>} />
                    <Route path="/admin/notices" element={<RequireLogin roles={['ADMIN', 'STAFF']}><AdminNotices /></RequireLogin>} />
                    <Route path="/chat" element={<RequireLogin roles={['STUDENT', 'STAFF', 'ADMIN']}><Chat /></RequireLogin>} />
                </Routes>
            </BrowserRouter>
        </AuthProvider>
    )
}
