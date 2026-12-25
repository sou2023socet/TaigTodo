# TaigTodo Web

Angular 21 single-page application for the TaigTodo workspace. Its API base URL
is selected at runtime by `public/app-config.js`.

## Requirements

- Node.js 24 and npm
- TaigTodo backend available at the URL selected in `public/app-config.js`

## Install and start locally

Run these commands from this directory:

```powershell
npm ci
npm start
```

Open `http://localhost:4200`. The default `apiBaseUrl: '/api'` forwards requests
to the local backend at `http://localhost:8080` using
[proxy.conf.json](./proxy.conf.json).
Start and configure a database for the backend first; see the backend
[README](<../../Project - TaigTodo/TaigTodo-Backend/README.md>).

To run the local web app against a remote or production backend, set
`apiBaseUrl` in `public/app-config.js` to its HTTPS API URL, including `/api`,
for example `https://api.example.com/api`. The browser then connects directly
to that backend, so its CORS profile must allow the local origin. For UAT or
production, this requires the explicit `APP_LOCAL_ACCESS_APPROVED=true`
backend setting and an exact `APP_CORS_LOCAL_ORIGINS` allowlist. Runtime config
is public and must never contain credentials or tokens. Refresh the browser
after changing it.

On Windows, `start-dev.bat` installs locked dependencies if `node_modules` is
missing and starts the development server.

## Workspace pages

- `/dashboard` - ticket overview
- `/projects` - project directory
- `/projects/:projectName/dashboard` and `/backlog` - project dashboard and backlog
- `/projects/:projectName/settings` - project settings
- `/team/settings` - members, roles, permissions, and workflow statuses
- `/settings/profile` - personal profile and avatar
- `/ticket/:id` - ticket details and comments
- `/verify-email`, `/forgot-password`, `/forgot-account`, and `/reset-password` - account workflows

Registration requires email confirmation. Sign-in may require a one-time email
code, and password recovery uses a one-time link.

Forgot-account recovery uses a six-digit email OTP and requires the workspace ID.
Cloudflare Turnstile is optional; enable `captchaEnabled` and set `captchaSiteKey`
at runtime, and set `TAIGTODO_CAPTCHA_SECRET` in the backend environment.
Google, GitHub, and LinkedIn buttons appear only when their corresponding
`googleSignInUrl`, `githubSignInUrl`, or `linkedinSignInUrl` runtime URLs are
configured. Provider client secrets must remain in backend/deployment configuration.

## Tests and production build

Run unit tests:

```powershell
npm test
```

Create the optimized production bundle:

```powershell
npm run build -- --configuration production
```

The output is written to `dist/Todo-List-web-dashboard/browser`. The
`build-prod.bat` script runs the same production build on Windows. The
production bundle uses the relative `/api` path, so deploy it behind a web
server or reverse proxy that routes `/api/` to the backend.

## Docker

From the backend directory, choose a local full-stack compose file:

```powershell
docker compose up --build -d
docker compose -f docker-compose.postgresql.yml up --build -d
docker compose -f docker-compose.mysql.yml up --build -d
```

The Compose frontend serves this production build through unprivileged Nginx
and proxies `/api/` to the backend container. The frontend is available at
`http://localhost:4200`. Production deployments must configure their own
trusted TLS endpoint and backend upstream.
