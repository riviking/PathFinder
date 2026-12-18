import { useEffect } from 'react'

// Adds the class "in" to every element with class "reveal" when it scrolls into view.
// Pages without IntersectionObserver, or users who prefer reduced motion, see everything at once.
export default function useReveal() {
    useEffect(() => {
        const items = document.querySelectorAll('.reveal')
        const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
        if (!('IntersectionObserver' in window) || reduce) {
            items.forEach(el => el.classList.add('in'))
            return
        }
        const io = new IntersectionObserver(entries => {
            entries.forEach(e => {
                if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target) }
            })
        }, { threshold: 0.12 })
        items.forEach(el => io.observe(el))
        const late = new MutationObserver(() => {
            document.querySelectorAll('.reveal:not(.in)').forEach(el => io.observe(el))
        })
        late.observe(document.body, { childList: true, subtree: true })
        return () => { io.disconnect(); late.disconnect() }
    })
}
