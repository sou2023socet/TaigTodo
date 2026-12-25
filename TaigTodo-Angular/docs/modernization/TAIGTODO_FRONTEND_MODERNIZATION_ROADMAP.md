# TaigTodo Frontend Modernization Roadmap

Status: evidence-based planning draft  
Backlog: [TAIGTODO_FRONTEND_IMPLEMENTATION_BACKLOG.md](./TAIGTODO_FRONTEND_IMPLEMENTATION_BACKLOG.md)

This roadmap modifies neither backend contracts nor source behavior. `/api` routing, runtime configuration, Angular 21.2, authentication, guards, JWT handling, and production configuration remain unchanged unless a verified compatibility requirement is proven.

## Phase 1 - Critical reliability and functional defects

- **Objective:** Preserve the verified permission fix and close only demonstrated critical defects.
- **Backlog task IDs:** TT-FE-001.
- **Affected areas:** Project dashboard create-ticket actions.
- **Dependencies:** Existing team permission API and dashboard tests.
- **Implementation sequence:** Preserve `*ngIf="canCreateTicket()"`; run targeted and full tests; do not broaden permission policy.
- **Testing requirements:** Project dashboard permission cases; full unit suite; production build.
- **Completion criteria:** Baseline fix remains in Git diff and 58 tests/build pass.
- **Gate:** No P0 evidence may be assumed; any additional P0 requires reproduction and affected workflow/test evidence.

## Phase 2 - Loading, asynchronous behavior, and RxJS improvements

**Phase 2 status:** Verified lifecycle candidates implemented; backlog race corrected and documented. Remaining nested HTTP cases are dispositioned in `SUBSCRIPTION_LIFECYCLE_AUDIT.md`; no global loading system has been introduced.

Phase 2 additions: project settings route loads now use `switchMap`; password reset duplicate submission/loading restoration has focused coverage; the loading-state engineering standard and notification/overlay findings are documented.

- **Objective:** Establish subscription ownership and predictability for representative workflows.
- **Backlog task IDs:** TT-FE-002, TT-FE-004.
- **Affected areas:** Route params, component subscriptions, HTTP flows, loading/error/saving state.
- **Dependencies:** Baseline build/tests; TT-FE-004 follows a subscription inventory.
- **Implementation sequence:** 1) inventory subscribe lifetimes and stale callbacks, 2) apply lifecycle strategy to representative routes, 3) test navigation/destruction, 4) standardize repeated loading/error primitives.
- **Testing requirements:** Component destruction/lifecycle tests, success/failure/loading tests, full unit suite/build.
- **Completion criteria:** Documented ownership policy; sampled route/state subscriptions use lifecycle-safe patterns; no stale callback reproductions; in-flight controls restore after success/failure.
- **Gate:** Do not refactor every HTTP call as a separate rewrite.

## Phase 3 - Common templates and reusable component centralization

- **Objective:** Remove confirmed duplication and standardize only demonstrated repeated UI patterns.
- **Backlog task IDs:** TT-FE-003, TT-FE-007, TT-FE-010.
- **Affected areas:** Auth, shared alert/dialog/toast/loading/search/icon components.
- **Dependencies:** TT-FE-002 where lifecycle affects shared feedback; auth route regression coverage.
- **Implementation sequence:** Confirm legacy auth references; reconcile or remove proven duplicates; inventory shared component usages; standardize only repeated behavior.
- **Testing requirements:** Auth route/component tests, shared UI tests, representative page tests/build.
- **Completion criteria:** No unexplained duplicate routed auth implementation; documented shared feedback ownership; no auth behavior regression.
- **Gate:** Avoid deletion of auth code until route and import references are verified.

## Phase 4 - Global styling and design-system improvements

- **Objective:** Clarify style ownership and centralize justified foundations/tokens.
- **Backlog task IDs:** TT-FE-006.
- **Affected areas:** `src/styles.css`, `src/styles/tokens.css`, shared/component styles.
- **Dependencies:** Representative screen inventory and TT-FE-007 pattern inventory.
- **Implementation sequence:** Inventory style layers and duplicates; centralize tokens/foundations; migrate one representative screen/component family; expand only where repeatable.
- **Testing requirements:** Production build and visual/responsive smoke checks.
- **Completion criteria:** Documented style layers/token rules; no intentional visual regression in representative auth/workspace pages.
- **Gate:** Preserve Tailwind and existing production styling unless a verified replacement is required.

## Phase 5 - Feature-based architecture and gradual migration

- **Objective:** Improve boundaries only after duplication and lifecycle findings justify changes.
- **Backlog task IDs:** TT-FE-008.
- **Affected areas:** Auth and routed feature folders, cross-feature imports.
- **Dependencies:** TT-FE-002, TT-FE-003, TT-FE-007.
- **Implementation sequence:** Record target boundaries and import graph; migrate one coherent feature slice; validate routes/build/tests; repeat only if demonstrated.
- **Testing requirements:** Route smoke tests, unit suite, production build.
- **Completion criteria:** Migrated slices have clear ownership and no circular/arbitrary imports; behavior/routes remain stable.
- **Gate:** No speculative bulk folder migration.

## Phase 6 - Performance, accessibility, and responsive improvements

