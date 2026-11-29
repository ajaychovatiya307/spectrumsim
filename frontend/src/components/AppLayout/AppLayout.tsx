import { Outlet } from 'react-router'
import ApiStatusIndicator from '../../features/health/ApiStatusIndicator'
import Navbar from '../Navbar/Navbar'
import UserMenu from '../UserMenu/UserMenu'

/** Main application frame: navbar on top, the current page below. */
export default function AppLayout() {
  return (
    <div className="app-layout">
      <Navbar>
        <ApiStatusIndicator />
        <UserMenu />
      </Navbar>
      <Outlet />
    </div>
  )
}
