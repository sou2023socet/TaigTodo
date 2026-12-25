# TaigTodo Subscription Lifecycle Audit

Baseline: 84 textual `.subscribe(` occurrences found by repository search in `src/app/**/*.ts` (including tests). This is an inventory, not a finding of 84 leaks.

## Method

Each occurrence is classified by observable lifetime. HTTP requests are generally expected to complete and are not given lifecycle operators merely for completion. Router/state streams and test/test-output subscriptions receive separate treatment.

## Findings

### Genuine lifecycle risks

1. `currentUser$` is a shared service `BehaviorSubject` and was subscribed to in workspace layout and dashboard components. It remains active until subscription teardown.
2. `Router.events`, `paramMap`, and `queryParamMap` are long-lived/router streams; representative route subscriptions now need/receive lifecycle ownership.
3. Nested and action request subscriptions should be reviewed for cancellation/concurrency, but HTTP observables generally complete and nested composition should be improved only where a demonstrated race exists.
4. 84 is an initial count, including test subscriptions; it does not itself prove memory leaks.

### Implemented representative batch

- Workspace layout: `currentUser$` and `Router.events` use `takeUntilDestroyed(DestroyRef)`.
- Project dashboard: route `paramMap` uses `takeUntilDestroyed(DestroyRef)`.
- Dashboard: `currentUser$` and route `queryParamMap` use `takeUntilDestroyed(DestroyRef)` or a component lifecycle strategy.

HTTP calls in these components were not given lifecycle operators when completion is provided by Angular `HttpClient`.

## Per-occurrence inventory

Key: **A** HTTP/action request (normally completes), **R** router/navigation stream, **S** shared service stream, **E** test/event stream, **V** request variable/composed observable.

