# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Initial repository setup: README, LICENSE, CHANGELOG, .gitignore, .editorconfig, PR template.
- Backend skeleton: Spring Boot 4.2, Java 25, Maven wrapper, layered package structure, temporary permit-all security, Testcontainers-based tests.
- Docker Compose service for local PostgreSQL 16 with a persistent volume and healthcheck; `.env.example`.
- Spring profiles `dev` (local defaults) and `prod` (no defaults, fails fast); database settings from env variables.
- Flyway baseline migration `V1__init.sql` with an integration test.
- Global exception handler returning a standard error JSON (timestamp, status, error, message, path).
- `X-Correlation-Id` request filter; the ID is added to every log line.
- `GET /api/v1/health` endpoint; Actuator health (with liveness/readiness probes), info and metrics.
- Swagger UI at `/swagger-ui.html` with API title, description and version.
- Frontend skeleton: React 19, Vite 8, TypeScript (strict), ESLint + Prettier, feature-based folder structure.
- Axios HTTP client configured from `VITE_API_BASE_URL`; frontend `.env.example`.
- CORS for `/api/**` with allowed origins from `CORS_ALLOWED_ORIGINS` (dev default `http://localhost:5173`, required in prod).
- Full-screen Leaflet map centered on Trivandrum with a top navbar.
- API status indicator in the navbar (polls `/api/v1/health` every 30 s).
- JaCoCo coverage report and a 70% line-coverage minimum for the service layer.
- GitHub Actions CI: backend `mvn verify` with JaCoCo report, frontend lint, format check and build.
- Dependabot weekly updates for Maven, npm and GitHub Actions, targeting develop.
- `users` table migration (unique lowercase email, role check, created_at default).
- `User` entity, `Role` enum (USER, ADMIN) and `UserRepository`.
- `JwtService`: signed access (15 min) and refresh (7 days) tokens; secret from `JWT_SECRET`.
- Stateless JWT security: Bearer token filter, public vs. protected endpoints, BCrypt password encoder, 401/403 as standard error JSON.
- Auth API: `POST /api/v1/auth/register` (409 on duplicate email), `/login` (401 on bad credentials), `/refresh`, `GET /api/v1/auth/me`; Swagger "Authorize" button for Bearer tokens.
- Rate limiting on register, login and refresh (per client IP and endpoint, 10 requests per minute by default); 429 with `Retry-After`.
- Frontend token handling: access token in memory, refresh token in localStorage; Axios interceptors add the Bearer token and refresh once on 401 (shared between concurrent requests). Vitest unit tests, run in CI.
- `AuthContext` / `useAuth()`: user, status, login, register, logout; silent session restore on startup and logout across browser tabs.
- Client-side routing with React Router; shared app layout (navbar + page).
- Reusable form components (TextField, Button with loading state, Alert) and friendly API error messages.
- Login and register pages with client-side validation matching the backend rules, inline errors and loading states.
- Protected routes: the map requires login; anonymous users are sent to login and returned to the requested page afterwards; logged-in users skip login/register.
- Navbar shows the logged-in user's name and a logout button.
- `projects` table migration with database checks on coordinates and bounds.
- Project API: `/api/v1/projects` CRUD with pagination (max 100 per page), sort whitelist, and 403 for other users' projects.
- `towers` table and `TowerType` (5G mmWave, 5G mid-band, 4G LTE) with default frequency, power, range and cost.
- Projects report their tower count and cannot be shrunk so that existing towers fall outside the area.
- Tower API: `/api/v1/projects/{id}/towers` CRUD (towers must be inside the project area, max 500 per project) and `GET /api/v1/tower-types`.
- Projects page: list (paginated), create and edit in a dialog, delete with confirmation; empty, loading and error states. Home now opens the projects list.
- Project map page (`/projects/:id`): map fitted to the project area, area outline, a marker per tower coloured by type, legend; clear not-found / no-access states.
- Edit towers on the map: click inside the area to add (name + type), drag a marker to move (snaps back if not allowed), delete from the marker popup.
- Tower side panel: plan summary (count, total cost in ₹, towers per type) and a tower list; choosing a tower flies the map to it, clicking a marker highlights its row.
- Geo and signal utilities: Haversine distance, Free Space Path Loss, received signal strength.
- Coverage engine: grid over the project area, strongest received signal per cell (FSPL + antenna gain + environment loss, range cut-off), STRONG/WEAK/NONE classification, parallel computation, summary with coverage % and dead zones; all settings in `app.coverage`.
- Coverage API `GET /api/v1/projects/{id}/coverage` (summary + grid cells), cached per project with Caffeine and evicted after any tower or project change.
- Coverage responses are gzip-compressed and cell coordinates are rounded to 6 decimals (12 000-cell grid: 1.1 MB → 49 KB on the wire).
- Coverage benchmark (sequential vs parallel, three grid sizes) with results documented in `docs/coverage-concepts.md`; skipped in normal builds.
- Coverage engine runs in parallel only when the grid is big enough (cells × towers ≥ 200 000); small grids stay on one thread.
- Coverage cache is bounded by total grid cells (a memory budget, default 500 000 cells ≈ 29 MB) with a configurable expiry (`app.cache.coverage`).
- Concurrent coverage requests for the same uncached project share one calculation (no cache stampede).
- Frontend coverage client and `useCoverage` hook (loading/error state, keeps the previous result while reloading, ignores outdated answers).
- Coverage heatmap on the project map (green strong, yellow weak, red dead zone) with a show/hide switch and a legend showing the configured thresholds.
- Coverage summary panel next to the map: coverage % with strong/weak bar, dead zones (cells and km²), total cost in ₹ and towers per type, all from the coverage API.
- Live coverage: the heatmap and summary recalculate automatically 500 ms after the last tower change, with a recalculating indicator on the map.
- Error boundary around the project map: if the map crashes, a message with a retry button is shown and the rest of the page keeps working.
- Dead-zone detection: connected NONE regions found with breadth-first search; largest zone with size, area, centre and bounding box.
- Tower suggestion API `POST /api/v1/projects/{id}/suggest`: proposes the tower with the most new coverage per rupee for the largest dead zone, with coverage before/after and added cost; nothing is created until accepted.
- "Suggest tower" on the project map: dashed preview of the proposed tower with its range, coverage before/after and cost; Accept creates it (coverage updates), Dismiss discards it.
- `POST /api/v1/projects/{id}/duplicate`: copies a project and its towers as "<name> – Plan B" (next free letter) to try alternatives.
- Compare page (`/compare?a=&b=`): two plans side by side with coverage, strong share, covered area, dead zones, total cost, cost per covered km² and towers; the better value of each metric is highlighted.
- "Duplicate as new plan" on the project page: copies the plan and opens the comparison of the original and the copy.
- No-build zones: `/api/v1/projects/{id}/no-build-zones` CRUD (inside the project, max 50, never over towers); towers placed or moved into a zone are rejected with a clear message; duplicated projects keep their zones.
- Tower suggestions respect no-build zones: never placed inside one, and areas inside zones (e.g. the sea) are not targeted as dead zones.
- Map: "Draw no-build zone" button to drag a rectangle (clipped to the project area); zones shown as grey hatched areas with rename and delete in their popup.
