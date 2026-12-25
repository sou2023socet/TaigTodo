# TaigTodo Continuous Modernization Remaining-Audit

This is an evidence audit, not a completion claim.

## Phase 6.8 - remaining feature ownership

Remaining routed/pages: profile settings and ticket detail have component stylesheets; workspace layout/sidebar/navigation has a component stylesheet. Authentication components share `auth.component.css`.

Global `styles.css` still contains layout/sidebar declarations and should not be blindly removed until cascade/runtime verification. Feature migrations are partial, not repository-wide complete.

## Phase 7 - global stylesheet cleanup

Global stylesheet responsibility remains mixed. It is substantially reduced but still contains application shell, sidebar, shared overlays/utilities, and feature remnants. Completion requires selector-consumer and cascade verification not available from source alone.

## Phase 8 - shared components

Existing shared components include alerts, skeleton, empty state, inline loader, toast, confirm dialog, search field, pagination, icon, and brand mark. No evidence supports broad additional extraction.

## Phase 9 - responsive

Source contains 800px/540px/360px and 700px responsive rules plus component-level breakpoints. Browser-width/runtime verification remains pending.

## Phase 10 - dark theme

Theme is applied through `todo-theme` in local storage and `document.documentElement.dataset.theme`. Both global `:root[data-theme='dark']` and component `:host-context` overrides exist. Runtime parity needs browser verification.

## Phase 11 - accessibility

Source review found confirm-dialog Escape/backdrop behavior and toast roles. Accessibility risks include: modal focus trapping is not established as a repository-wide pattern, overlays may lack focus restoration, icons/labels require component-by-component review, and no automated WCAG/browser audit is installed.

Partial regression evidence: shared confirm-dialog backdrop and Escape cancellation plus explicit confirmation are covered by shared UI tests. Focus trapping and focus restoration remain unverified.

## Latest runtime evidence

- Backend `/api/auth/login` and `/api/auth/login/verify` both returned HTTP 200 in live PostgreSQL runtime.
- Browser simulated owner/member login, project/ticket/comment/profile/team operations, dark-theme switch, mobile navigation, and protected-route logout.
- Browser checks confirmed no horizontal overflow for tested auth/mobile routes.

## Phase 12 - async reliability

Lifecycle and backlog/project-settings improvements are represented in prior code/docs. The 84-subscribe inventory and remaining lifecycle candidates should be treated as prior evidence, not re-audited in this pass.

## Phase 13 - performance

Lazy routes are used. Build output should be checked for bundle/style budgets. No browser trace or bundle analysis beyond Angular build output was performed. Existing component style warnings should not be treated as runtime performance defects.

## Phase 14 - forms/interactions

Shared forms/buttons exist in global foundations, but product-wide consistency and validation behavior require route-by-route browser/source verification. No broad rewrite is justified without reproduced defects.

## Phase 15 - routing/permissions

Routes and `AuthGuard` exist; permission visibility tests include project dashboard and team settings. Browser route-refresh coverage is not available.

## Phase 16 - testing

21 test files / 67 tests in the latest run. Profile/Ticket focused specs are not repository-evidenced. No Playwright/Cypress is configured.

## Phase 17 - browser visual

No browser automation/screenshot package or configured tool was found. Runtime visual verification is pending.

Runtime browser check performed: login and registration opened successfully at 390px/375px widths with no horizontal overflow (`scrollWidth === clientWidth`). Registration requires vertical scrolling; no runtime desktop visual check or authenticated-route check was completed.

## Phase 18 - production/deployment

Production build passes. API/deployment configuration was not changed. Live deployment smoke tests require an authorized environment and backend.

## Phase 19 - documentation

Modernization docs exist and this checkpoint plus audit update status. Final completion claims remain blocked by browser/runtime audits.

## Phase 20 - final audit

Not complete: browser visual, accessibility, responsive runtime, and live deployment evidence are unavailable.
