# TaigTodo Angular Frontend Implementation Backlog

Status: evidence-based planning draft  
Baseline: Angular 21.2 application; repository at `TaigTodo-Angular/TaigTodo-Angular`

This backlog was prepared from the repository, not from the master prompt alone. It does not treat every proposed modernization theme as a proven defect. Audit documentation was not present as a dedicated report, so verified findings are separated from hypotheses requiring confirmation.

## Priority summary

| Priority | Count | Interpretation |
|---|---:|---|
| P0 - Critical | 1 | The task is the already-verified permission-visibility baseline defect. |
| P1 - High | 4 | High maintenance or regression risk with direct evidence. |
| P2 - Medium | 4 | Architecture and consistency improvements justified by repository structure. |
| P3 - Low | 3 | Cleanup and documentation improvements. |

**Priority rationale:** P0 is reserved for a workflow-blocking or authorization-visible defect. P1 items have direct evidence of maintenance or reliability risk. P2 items improve maintainability but do not have a demonstrated production blocker. P3 items are cleanup or low-risk debt.

## P0 - Critical

### TT-FE-001 - Permission visibility for project ticket creation

- **Priority rationale:** Authorization-visible controls must fail closed and must not expose actions to users lacking permission.
- **Problem identified:** The project dashboard inline create-ticket control was rendered regardless of effective permission.
- **Evidence and affected files/components:** [project-dashboard.component.html](../../src/app/pages/project-dashboard/project-dashboard.component.html) previously always rendered the inline control. [project-dashboard.component.spec.ts](../../src/app/pages/project-dashboard/project-dashboard.component.spec.ts) contains denied/error permission cases. The verified fix adds `*ngIf="canCreateTicket()"`.
- **Status:** Completed in the baseline, not reopened.
- **Expected improvement:** Inline and floating create-ticket actions are consistently permission-gated.
- **Recommended implementation:** Preserve the existing guard and fail-close behavior; do not alter authorization policy.
- **Dependencies:** Effective team permissions and `canCreateTicket()`.
- **Risk level:** Medium - authorization UX regression if permission loading or policy changes.
- **Estimated effort:** Small.
- **Acceptance criteria:** Inline/floating controls are absent for denied or unavailable effective permissions; calling `openCreateTicket()` cannot open the modal; permission-unavailable errors remain visible.
- **Required tests:** Existing project dashboard permission tests; rerun full unit suite.
- **Related AI Skill:** `frontend-spa-engineering`.

## P1 - High

### TT-FE-002 - RxJS subscription lifecycle risk

- **Status:** Completed for verified route/shared-stream candidates. Password reset, backlog, and project settings now use `takeUntilDestroyed`/component lifecycle ownership; backlog requests use `switchMap`.

- **Problem identified:** The application has 84 textual `.subscribe(` occurrences in `src/app/**/*.ts`, and repository search found no `takeUntilDestroyed`, `DestroyRef`, `unsubscribe`, `Subject<void>`, or `ngOnDestroy` lifecycle pattern in `src/app`.
- **Evidence and affected files/components:** Angular components and services across `src/app/auth`, `src/app/layouts`, and `src/app/pages`, especially route-param and long-lived state subscriptions.
- **Priority rationale:** HTTP observables commonly complete, reducing risk, but route/state subscriptions and in-flight actions can outlive components. Without lifecycle evidence, regression/cancellation behavior is not standardized.
- **Expected improvement:** Repeatable cancellation behavior and fewer stale callbacks.
- **Recommended implementation:** Audit subscriptions by lifetime. Prefer `takeUntilDestroyed()` for component-lifetime subscriptions, `AsyncPipe`/signals where it simplifies ownership, and explicit cancellation for route-param streams. Do not wrap every short HTTP request indiscriminately.
- **Dependencies:** TT-FE-001 baseline stable; Angular 21 lifecycle APIs.
- **Risk level:** Medium.
- **Estimated effort:** Large.
- **Acceptance criteria:** Each component has a documented subscription ownership rule; sampled route/state subscriptions use a lifecycle strategy; navigation/destruction tests demonstrate no stale callback; full tests/build pass.
- **Required tests:** Focused component destruction tests plus existing unit suite.
- **Related AI Skill:** `frontend-spa-engineering`.

