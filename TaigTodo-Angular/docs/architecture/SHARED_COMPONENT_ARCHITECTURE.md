# TaigTodo Shared Component Architecture

## Scope

The shared folder contains presentational components and small interaction primitives used across features. Domain/business rules remain in feature components and core services.

## Target reuse

| Component | Responsibility | Inputs | Outputs | Intended consumers |
|---|---|---|---|---|
| `AlertMessageComponent` | In-context accessible success/error feedback | `message`, `kind` | none | Auth and routed screens |
| `LoadingSkeletonComponent` | Page/section skeleton shapes | `variant`, `label`, `viewMode` | none | Dashboard, backlog, projects, settings/detail |
| `InlineLoaderComponent` | Compact inline operation status | `label` | none | Section/button-adjacent operations |
| `EmptyStateComponent` | Consistent no-data/no-results state | `title`, `description`, `icon`, `actionLabel`, `titleId` | `action` | Projects, backlog, dashboard families |
| `ConfirmDialogComponent` | Critical confirm/cancel action | `title`, `message`, `confirmLabel`, `cancelLabel` | `confirmed`, `cancelled` | Settings/dangerous actions |
| `ToastComponent`/`ToastService` | Brief non-critical global notifications | service `current` | dismiss | Cross-feature success/status |
| `SearchFieldComponent` | Controlled search input/submit | `value`, `variant`, `placeholder`, `ariaLabel` | `valueChange`, `searchSubmitted` | Filter toolbars |
| `PaginationComponent` | Accessible previous/next pagination | `currentPage`, `totalPages` | `previous`, `next` | Dashboard and backlog |
| `IconComponent`, `BrandMarkComponent`, `Avatar`-style usage | Consistent visual primitives | component-specific | none | Application-wide |

## Components not added

- Page header, breadcrumb, status badge, action menu, and common form-control wrappers were not extracted in this phase where existing styles/markup are not yet stable enough or consumers do not share a clear contract.
  Pagination was extracted because dashboard and backlog have two genuine consumers and the same previous/next/page contract.
- Access-denied state was not created without a verified reusable route-level consumer.

## Conventions

- Standalone components use strongly typed Angular inputs/outputs.
- Shared components must not call feature services or enforce business permissions.
- Feature components own API calls, permissions, and navigation.
- Global tokens remain the source of visual foundations; avoid duplicating token values in component styles.
- Skeleton/full-page loading remains reserved for initial page waits; inline/section loading uses local operation state.
- Empty states describe actual no-data/no-results semantics and optional actions.

## Migrated consumers

- Projects: shared empty state.
- Backlog: shared empty state.
- Dashboard: shared empty state and pagination.
- Backlog: shared empty state and pagination.
- Project settings/project dashboard/team settings/dashboard already reuse shared alert, skeleton, confirm/toast/search patterns where applicable.

## Deferred

Broad style-system rewrite, global request tracker, and multi-feature action/menu extraction.
