# TaigTodo Runtime Simulation Report

Simulation date: 2026-12-24

## Runtime status

- Backend: running on `127.0.0.1:8080`
- Frontend: running on `127.0.0.1:4200`
- Local PostgreSQL Docker container: `taigtodo-pg`, port 5432
- Docker daemon: running

## Demo accounts

For this local simulation, login-code challenges were set to the known demo code `123456` in the local database because external SMTP delivery could not be used as an interactive browser credential source.

| Role | Tenant | Username | Password | Email code |
|---|---|---|---|---|
| OWNER | demo | demo-admin | Demo@12345 | 123456 |
| DEVELOPER | demo | demo-member | Demo@12345 | 123456 |

These credentials are simulation-only and should not be reused or deployed outside local test data.

## Data created

- Tenant: `demo`
- Project: `Demo Project`
- Ticket: `Demo ticket`
- Comment: `Automated simulation comment`
- Team member: `demo-member`
- Project description: `Automated demo project description`
- Profile name updated: `Demo Administrator Updated`

## Browser routes/screens exercised

- `/login`
- `/register`
- `/forgot-password`
- `/verify-email?token=invalid`
- `/dashboard`
- `/projects`
- `/projects/Demo%20Project/dashboard`
- `/projects/Demo%20Project/backlog`
- `/projects/Demo%20Project/settings`
- `/team/settings`
- `/settings/profile`
- `/ticket/<id>`

## Operations exercised

- Demo registration
- Demo owner login and login-code verification
- Demo member login and login-code verification
- Project creation
- Ticket creation
- Ticket status update
- Comment creation
- Project settings save
- Profile update
- Team member creation
- Team Roles tab
- Team Ticket workflow tab
- Theme switch persistence
- Protected-route redirect after local session storage clearing
- Mobile navigation open/close and horizontal-overflow check

## Browser verification evidence

- Login and registration opened successfully.
- Login: 390px viewport had `scrollWidth === clientWidth`.
- Registration: 375px viewport had `scrollWidth === clientWidth`.
- Projects mobile view had `scrollWidth === clientWidth`.
- Mobile navigation opened and sidebar became visible.
- Project, backlog, settings, team, profile, dashboard, and ticket routes rendered through the live backend/frontend.
- Ticket status and comment operations updated rendered UI.
- Profile and project settings save operations showed success notifications.
- Team member creation updated the member count/list.
- Protected route navigation redirected unauthenticated sessions to `/login?returnUrl=%2Fprojects`.

## Test/build status

- Full unit suite latest: 21 test files, 68 tests passed.
- Shared confirm-dialog test: passed.
- Production build: passed.
- `git diff --check`: passed.
- Existing Angular component-style budget warnings remain for Dashboard and Team Settings; no error budget was reported.

## Limitations

- Not every application function can be claimed from source/browser smoke alone.
- No complete desktop authenticated visual sweep was captured.
- No full WCAG audit or focus-trapping audit was performed.
- No browser automation suite is committed/configured for repeatable all-screen checks.
- Live external SMTP delivery was not used as the browser credential source; known codes were injected only into local database simulation challenges.
- Backend and frontend processes should be kept running for continued use.