### TT-FE-003 - Duplicate/unused legacy authentication implementations

- **Problem identified:** `src/app/auth/` contains routed standalone auth components alongside nested legacy-style `login`, `registration`, and `forgotpassword` folders/components that are not referenced by `app.routes.ts`.
- **Evidence and affected files/components:** `login.component.ts`, `register.component.ts`, `password-reset.component.ts`, and nested `auth/login`, `auth/registration`, `auth/forgotpassword` folders.
- **Priority rationale:** Duplicate auth code can diverge and create confusing maintenance/testing targets even if not routed. Routing evidence makes this more concrete than speculative architecture debt.
- **Expected improvement:** One authoritative implementation for each auth route.
- **Recommended implementation:** Confirm references and test imports; remove only files proven unused, or quarantine/archive legacy implementations with an explicit decision. Do not change auth contracts or behavior.
- **Dependencies:** Reference inventory and auth regression tests.
- **Risk level:** High - account flows and imports can be sensitive.
- **Estimated effort:** Medium.
- **Acceptance criteria:** No routed auth screen has an unreferenced duplicate implementation; dead files are removed or explicitly documented; login/register/password flows retain behavior.
- **Required tests:** Existing auth specs and focused route/component tests.
- **Related AI Skill:** `clean-code-refactoring`, `frontend-spa-engineering`.

### TT-FE-004 - Distributed loading, success, and error-state handling

- **Status:** Audit and loading-state standard completed. Project settings, backlog, and password reset verified; global loading centralization remains deferred.

- **Problem identified:** Components implement loading/error/saving state independently, with no repository-evidenced centralized async/loading policy.
- **Evidence and affected files/components:** Signals and booleans such as `loading`, `error`, `savingTicket`, and `ticketError` across routed components; shared alert/loading/toast components exist.
- **Priority rationale:** Repeated ad hoc state handling is a high regression area for buttons, overlays, stale requests, and inconsistent feedback.
- **Expected improvement:** Predictable loading and feedback behavior for common workflows.
- **Recommended implementation:** Inventory actual patterns; introduce shared primitives only where repeated and justified. Standardize feedback and in-flight control in small increments.
- **Dependencies:** TT-FE-002 before broad reactive-state refactoring.
- **Risk level:** Medium.
- **Estimated effort:** Large.
- **Acceptance criteria:** Selected representative flows have documented loading/error/success behavior; duplicate controls cannot submit concurrently; failed operations restore controls; shared feedback remains accessible.
- **Required tests:** Focused component tests for success/failure/loading; full unit suite.
- **Related AI Skill:** `frontend-spa-engineering`.

### TT-FE-005 - Unit coverage and missing E2E smoke layer

- **Status:** In progress - backlog stale-request and guard/permission unit coverage exists; browser E2E deferred pending environment.

- **Status:** In progress - focused unit/guard coverage expanded; browser E2E deferred pending a verified test environment.

- **Problem identified:** The repository contains 18 unit-test files and no repository-evidenced Playwright/Cypress or equivalent E2E setup. The 58-test baseline passes.
- **Evidence and affected files/components:** `package.json`, `angular.json`, `src/**/*.spec.ts`; no E2E directory/configuration found.
- **Priority rationale:** Critical navigation and permission flows cross components/routes and are not fully protected by unit tests.
- **Expected improvement:** Regression coverage for high-risk routes and deployment smoke behavior.
- **Recommended implementation:** Add a small E2E suite only if justified, beginning with login-to-project and permission-gated ticket workflows. Prefer existing Angular test infrastructure before adding libraries.
- **Dependencies:** Stable auth/test accounts and local backend.
- **Risk level:** Medium.
- **Estimated effort:** Medium.
- **Acceptance criteria:** Small, documented smoke suite covers at least login/navigation and permission-denied ticket creation; CI or run instructions are accurate; suite is non-flaky.
- **Required tests:** E2E smoke suite plus full unit suite/build.
- **Related AI Skill:** `qa-test-automation-strategy`.

