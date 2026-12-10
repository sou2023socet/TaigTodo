# Frontend Summary Report

## Project
- Framework: **Angular**
- Styling: **Tailwind CSS**
- Build status: **`npm run build` succeeds**

---

## Implemented Features

### Authentication
- **Login page**
  - `tenantId`, `username`, `password`
  - Redirects to dashboard on success
  - Displays backend error messages
- **Registration page**
  - `tenantId`, `username`, `password`, `confirmPassword`
  - Enforces password policy:
    - min 8 chars
    - uppercase
    - lowercase
    - digit
    - special char
  - Client-side password confirmation validation

### CSRF & Session Management
- Central `ApiService` handles:
  - `withCredentials: true`
  - `Content-Type: application/json`
  - `Accept: application/json`
  - `X-XSRF-TOKEN` header when token is available
- `AuthService`:
  - logs in via `/api/auth/login`
  - fetches CSRF token from `/api/auth/csrf`
  - stores current authenticated user state

### Dashboard
- Main view includes:
  - Sidebar with tenant/user display
  - Section list and "Add Section" prompt
  - Table with columns:
    - Date
    - Topic
    - Summary
    - Status
    - Priority
    - Section
    - Actions
- Todo actions:
  - **Edit**
  - **Delete**
  - **Copy**
- Pagination controls with previous/next

---

## Core Files

### Application Structure
- `src/app/auth/` — authentication screens and supporting auth components
- `src/app/core/` — configuration, guards, interceptors, messages, models, services, and utilities
- `src/app/layouts/` — authenticated workspace shell
- `src/app/pages/` — routed workspace screens
- `src/app/shared/components/` — reusable UI components and their templates
- `src/styles/tokens.css` — shared light/dark theme color tokens
- `public/assets/` — logos, icons, illustrations, and app artifacts
- `public/favicon.svg` — styled TaigTodo browser-tab icon

### Models
- `src/app/core/models/status.enum.ts`
- `src/app/core/models/priority.enum.ts`
- `src/app/core/models/api-response.interface.ts`
- `src/app/core/models/auth-request.interface.ts`
- `src/app/core/models/auth-response.interface.ts`
- `src/app/core/models/todo.interface.ts`
- `src/app/core/models/todo-request.interface.ts`
- `src/app/core/models/page-response.interface.ts`
- `src/app/core/models/csrf-token.interface.ts`

### Services
- `src/app/core/services/api.service.ts`
- `src/app/core/services/auth.service.ts`
- `src/app/core/services/todo.service.ts`

### Components
- `src/app/auth/login.component.ts`
- `src/app/auth/register.component.ts`
- `src/app/pages/dashboard/dashboard.component.ts`

### Routing / App Shell
- `src/app/app.routes.ts`
- `src/app/app.config.ts`
- `src/app/app.html`
- `src/app/app.ts`

### Guard
- `src/app/core/guards/auth.guard.ts`

---

## Notes
- The frontend is currently built for Angular’s standalone component setup.
- Routed authentication and workspace screens are lazy-loaded.
- Shared theme colors are defined in `src/styles/tokens.css` and consumed by the global and shared-component styles.
- The dashboard uses Tailwind utility classes for responsive styling.
- The app currently has a local in-memory section add prompt; backend section persistence is not yet implemented.