| Occurrence | File/component | Source/lifetime | Completes automatically | Cleanup necessary | Current cleanup | Recommended action |
|---|---|---|---|---|---|---|
| 1 | `auth/verify-email.component.ts:41` | Verify-registration HTTP | Yes (HTTP) | Normally no | HttpClient completion | Keep; no added lifecycle operator needed |
| 2 | `layouts/workspace-layout.component.ts:41` | `currentUser$` shared `BehaviorSubject` | No | Yes | `takeUntilDestroyed` added | Retain; shared-state stream |
| 3 | `layouts/workspace-layout.component.ts:42` | Profile HTTP | Yes | Normally no | HttpClient completion | Keep |
| 4 | `layouts/workspace-layout.component.ts:51` | Router `NavigationEnd` | No | Yes | `takeUntilDestroyed` added | Retain |
| 5 | `layouts/workspace-layout.component.ts:55` | Sections HTTP | Yes | Normally no | HttpClient completion | Keep |
| 6 | `auth/registration/registration.ts:59` | Register HTTP | Yes | Normally no | HttpClient completion | Keep |
| 7 | `auth/register.component.ts:62` | Register HTTP | Yes | Normally no | HttpClient completion | Keep |
| 8 | `auth/password-reset.component.ts:79` | Route `queryParamMap` | No | Yes | No component cleanup | Add lifecycle management or convert to route signal/AsyncPipe |
| 9 | `auth/password-reset.component.ts:120` | Composed/request variable | HTTP normally | Normally no | HttpClient completion | Keep; review request rebinding |
| 10 | `auth/login.component.ts:67` | Verify-code HTTP | Yes | Normally no | HttpClient completion | Keep |
| 11 | `auth/login.component.ts:83` | Login HTTP | Yes | Normally no | HttpClient completion | Keep |
| 12 | `auth/login.component.ts:111` | Resend HTTP | Yes | Normally no | HttpClient completion | Keep |
| 13 | `pages/project-dashboard.component.ts:70` | Route `paramMap` | No | Yes | `takeUntilDestroyed` added | Retain |
| 14 | `pages/project-dashboard.component.ts:74` | Members HTTP | Yes | Normally no | HttpClient completion | Keep |
| 15 | `pages/project-dashboard.component.ts:78` | Team settings HTTP | Yes | Normally no | HttpClient completion | Keep |
| 16 | `pages/project-dashboard.component.ts:156` | Nested/composed project load HTTP | Yes | Normally no | HttpClient completion | Review composition rather than lifecycle |
| 17 | `pages/project-dashboard.component.ts:183` | Project settings HTTP | Yes | Normally no | HttpClient completion | Keep |
| 18 | `pages/project-dashboard.component.ts:193` | Composed project load observable | Usually HTTP completion | Normally no | HttpClient completion | Review nested subscription/composition |
| 19 | `pages/project-dashboard.component.ts:197` | Workflow statuses HTTP | Yes | Normally no | HttpClient completion | Keep |
| 20 | `shared/components/shared-ui-components.spec.ts:32` | Component `valueChange` test output | Depends emitter | Test fixture lifetime | Test teardown | Test subscription acceptable |
| 21 | `shared/components/shared-ui-components.spec.ts:33` | Component `searchSubmitted` test output | Depends emitter | Test fixture lifetime | Test teardown | Test subscription acceptable |
| 22 | `pages/ticket-detail.component.ts:56` | Workflow statuses HTTP | Yes | Normally no | HttpClient completion | Keep |
| 23 | `pages/ticket-detail.component.ts:65` | Ticket HTTP | Yes | Normally no | HttpClient completion | Keep |
| 24 | `pages/ticket-detail.component.ts:85` | Comments HTTP | Yes | Normally no | HttpClient completion | Keep |
| 25 | `pages/ticket-detail.component.ts:95` | Add-comment HTTP | Yes | Normally no | HttpClient completion | Keep |
| 26 | `pages/ticket-detail.component.ts:115` | Update-status HTTP | Yes | Normally no | HttpClient completion | Keep |
| 27 | `auth/login/login.ts:41` | Login HTTP | Yes | Normally no | HttpClient completion | Keep |
| 28 | `pages/profile-settings.component.ts:39` | Profile HTTP | Yes | Normally no | HttpClient completion | Keep |
| 29 | `pages/profile-settings.component.ts:60` | Composed profile action | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 30 | `pages/profile-settings.component.ts:85` | Upload HTTP | Yes | Normally no | HttpClient completion | Keep |
| 31 | `pages/profile-settings.component.ts:109` | Remove-avatar HTTP | Yes | Normally no | HttpClient completion | Keep |
| 32 | `pages/team-settings.component.ts:113` | Team settings HTTP | Yes | Normally no | HttpClient completion | Keep |
| 33 | `pages/team-settings.component.ts:118` | Nested workflow HTTP | Yes | Normally no | HttpClient completion | Review nesting |
| 34 | `pages/team-settings.component.ts:123` | Nested roles HTTP | Yes | Normally no | HttpClient completion | Review nesting |
| 35 | `pages/team-settings.component.ts:130` | Nested project-options HTTP | Yes | Normally no | HttpClient completion | Review nesting |
| 36 | `pages/team-settings.component.ts:168` | Member projects HTTP | Yes | Normally no | HttpClient completion | Keep |
| 37 | `pages/team-settings.component.ts:222` | Update member projects HTTP | Yes | Normally no | HttpClient completion | Keep |
| 38 | `pages/team-settings.component.ts:283` | Composed update/action | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 39 | `pages/team-settings.component.ts:309` | Update role HTTP | Yes | Normally no | HttpClient completion | Keep |
| 40 | `pages/team-settings.component.ts:327` | Update status HTTP | Yes | Normally no | HttpClient completion | Keep |
| 41 | `pages/team-settings.component.ts:345` | Delete member HTTP | Yes | Normally no | HttpClient completion | Keep |
| 42 | `pages/team-settings.component.ts:364` | Add member HTTP | Yes | Normally no | HttpClient completion | Keep |
| 43 | `pages/team-settings.component.ts:394` | Composed action HTTP | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 44 | `pages/team-settings.component.ts:454` | Request variable HTTP | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 45 | `pages/team-settings.component.ts:475` | Delete role HTTP | Yes | Normally no | HttpClient completion | Keep |
| 46 | `pages/team-settings.component.ts:506` | Composed action HTTP | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 47 | `pages/team-settings.component.ts:526` | Request variable HTTP | Usually HTTP completion | Normally no | HttpClient completion | Keep |
| 48 | `pages/team-settings.component.ts:547` | Delete status HTTP | Yes | Normally no | HttpClient completion | Keep |
| 49 | `core/services/auth.service.spec.ts:25` | Login HTTP test subscription | Yes | Test teardown | HttpTestingController/test teardown | Test subscription acceptable |
| 50 | `core/services/auth.service.spec.ts:33` | Verify-code HTTP test subscription | Yes | Test teardown | HttpTestingController/test teardown | Test subscription acceptable |
| 51 | `pages/projects.component.ts:48` | List projects HTTP | Yes | Normally no | HttpClient completion | Keep |
| 52 | `pages/projects.component.ts:65` | Create section HTTP | Yes | Normally no | HttpClient completion | Keep |
| 53 | `pages/backlog.component.ts:48` | Workflow statuses HTTP | Yes | Normally no | HttpClient completion | Keep |
| 54 | `pages/backlog.component.ts:52` | Combined route param/query streams | No | Yes | No cleanup | Add lifecycle management or route observables |
| 55 | `pages/backlog.component.ts:100` | Composed/data request | HTTP usually | Normally no | HttpClient completion | Review composition |
| 56 | `pages/backlog.component.ts:164` | Update-status HTTP | Yes | Normally no | HttpClient completion | Keep |
| 57 | `pages/dashboard.component.ts:97` | `currentUser$` shared stream | No | Yes | `takeUntilDestroyed` added | Retain |
| 58 | `pages/dashboard.component.ts:99` | Workflow statuses HTTP | Yes | Normally no | HttpClient completion | Keep |
| 59 | `pages/dashboard.component.ts:107` | Route `queryParamMap` | No | Yes | `takeUntilDestroyed` added | Retain |
| 60 | `pages/dashboard.component.ts:119` | Members HTTP | Yes | Normally no | HttpClient completion | Keep |
| 61 | `pages/dashboard.component.ts:124` | Nested project-options HTTP | Yes | Normally no | HttpClient completion | Review nesting |
| 62 | `pages/dashboard.component.ts:130` | Nested roles HTTP | Yes | Normally no | HttpClient completion | Review nesting |
| 63 | `pages/dashboard.component.ts:166` | Update role HTTP | Yes | Normally no | HttpClient completion | Keep |
| 64 | `pages/dashboard.component.ts:173` | Sections HTTP | Yes | Normally no | HttpClient completion | Keep |
| 65 | `pages/dashboard.component.ts:202` | Composed/action request | Usually HTTP | Normally no | HttpClient completion | Keep |
| 66 | `pages/dashboard.component.ts:280` | Delete ticket HTTP | Yes | Normally no | HttpClient completion | Keep |
| 67 | `pages/dashboard.component.ts:312` | Composed/action request | Usually HTTP | Normally no | HttpClient completion | Keep |
| 68 | `pages/dashboard.component.ts:342` | Create section HTTP | Yes | Normally no | HttpClient completion | Keep |
| 69 | `pages/dashboard.component.ts:365` | Add member HTTP | Yes | Normally no | HttpClient completion | Keep |
| 70 | `pages/dashboard.component.ts:377` | Delete member HTTP | Yes | Normally no | HttpClient completion | Keep |
| 71 | `pages/project-settings.component.ts:41` | Route `paramMap` | No | Yes | No cleanup | Add lifecycle management |
| 72 | `pages/project-settings.component.ts:49` | Project settings HTTP | Yes | Normally no | HttpClient completion | Keep |
| 73 | `pages/project-settings.component.ts:71` | Composed settings action | Usually HTTP | Normally no | HttpClient completion | Keep |
| 74 | `pages/project-settings.component.ts:100` | Archive project HTTP | Yes | Normally no | HttpClient completion | Keep |
| 75 | `pages/dashboard/dashboard.ts:49` | `currentUser$` shared stream | No | Yes | No cleanup (legacy/non-routed candidate) | Lifecycle cleanup or removal if confirmed unused |
| 76 | `pages/dashboard/dashboard.ts:57` | Sections HTTP | Yes | Normally no | HttpClient completion | Keep |
| 77 | `pages/dashboard/dashboard.ts:76` | Request variable HTTP | Usually HTTP | Normally no | HttpClient completion | Keep |
| 78 | `pages/dashboard/dashboard.ts:128` | Delete ticket HTTP | Yes | Normally no | HttpClient completion | Keep |
| 79 | `pages/dashboard/dashboard.ts:159` | Request variable HTTP | Usually HTTP | Normally no | HttpClient completion | Keep |
| 80 | `core/interceptors/auth.interceptor.spec.ts:41` | Interceptor test Observable | Test controlled | Test teardown | Test subscription | Test subscription acceptable |
| 81 | `core/interceptors/auth.interceptor.spec.ts:60` | Interceptor test Observable | Test controlled | Test teardown | Test subscription | Test subscription acceptable |
| 82 | `core/interceptors/auth.interceptor.spec.ts:61` | Interceptor test Observable | Test controlled | Test teardown | Test subscription | Test subscription acceptable |
| 83 | `core/interceptors/auth.interceptor.spec.ts:63` | Interceptor test Observable | Test controlled | Test teardown | Test subscription | Test subscription acceptable |
| 84 | `core/interceptors/auth.interceptor.spec.ts:78` | Interceptor test Observable | Test controlled | Test teardown | Test subscription | Test subscription acceptable |

## Testing infrastructure decision

- Angular unit-test runner: `@angular/build:unit-test` using Vitest.
- Existing browser automation: none found in `package.json`, repository configuration, or an E2E directory.
- Playwright is **not yet justified as a new project dependency** in this phase: no backend/test-account/browser environment is verified, and focused Vitest route/component/guard coverage provides lower-risk regression protection.
- Reassess Playwright when a stable test backend and deterministic accounts/routes exist or when unit tests cannot verify navigation/browser behavior.

## Remaining risks

- Password reset route `queryParamMap`: lifecycle-managed with `takeUntilDestroyed(DestroyRef)`.
- Backlog combined route streams: lifecycle-managed and backlog HTTP uses `switchMap` to cancel superseded requests.
- Project settings route `paramMap`: lifecycle-managed with `takeUntilDestroyed(DestroyRef)`.
- Legacy dashboard implementation: removed as proven unreferenced legacy source and tests; routed `dashboard.component.ts` remains authoritative.
- Nested HTTP subscriptions: not all are proven leaks or dependent compositions. Independent requests remain separate; team-settings settings→permissions-dependent requests should be reviewed only for a demonstrated race/error-state requirement.