## P2 - Medium

### TT-FE-006 - Global styling and design-token centralization

- **Problem identified:** Global styling is concentrated in a large `src/styles.css` (including Tailwind import and extensive application CSS), with [tokens.css](../../src/styles/tokens.css), shared component CSS, and component-local styles.
- **Priority rationale:** Centralization can improve consistency, but no verified production defect establishes urgency.
- **Expected improvement:** Clear ownership of global foundations, tokens, and component-local styles.
- **Recommended implementation:** Inventory style ownership and remove duplicates gradually; preserve Tailwind and existing build behavior.
- **Dependencies:** Screen/component inventory.
- **Risk level:** Medium.
- **Estimated effort:** Large.
- **Acceptance criteria:** Documented style layers and token usage; no intentional visual regressions in sampled auth/workspace pages.
- **Required tests:** Build and visual/manual responsive smoke checks.
- **Related AI Skill:** `frontend-spa-engineering`.

### TT-FE-007 - Shared alerts, dialogs, dropdowns, and overlays consistency

- **Problem identified:** Shared alert, confirm-dialog, toast, loading, search-field, and icon components exist, but usage and behavior consistency are not fully audited.
- **Priority rationale:** Shared components reduce duplication only if usage is consistent; this requires evidence-driven adoption rather than a rewrite.
- **Expected improvement:** Standardized accessible feedback and temporary UI lifecycles.
- **Recommended implementation:** Inventory usages and interaction patterns; extract/standardize only repeated patterns.
- **Dependencies:** TT-FE-004 feedback-state inventory.
- **Risk level:** Medium.
- **Estimated effort:** Medium.
- **Acceptance criteria:** Representative alert/dialog/toast/dropdown flows use consistent open/close and loading behavior; keyboard/focus behavior is documented/tested.
- **Required tests:** Shared UI component tests and representative page tests.
- **Related AI Skill:** `frontend-spa-engineering`.

### TT-FE-008 - Feature/architecture organization

- **Problem identified:** The app already has `core`, `layouts`, `pages`, `shared`, and `auth`, but auth and feature boundaries are mixed and some legacy structures exist.
- **Priority rationale:** The current structure is usable and lazy-loaded; restructuring should follow proven duplication/ownership problems, not folder-count goals.
- **Expected improvement:** Clearer feature ownership and lower coupling.
- **Recommended implementation:** Resolve TT-FE-003 and inventory cross-feature imports, then migrate only coherent feature boundaries.
- **Dependencies:** TT-FE-002 and TT-FE-003.
- **Risk level:** Medium.
- **Estimated effort:** Large.
- **Acceptance criteria:** Target feature boundaries are documented; no circular or arbitrary cross-feature imports remain in migrated areas; routes/build/tests pass.
- **Required tests:** Build, full unit suite, route smoke tests.
- **Related AI Skill:** `frontend-spa-engineering`.

### TT-FE-009 - Accessibility and responsive audit

- **Problem identified:** Global focus styling and responsive CSS exist, but no repository-evidenced automated accessibility or responsive test coverage was found.
- **Priority rationale:** Potential impact is meaningful, but no specific high-confidence violation was reproduced in this planning pass.
- **Expected improvement:** Verified keyboard, focus, reflow, and responsive behavior for key screens.
- **Recommended implementation:** Run a manual/automated audit of representative auth, project, backlog, and settings screens before prioritizing fixes.
- **Dependencies:** Stable test environment/routes.
- **Risk level:** Medium.
- **Estimated effort:** Medium.
- **Acceptance criteria:** Audit records reproducible findings; P1 accessibility blockers receive fixes/tests; representative routes are usable at documented breakpoints.
- **Required tests:** Accessibility checks and responsive smoke checks.
- **Related AI Skill:** `frontend-spa-engineering`.

## P3 - Low

### TT-FE-010 - Legacy auth cleanup

