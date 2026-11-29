import type { ReactNode } from 'react'
import './AuthCard.css'

interface AuthCardProps {
  title: string
  subtitle?: string
  children: ReactNode
  /** e.g. "No account yet? Create one" link below the card content. */
  footer?: ReactNode
}

/** Centered card used by the login and register pages. */
export default function AuthCard({ title, subtitle, children, footer }: AuthCardProps) {
  return (
    <main className="auth-page">
      <section className="auth-card" aria-labelledby="auth-card-title">
        <div className="auth-card__brand">
          <img src="/favicon.svg" alt="" width={28} height={28} />
          <span>SpectrumSim</span>
        </div>
        <h1 id="auth-card-title" className="auth-card__title">
          {title}
        </h1>
        {subtitle && <p className="auth-card__subtitle">{subtitle}</p>}
        {children}
        {footer && <div className="auth-card__footer">{footer}</div>}
      </section>
    </main>
  )
}
