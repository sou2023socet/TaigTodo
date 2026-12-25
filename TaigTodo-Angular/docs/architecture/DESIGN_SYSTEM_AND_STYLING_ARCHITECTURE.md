# TaigTodo Design System and Styling Architecture

## Initial audit

The application has three primary styling layers:

- `src/styles.css`: large global application stylesheet plus Tailwind import and feature/page rules.
- `src/styles/tokens.css`: color and theme custom properties, now supplemented with layout/control foundation tokens.
- Component stylesheets: loading skeleton and toast plus legacy auth styles.

Verified findings:

- Repeated colors and numeric spacing/radius/shadow values exist in the global stylesheet.
- The global stylesheet contains feature-specific rules for dashboard, backlog, settings, team settings, dialogs, and responsive layouts.
- `tokens.css` is the only centralized theme foundation, but aliases and raw color names are mixed.
- Tailwind is installed and imported, while most application styles are custom CSS; coexistence is intentional and not yet standardized.
- Dark/light themes are applied by `document.documentElement.dataset['theme']` and persisted in `todo-theme`.
- Shared components inherit global utility/classes and tokens rather than owning all feature styling.
- No browser screenshot or responsive automation configuration is present.

## Token organization

`tokens.css` owns semantic and theme values:

- Existing semantic color aliases: `--ink`, `--muted`, `--line`, `--surface`, `--canvas`, `--brand`, `--brand-dark`, `--success`, `--danger`.
- Raw/specific color palette under `--color-*`.
- Foundation tokens: `--space-*`, `--radius-*`, `--control-height`, `--shadow-*`, `--z-*`, `--duration-*`, `--ease-standard`.

Light/dark theme overrides remain in `tokens.css`. Components should consume semantic aliases or documented `--color-*` values rather than add duplicate literals.

## Style responsibilities

- `styles.css`: reset/base rules, global application layout, legacy feature rules, shared utility patterns.
- `tokens.css`: theme palette and foundation custom properties.
- Component stylesheets: styles genuinely owned by one shared component.
- Feature-local stylesheets: only legacy/isolated feature styles; avoid duplicating global foundations.

This phase does not recommend moving the entire global stylesheet into component files.

## Theme/runtime behavior

Workspace and dashboard code read `todo-theme` from local storage and set `document.documentElement.dataset.theme`. Components consume CSS variables, so runtime theme changes remain compatible.

Do not hardcode values that have existing theme variables. Runtime/API CSS customization was not found; backend/runtime API configuration does not imply CSS customization.

## Responsive breakpoints

The repository uses custom media-query breakpoints, primarily 700px, 900px, 1050px, 1100px, and 1200px. CSS custom properties cannot safely replace media-query thresholds across supported tooling, so breakpoints remain media-query literals until a documented build-time convention is introduced.

## Shared styling conventions

- Reuse existing shared components and semantic tokens.
- Prefer `gap`, `padding`, `radius`, and shadow foundation tokens for new shared styles.
- Preserve focus-visible states.
- Keep component-specific layout selectors local to their owner.
- Avoid `!important`; existing occurrences should be reduced only when behavior is understood.
- Do not remove a style based only on text search; verify templates, dynamic classes, and runtime theme selectors.

## Migration status

Completed in this phase:

- Added foundation custom properties for spacing, radius, control height, shadows, z-index, and motion.
- Shared empty-state styles consume brand tint and spacing foundations.
- Inline loader consumes spacing foundations.

Deferred:

- Full `styles.css` decomposition.
- Broad replacement of hardcoded values.
- Tailwind/custom-CSS ownership policy rewrite.
- Automated screenshot/responsive testing.

## Phase 5 stylesheet structure

Current extracted files:

- `src/styles/tokens.css`
- `src/styles/reset.css`
- `src/styles/typography.css`
- `src/styles/forms.css`
- `src/styles/buttons.css`
- `src/styles.css` (remaining application/feature global stylesheet and imports)
- Shared/component stylesheets remain local to their owning components.

Import order in `src/styles.css`:

1. Tailwind/PostCSS-generated base
2. Tokens
3. Reset
4. Typography
5. Forms
6. Buttons
7. Loading skeleton component stylesheet
8. Remaining application/feature CSS

This order preserves custom CSS precedence over Tailwind utilities and keeps foundation layers ahead of feature rules. The same logical responsibilities should continue to precede feature rules in future decomposition.

## Tailwind and custom CSS ownership

- Tailwind utilities are appropriate for utility-driven layout and spacing in templates that already use this convention.
- Custom CSS remains appropriate for complex application layouts, feature states, theme-dependent selectors, and shared visual primitives.
- Do not create a second utility system or migrate the application wholesale.

Feature-specific rules in `src/styles.css` remain intentionally global until their templates and owning components make component-level ownership unambiguous.

## Phase 6 feature ownership inventory

Verified first migration:

- Projects: `project-grid`, project cards, project create form, project empty-state override, and project-card dark theme overrides are owned by `projects.component.html`.
- Projects styles moved to `src/app/pages/projects/projects.component.css` and attached through `styleUrl`.
- The shared `page-header` and project-tabs/navigation patterns remain global pending multi-feature extraction.
- Project settings and team settings share broader settings/page patterns, so ownership remains global until one feature family can be migrated without broad cross-feature effects.
- Dashboard/backlog feature selectors remain global in this pass.
- Shared skeleton, toast, and loading styles remain with their shared components.

## Phase 6.2 backlog migration

Backlog-owned selectors moved to `src/app/pages/backlog/backlog.component.css`:

