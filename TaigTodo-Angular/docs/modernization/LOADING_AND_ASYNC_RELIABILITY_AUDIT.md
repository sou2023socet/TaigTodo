# TaigTodo Loading and Async Reliability Audit

Status: repository evidence audit; no global loading system implemented.

## Existing mechanisms

- Shared `LoadingSkeletonComponent` is used for page/component skeleton states.
- Routed components use local booleans or signals such as `loading`, `saving`, `archiving`, `updatingTicketId`, and `permissionsLoading`.
- Shared alert/toast components provide error/success feedback.
- `HttpClient` requests normally complete; no central request tracker or global HTTP progress layer exists.
- Timers are limited to toast timeout and unauthorized-session countdown; neither is used as a data-loading workaround.

## Findings

### ASYNC-001 - Backlog route/request race

- **Evidence:** `backlog.component.ts` previously subscribed to route params/query params and launched `getBacklog()` directly; route/filter refreshes could overlap. A slower earlier response could replace newer tickets and set `loading=false`.
- **Affected files:** `src/app/pages/backlog/backlog.component.ts`, `backlog.component.html`, backlog tests.
- **Root cause verified:** independent HTTP subscriptions were not composed with route streams; stale responses were not cancelled.
- **Severity:** High - stale data and incorrect loader state for navigation/filter changes.
- **Correction implemented:** route/query/refresh combined stream now uses `switchMap`; new requests cancel previous backlog requests. Loading and errors are updated only by active responses.
- **Remaining:** no timeout/cancellation policy beyond HttpClient/component destruction.

### ASYNC-002 - Project settings and route initialization can race on repeated params

- **Evidence:** project settings route `paramMap` loads settings and direct HTTP subscription can overlap route changes.
- **Affected files:** `project-settings.component.ts`.
- **Root cause:** lifecycle cleanup was missing and route requests are not composed/cancelled.
- **Severity:** Medium.
- **Correction:** route stream now uses `takeUntilDestroyed`; stale in-flight HTTP responses should be addressed with `switchMap` if repeated route parameter changes are demonstrated as a user race.

### ASYNC-003 - Password reset request guard and route cleanup

- **Evidence:** password reset has a local `loading` guard and route `queryParamMap` cleanup now; request completion sets loading in success/error.
- **Affected files:** `auth/password-reset.component.ts`.
- **Severity:** Medium.
- **Root cause/assessment:** no proven stuck-loading defect found. Lifecycle candidate fixed.
- **Recommended correction:** retain local submit state; add focused tests for duplicate submit and success/error reset if test setup permits.

### ASYNC-004 - Distributed loading state

- **Evidence:** loading flags are implemented independently across auth, layout, dashboard, project, settings, team, profile, and backlog components.
- **Affected files:** routed components and shared loading/alert/toast components.
- **Severity:** Medium - inconsistent feedback and maintenance risk.
- **Root cause:** no repository-wide async state policy.
- **Recommended correction:** keep local operation state and shared presentational skeleton/alert components; add a centralized request tracker only for proven cross-component route/app needs.

### ASYNC-005 - Concurrent team/settings loads may hide individual loaders

- **Evidence:** team settings has settings, statuses, roles, and project-option requests with independent loading/error state.
- **Affected files:** `pages/team-settings/team-settings.component.ts`.
- **Severity:** Medium.
- **Root cause:** independent nested requests can have overlapping lifecycle and broad `loading=false` timing.
- **Recommended correction:** inventory actual user race; use operation-specific signals or small composed observables rather than a global boolean.

### ASYNC-006 - Shared `currentUser$` and router streams

- **Evidence:** shared `BehaviorSubject` and router streams remain active after component destruction unless explicitly torn down.
- **Affected files:** workspace layout, dashboard, project dashboard.
- **Severity:** Medium.
- **Correction:** representative subscriptions use `takeUntilDestroyed`.

### ASYNC-007 - Legacy dashboard implementation

- **Evidence:** `src/app/pages/dashboard/dashboard/` was unreferenced by routes/imports and contained older lifecycle/subscription patterns.
- **Severity:** Low/maintenance.
- **Disposition:** removed as proven unreferenced legacy source and tests; routed `dashboard.component.ts` remains authoritative.