- **Problem identified:** If confirmed unused, nested legacy auth folders are low-level maintenance clutter.
- **Priority rationale:** Cleanup should follow TT-FE-003 confirmation and avoid speculative deletion.
- **Expected improvement:** Smaller, clearer auth source surface.
- **Recommended implementation:** Remove or document unused folders after reference and git-history review.
- **Dependencies:** TT-FE-003.
- **Risk level:** Medium.
- **Estimated effort:** Small.
- **Acceptance criteria:** No unexplained duplicate auth source remains; build/tests pass.
- **Required tests:** Auth unit tests/build.
- **Related AI Skill:** `clean-code-refactoring`.

### TT-FE-011 - Documentation drift cleanup

- **Problem identified:** [Frontend-Summary.md](../../Frontend-Summary.md) and workspace-level index files contain broader/older project descriptions; the nested Angular README is the clearer setup/current-feature document. No dedicated modernization audit report exists.
- **Priority rationale:** Documentation drift is real, but less urgent than functional reliability.
- **Expected improvement:** One accurate Angular source-of-truth and explicit links to planning documents.
- **Recommended implementation:** Update factual sections after implementation phases; do not duplicate runtime/configuration detail.
- **Dependencies:** Verified implementation outcomes.
- **Risk level:** Low.
- **Estimated effort:** Small.
- **Acceptance criteria:** README/setup/build/test claims match commands and observed output; stale workspace paths are corrected or clearly labeled.
- **Required tests:** Link/command spot-check; build/test commands documented accurately.
- **Related AI Skill:** `documentation-engineering`.

### TT-FE-012 - Dependency and unused-code inventory

- **Problem identified:** Angular 21.2 dependencies and legacy folders are present; no evidence-backed unused-dependency or bundle analysis was performed.
- **Priority rationale:** No demonstrated bundle or dependency blocker.
- **Expected improvement:** Evidence-based dependency and bundle cleanup.
- **Recommended implementation:** Run dependency/bundle inspection; remove or change packages only when usage and replacement evidence supports it.
- **Dependencies:** Build baseline.
- **Risk level:** Medium.
- **Estimated effort:** Medium.
- **Acceptance criteria:** Inventory records direct usage or rationale; any removal has build/test evidence.
- **Required tests:** Production build and bundle-size comparison.
- **Related AI Skill:** `frontend-spa-engineering`, `performance-profiling-scalability`.

## Missing audit information

- No dedicated audit report or modernization finding document was found.
- Backend/API compatibility was not audited for this backlog pass; `/api` and runtime configuration are preserved.
- No browser/runtime E2E evidence was collected.
- No accessibility or responsive conformance audit is recorded.
- No source-to-bundle unused dependency analysis is recorded.

## Phase 3 shared-component status

- `EmptyStateComponent` and `InlineLoaderComponent` created for verified reuse.
- `PaginationComponent` created for the two genuine dashboard/backlog consumers.
- Projects and backlog empty states migrated to `EmptyStateComponent`.
- Existing alert, loading skeleton, toast, confirm-dialog, search-field, icon, and brand components remain the shared baseline.
- Page header, breadcrumb, pagination, status badge, action menu, common form-control, and access-denied extraction remain deferred where consumers/contracts are not stable enough.
- Shared component tests: 66-test full suite passed at completion of this phase.

## Phase 4 styling status

- Styling audit documented in `docs/architecture/DESIGN_SYSTEM_AND_STYLING_ARCHITECTURE.md`.
- Spacing, radius, control, shadow, z-index, and motion foundation tokens consolidated in `src/styles/tokens.css`.
- Shared empty-state and inline-loader styles migrated to foundation tokens where appropriate.
- Broad global stylesheet decomposition and Tailwind/custom-CSS ownership changes remain deferred.

## Phase 5 stylesheet status

- Reset, typography, forms, and buttons extracted to dedicated `src/styles/` files.
- `src/styles.css` remains the application/feature stylesheet and cascade entry point.
- No feature rules or working UI were removed in this structural pass.

## Phase 6 feature-style status

- Projects feature styles migrated to `src/app/pages/projects/projects.component.css`.
- Shared `page-header`, `project-tabs`, and `settings-card` patterns remain global because of cross-feature usage.
- Dashboard, backlog, project dashboard, project settings, team settings, and auth migrations remain incremental.

