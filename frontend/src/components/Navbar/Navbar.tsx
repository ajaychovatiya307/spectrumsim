import type { ReactNode } from 'react'
import './Navbar.css'

interface NavbarProps {
  /** Items shown on the right side (status badge, user menu, ...). */
  children?: ReactNode
}

/** Top application bar with the app name. Reusable: pages pass their own right-side items. */
export default function Navbar({ children }: NavbarProps) {
  return (
    <header className="navbar">
      <span className="navbar__brand">
        <img src="/favicon.svg" alt="" width={24} height={24} className="navbar__logo" />
        SpectrumSim
      </span>
      <div className="navbar__actions">{children}</div>
    </header>
  )
}
