import type { ReactNode } from 'react'
import { Link, NavLink } from 'react-router'
import './Navbar.css'

interface NavbarProps {
  /** Items shown on the right side (status badge, user menu, ...). */
  children?: ReactNode
}

/** Top application bar with the app name and main navigation. */
export default function Navbar({ children }: NavbarProps) {
  return (
    <header className="navbar">
      <div className="navbar__left">
        <Link to="/projects" className="navbar__brand">
          <img src="/favicon.svg" alt="" width={24} height={24} className="navbar__logo" />
          SpectrumSim
        </Link>
        <nav aria-label="Main">
          <NavLink to="/projects" end className="navbar__link">
            Projects
          </NavLink>
        </nav>
      </div>
      <div className="navbar__actions">{children}</div>
    </header>
  )
}
