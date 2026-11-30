import Layout from '../Layout'
import StudentDashboard from './StudentDashboard'

export default function Home() {
    return (
        <Layout
            title="Internship Opportunities"
            subtitle="Browse published internships and upcoming application deadlines."
        >
            <StudentDashboard />
        </Layout>
    )
}