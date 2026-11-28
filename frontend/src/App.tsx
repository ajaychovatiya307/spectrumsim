import Navbar from './components/Navbar/Navbar'
import ApiStatusIndicator from './features/health/ApiStatusIndicator'
import MapPage from './pages/MapPage'

export default function App() {
  return (
    <div className="app-layout">
      <Navbar>
        <ApiStatusIndicator />
      </Navbar>
      <MapPage />
    </div>
  )
}
