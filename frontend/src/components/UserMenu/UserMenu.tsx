import { useNavigate } from 'react-router'
import { useAuth } from '../../context/useAuth'
import './UserMenu.css'

/** Logged-in user's name and a logout button, shown in the navbar. */
export default function UserMenu() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  if (!user) {
    return null
  }

  function handleLogout() {
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <div className="user-menu">
      <span className="user-menu__avatar" aria-hidden="true">
        {user.name.trim().charAt(0).toUpperCase()}
      </span>
      <span className="user-menu__name" title={user.email}>
        {user.name}
      </span>
      <button type="button" className="user-menu__logout" onClick={handleLogout}>
        Log out
      </button>
    </div>
  )
}