## Phase 6.2 backlog status

- Backlog-owned filters, board, column, ticket, dark-theme, and responsive rules migrated to `backlog.component.css`.
- Shared page-header, project-tabs, column-count/status-dot/badge, pagination, skeleton, alert, and empty-state ownership retained.
- Full suite and production build passed at migration completion.

## Phase 6.3 project dashboard status

- Project Dashboard-owned metrics/panel/status/ticket/fab/dark/responsive rules migrated to component CSS.
- Shared page-header, project-tabs, settings-card-heading, role-badge, column-count, badges, and skeleton/alert foundations retained globally.
- Focused dashboard/shared tests, full suite, and production build passed.

## Phase 6.4 project settings status

- Project Settings-specific card/icon/stats/archive/responsive rules migrated to component CSS.
- Shared page/navigation/settings/form/dialog foundations retained globally.
- Focused settings/shared tests, full suite, and production build passed.

## Phase 6.5 Team Settings status

- Shared settings foundations retain global ownership.
- Team Settings feature styles are owned by `team-settings.component.css` and `team-settings.roles.css`.
- The legacy global Team Settings block was physically removed after its required feature styles were established in component stylesheets.
- Focused Team Settings/project-settings/shared tests and the full unit suite passed.
- Production build passes with component-style 4 kB warning budgets exceeded; no 8 kB error budget is exceeded.

## Phase 6.6 Main Dashboard status

- Main Dashboard feature layout, summary/task/list/filter/board styles are component-owned.
- Dashboard component stylesheets: `dashboard.component.css` and `dashboard.board.css`.
- Verified active global dashboard declarations were removed; shared foundations remain global/shared.
- Focused dashboard/shared regressions, full unit suite, and production build passed.
- Browser runtime visual verification remains unavailable.

## Phase 1 implementation status

- **TT-FE-001:** Completed baseline permission-visibility fix preserved.
- **TT-FE-002:** Representative lifecycle batch implemented and in verification; workspace layout `currentUser$`/router events, dashboard `currentUser$`/query params, and project dashboard route params use `takeUntilDestroyed(DestroyRef)`.
- **TT-FE-005:** Focused unit and guard coverage expanded. Playwright/Cypress was not introduced because no verified test environment or browser automation dependency exists.

### Files changed in this phase

- `src/app/layouts/workspace-layout/workspace-layout.component.ts`
- `src/app/pages/dashboard/dashboard.component.ts`
- `src/app/pages/project-dashboard/project-dashboard.component.ts`
- `src/app/pages/project-dashboard/project-dashboard.component.spec.ts`
- `src/app/core/guards/auth.guard.spec.ts`
- `docs/modernization/SUBSCRIPTION_LIFECYCLE_AUDIT.md`

### Verification

- Focused lifecycle/dashboard/permission tests: passed.
- Focused auth guard/project dashboard tests: 2 files, 8 tests passed.
- Complete unit suite: 19 files, 60 tests passed.
- Production build: passed.
- `git diff --check`: passed.

### Known risks/follow-up

- Password reset `queryParamMap`, backlog combined route streams, and project settings `paramMap` remain lifecycle candidates.
- Legacy `pages/dashboard/dashboard.ts` needs disposition under TT-FE-003 rather than speculative refactoring.
- Nested HTTP subscriptions are composition candidates, not proven leaks.
- Browser E2E remains deferred until a stable test backend, deterministic accounts/routes, and browser automation environment are available.

## First recommended implementation batch

1. **TT-FE-002 - RxJS lifecycle audit/fix** should be first after TT-FE-001 baseline preservation.
2. **TT-FE-005 - minimal regression smoke/E2E coverage** should be sequenced with TT-FE-002 so lifecycle fixes have route-level verification.
3. **TT-FE-003 - legacy auth reconciliation** follows, because confirmed duplicates may be removed safely only after auth route tests are adequate.

TT-FE-001 is completed and should be preserved, not reimplemented. The batch is intentionally not "all P0/P1": TT-FE-004 is broad and should follow a smaller lifecycle/error-state inventory, and TT-FE-008 should not start as a speculative folder migration.