- **Objective:** Produce evidence-backed performance/accessibility/responsive improvements.
- **Backlog task IDs:** TT-FE-009, TT-FE-012.
- **Affected areas:** Representative routes, bundles, dependencies, keyboard/focus/reflow behavior.
- **Dependencies:** A stable local/runtime environment and baseline bundle.
- **Implementation sequence:** Audit representative routes and bundle/dependencies; record reproducible findings; prioritize blockers; make focused changes.
- **Testing requirements:** Responsive/manual checks, accessibility checks, production build/bundle comparison.
- **Completion criteria:** Findings have reproducible evidence and remediation status; dependency/bundle changes have build/test evidence.
- **Gate:** No dependency removal or optimization based only on package presence.

## Phase 7 - Regression testing, documentation, and final verification

- **Objective:** Establish regression gates and accurate handover documentation.
- **Backlog task IDs:** TT-FE-005, TT-FE-011.
- **Affected areas:** Test tooling, README/docs, modernization records.
- **Dependencies:** Prior phases and stable application/test environment.
- **Implementation sequence:** Add the smallest justified E2E smoke suite; validate run instructions; update accurate setup/features docs; record roadmap status.
- **Testing requirements:** Unit suite, production build, documented smoke suite, link/command spot checks.
- **Completion criteria:** High-risk permission/navigation flows have regression coverage; setup/build/test commands match the repository; backlog and roadmap status are current.
- **Gate:** Do not claim CI acceptance unless the actual run environment is configured and verified.

## Recommended first implementation batch

The first batch should be small and evidence-led:

1. **TT-FE-002:** inventory RxJS subscription lifetimes and apply a lifecycle policy to a representative route/state subscription.
2. **TT-FE-005:** add or document the smallest justified route-level regression smoke for permission-gated ticket creation and core navigation.

TT-FE-003 should follow once auth route coverage is adequate. TT-FE-004 should start as an inventory/standardization task, not a broad global loading rewrite. TT-FE-008 should remain behind proven duplication and ownership findings.

## Cross-phase AI Skills mapping

- `frontend-spa-engineering`: Angular architecture, routes, RxJS, UI reliability.
- `qa-test-automation-strategy`: test strategy and regression coverage.
- `clean-code-refactoring`: confirmed duplicate/dead-code cleanup.
- `documentation-engineering`: factual docs and drift cleanup.
- `sdlc-planning-governance`: roadmap, gates, traceability.
- `project-discovery-audit`: future evidence refresh.

## Global constraints

- Preserve `/api` routing and runtime API configuration.
- Do not modify the Spring Boot backend without a proven compatibility issue.
- Do not change authentication/JWT/guards/roles/permissions except where a verified requirement is reproduced.
- Do not introduce Angular Material or unnecessary libraries.
- Preserve Angular 21.2 and production configuration.
- Do not overwrite unrelated changes or perform destructive Git operations.
- Do not commit or push.

## Phase 3 status

- Shared component architecture documented.
- Empty-state and inline-loader components added and tested.
- Projects and backlog consumers migrated incrementally.
- No broad styling rewrite or global component replacement performed.
- Shared pagination extracted and migrated into dashboard/backlog.

## Phase 4 styling status

- Initial styling audit and design-system architecture documented.
- Foundation tokens consolidated; shared empty-state and inline-loader migrated to foundation values.
- Full stylesheet decomposition and broad visual cleanup remain deferred.

## Phase 5 stylesheet status

- Reset, typography, forms, and buttons extracted into meaningful `src/styles/*.css` responsibilities.
- `src/styles.css` now serves as the remaining application/feature stylesheet and import entry point.
- Feature-specific global rules remain in place until ownership is unambiguous.

## Phase 6 feature ownership status

- Projects was migrated first based on clear template ownership and low cross-feature ambiguity.
- Projects component styles now live with `projects.component.ts/html/css`.
- Shared page-header/project-tabs/settings-card patterns remain global pending stable multi-feature ownership.
- Dashboard/backlog/project-dashboard/project-settings/team-settings/auth migrations remain incremental follow-up.

## Phase 6.2 backlog status

- Backlog feature selectors migrated to component CSS.
- Shared page/project navigation, pagination, badges, skeleton, alert, and empty-state styles retained globally/shared.
- Backlog, shared UI, full suite, and production build verification passed.

## Phase 6.3 project dashboard status

- Project Dashboard feature styles migrated to component CSS.
- Shared project navigation and presentational foundations retained globally.
- Dashboard/shared UI/full suite/build verification passed.

## Phase 6.4 project settings status

- Project Settings feature styles migrated to component CSS.
- Shared settings/navigation/dialog foundations retained globally.
- Project-settings/shared UI/full suite/build verification passed.

## Phase 6.5 Team Settings status

- Shared settings patterns remain global.
- Team Settings feature styles are component-owned in two stylesheets.
- Legacy global Team Settings rules are inactive.
- Unit suite passes; production build passes with component-style warning-budget exceedances and no error-budget exceedances.

## Phase 6.6 Main Dashboard status

- Main Dashboard feature CSS migrated to component stylesheets.
- Active duplicate global dashboard declarations removed.
- Team legacy global block physically removed.
- Unit suite/build/diff checks available; runtime browser visual verification unavailable.
- Tailwind/custom CSS ownership documented.
- Shared pagination extracted and migrated into dashboard/backlog after identifying two genuine consumers.
