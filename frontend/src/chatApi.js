import { api } from './api'

export async function messageAdminAboutInternship(notice) {
    const people = await api('/api/directory/users')
    const admin = people.find(person => person.role === 'ADMIN')
    if (!admin) throw new Error('No active administrator is available for messaging.')

    const conversation = await api(`/api/chat/conversations?participantId=${encodeURIComponent(admin.id)}`, { method: 'POST' })
    const deadline = notice.deadline ? new Date(notice.deadline).toLocaleDateString() : 'not specified'
    const content = [
        `Hello ${admin.name || 'CGU Admin'},`,
        `I would like to ask about this internship: ${notice.title || 'Untitled internship'}.`,
        `Company: ${notice.company || 'Not specified'}`,
        `Application deadline: ${deadline}`,
        `View internship: ${window.location.origin}/internships/${encodeURIComponent(notice.id)}`,
        `Please let me know more details.`,
    ].join('\n')

    await api(`/api/chat/conversations/${conversation.id}/messages`, {
        method: 'POST',
        body: { content },
    })
    return conversation
}