### ASYNC-008 - Timers

- **Evidence:** unauthorized-session countdown and toast timeout are unmanaged by RxJS but are explicitly cleared in their service lifecycles.
- **Affected files:** `unauthorized-session.service.ts`, `toast.service.ts`.
- **Severity:** Low.
- **Assessment:** timers are not arbitrary loading workarounds; preserve unless lifecycle bugs are reproduced.

### ASYNC-009 - Project settings repeated route changes

- **Evidence:** project settings route `paramMap` previously started independent settings requests for every route change.
- **Affected files:** `project-settings.component.ts`, project settings tests.
- **Root cause verified:** independent route subscriptions could allow stale responses and overlapping requests.
- **Severity:** High for stale navigation data.
- **Correction:** route stream uses `switchMap`; superseded settings requests are cancelled and loading starts for the active route.
- **Regression:** focused project settings stale-response test passes.

### ASYNC-010 - Password reset duplicate submissions

- **Evidence:** submit has an entry guard on `loading`, so overlapping submissions are blocked; success/error paths reset loading.
- **Affected files:** `password-reset.component.ts`, password reset tests.
- **Severity:** Medium.
- **Assessment:** guard and restoration behavior are present and now covered. No code change was needed beyond prior lifecycle cleanup.

### ASYNC-011 - Team settings nested requests

- **Evidence:** team settings starts settings/status/roles/project-option requests with operation-specific loading in some areas.
- **Affected files:** `team-settings.component.ts`.
- **Severity:** Medium; no reproduced stale-response or stuck-loader defect was found in this pass.
- **Assessment:** keep nested independent requests for now. Refactor only if permission-dependent sequencing or an error/loading race is reproduced.

### ASYNC-012 - Notifications and overlays

- **Evidence:** toast service replaces the active toast and clears/replaces its timer; toast has manual dismissal and success/error roles.
- **Evidence:** confirm dialog cancels on backdrop/Escape and has outside-card stop propagation.
- **Evidence:** team settings action menu has outside-click and Escape handling with tests.
- **Affected files:** `toast.service.ts`, toast/confirm components, team settings.
- **Severity:** Low/maintenance.
- **Assessment:** no replacement is justified. Existing critical errors in inline alerts are not uniformly acknowledgement-gated; this should remain a product/accessibility decision rather than assumed defect.

## Centralized loading architecture proposal

Use a **hybrid architecture**, not a global request tracker by default:

1. **Local operation-specific state:** preferred for forms, saves, deletes, uploads, route loads, and tickets.
2. **Shared presentational components:** skeleton, alert, toast, confirm dialog, and button/loading styles.
3. **Optional route-level deferred loading:** add only if routing currently produces a blank shell or repeated route-level API calls.
4. **Optional application initialization tracker:** only if startup currently waits on authentication/configuration; do not add for normal lazy-route operation.
5. **Global request tracker:** not recommended initially. If introduced later, it must support keyed/concurrent operation counts, cancellation, timeout, and opt-in scope. HTTP counts must not map to one boolean.

### State model

- `idle`, `loading`, `success`, `error`, `cancelled` are operation states.
- Concurrent requests use keyed operation counts or independent signals, never a shared boolean that one request may clear.
- HTTP/API behavior remains unchanged.
- Button submissions guard at entry and restore on success/error/cancellation.
- Skeleton/full-page loaders should be reserved for initial page/route waits.
- Section/card/table loaders should remain operation-local.
- Background operations use quiet feedback/toast and must not block primary content.

### Migration

1. Preserve existing local loading flags.
2. Standardize representative route/page/form states incrementally.
3. Add keyed helper/service only if two or more real features need concurrent cross-component tracking.
4. Add timeout/cancellation policy at request boundaries, not through arbitrary `setTimeout`.
5. Verify duplicate submissions and stale-response behavior with focused tests.

## First loading implementation batch

Backlog screen is the first batch because stale-response/loading behavior is reproducible in source:

- consistent initial loading;
- switchMap cancellation of superseded backlog requests;
- active-request loading/error handling;
- no global loading system;
- focused stale-response test.