- Backlog page header margin.
- Filter toolbar, search host, status select, drag hint, and mobile filter layout.
- Backlog board/column/drop-target/column heading.
- Backlog ticket, drag/update states, metadata/footer, and ticket-link presentation.
- Backlog dark theme overrides using `:host-context([data-theme='dark'])`.
- Backlog 800px and 540px responsive rules.

Shared selectors intentionally retained globally:

- `page-header` and `project-tabs` are shared across project screens.
- `column-count` is shared with project dashboard.
- `status-dot` and `.badge` status presentation are shared.
- Shared pagination is owned by `PaginationComponent`.
- Skeleton, alert, and empty-state components retain shared ownership.

Only the app-shell host layout remains in `styles.css` for backlog; it is application layout rather than backlog-only styling.

## Phase 6.3 project dashboard migration

Project Dashboard-owned selectors moved to `src/app/pages/project-dashboard/project-dashboard.component.css`:

- Dashboard header and header-actions layout.
- Inline/floating create-ticket action presentation.
- Metrics grid and metric cards.
- Dashboard panel/status-grid/status-card presentation.
- Ticket links and status-heading presentation.
- 800px and 540px responsive rules.
- Dark-theme overrides using `:host-context([data-theme='dark'])`.

Shared selectors intentionally retained globally:

- `page-header` and `project-tabs`.
- `settings-card-heading`, `role-badge`, `column-count`, and `column-empty` foundations.
- Shared badges/status indicators.
- Skeleton, alert, dialog, toast, and overlay foundations.
- Application shell host layout.

The remaining `:root[data-theme='dark']` global dashboard filter rule is not Project Dashboard-owned and remains for dashboard/filter surfaces.

## Phase 6.4 project settings migration

Project Settings-owned selectors moved to `src/app/pages/project-settings/project-settings.component.css`:

- Project settings card sizing and radius.
- Project icon control.
- Project setting statistics.
- Archive/destructive action layout.
- 540px responsive layout for statistics/archive actions.

Shared selectors retained globally:

- `page-header`, `project-tabs`, `settings-card`, `settings-card-heading`, `role-badge`.
- Shared `settings-form`, `settings-actions`, form fields, permission note, buttons, alert, skeleton, toast, and confirm-dialog foundations.
- Application shell layout.

Remaining settings-related global rules include shared settings foundations and team/profile settings patterns. They should not be moved until shared ownership is resolved.

## Phase 6.5 shared settings and Team Settings migration

Shared settings audit decision:

- `settings-card`, `settings-card-heading`, `role-badge`, settings forms/actions, and form foundations remain global/shared because Project Settings and Team Settings use comparable contracts.
- Team/member rows, overview cards, tabs, menus, permission editors, role/status management, and mobile add behavior are feature-owned and scoped to Team Settings.
- Team Settings has a component stylesheet, but the remaining global Team Settings block is still retained because a complete style inventory was not removed safely in this pass. This leaves duplicate declarations and is an identified migration risk, not a completion claim.
- The Team Settings component stylesheet currently passes the production error budget (warning only), with 4 kB warning and 8 kB error budgets.

## Phase 6.5 completion

- The former global Team Settings rule block was physically removed; active feature rules live in Team Settings component stylesheets.
- Shared settings foundations remain global.
- Team-specific layout, member/role/status management, menus, permissions, dark-theme, and responsive rules are owned by `team-settings.component.css` and `team-settings.roles.css`.
- Component-style budgets: Team Settings main/roles styles exceed the 4 kB warning budget but remain below the 8 kB error budget for build completion.

## Phase 6.6 Main Dashboard migration

- The routed Main Dashboard is `src/app/pages/dashboard/dashboard.component.ts`.
- Feature-owned layout/header/summary/task/list/filter styles are in `dashboard.component.css`.
- Board/filter/ticket-column/card styles are in `dashboard.board.css`.
- Shared page/header patterns, buttons, forms, badges, pagination, alerts, dialogs, toast, skeleton, and application shell remain global/shared.
- Verified active Main Dashboard declarations and responsive overrides were removed from `styles.css`.
- The legacy Team Settings global block was physically removed after component stylesheet migration; no active duplicate legacy block remains.
- Browser runtime visual verification was unavailable.

Deferred/ambiguous:

- `settings-card` is shared by project settings and potentially team settings/project dashboard; remain global.
- `project-tabs` is used across project dashboard, backlog, and project settings; remain global.
- `page-header` is application/page shared; remain global.

## Phase 6.7 authentication modularization

- Authentication-owned shell/panel/brand layout, auth form stack/grid, remember/footer presentation, and auth responsive/dark behavior are owned by `src/app/auth/auth.component.css`.
- Login, registration, password reset, and email verification attach the shared authentication feature stylesheet.
- Shared brand-mark presentation and shared buttons/forms/alerts remain global/shared foundations.

## Phase 6.8 remaining feature inventory and workspace layout

- Workspace Layout/sidebar/header/mobile navigation feature CSS is now owned by `workspace-layout.component.css`.
- Global layout/sidebar declarations remain in `styles.css` and require a separate cascade-duplication cleanup; they are not yet proven safe for removal.
- Profile Settings and Ticket Detail feature CSS is component-owned.
- Browser/runtime visual verification remains unavailable.

## Adding styles

1. Check existing semantic tokens and shared component classes.
2. Add a token only for a repeated/reusable value, not a one-off.
3. Use local component styles for genuine ownership.
4. Use global CSS for true application foundations and legacy cross-feature rules.
5. Verify light/dark theme and representative responsive widths.
