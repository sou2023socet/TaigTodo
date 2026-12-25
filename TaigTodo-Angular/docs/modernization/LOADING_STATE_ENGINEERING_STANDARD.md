# TaigTodo Loading-State Engineering Standard

Use local operation-specific state by default. Add shared coordination only when multiple components genuinely need the same keyed global request state.

## State names

- `idle`: no operation started; not necessarily "loading".
- `loading`: initial or route-driven operation in progress.
- `refreshing`: background refresh while existing data remains visible.
- `submitting`: a form or button operation is in progress.
- `success`: operation completed; use only if a component needs persistent success state.
- `error`: operation failed and user-facing feedback is available.
- `cancelled`: operation superseded or destroyed, where callers need explicit state.

Signals or booleans may implement these states. Prefer separate signals for independent operations rather than clearing a shared boolean from concurrent requests.

## Observable and signal usage

- Use signals for synchronous UI state and template bindings.
- Use RxJS route streams, `switchMap`, and `takeUntilDestroyed` for route-driven requests.
- HTTP requests normally complete and do not require lifecycle operators solely for HttpClient completion.
- Long-lived `BehaviorSubject`, router, and event subscriptions require teardown.
- Do not add arbitrary `setTimeout` calls to waiting/loading behavior.

## Loading lifecycle

1. Set the operation state before the request.
2. Guard duplicate submissions.
3. Keep existing data visible for appropriate refresh operations.
4. Restore the operation state on success and error.
5. Cancel superseded route requests with `switchMap`.
6. Component destruction must not emit stale UI updates.

## Concurrent operations

Use independent operation flags or keyed operation counts. One request must not set a second request's shared loader to false.

Examples:

- Initial page load: `loading`.
- Projects selector: `projectsLoading`.
- Member assignments: `projectAssignmentsLoading`.
- Save: `saving`.
- Archive: `archiving`.

## Cancellation and timeout

- Cancel superseded route/request streams with RxJS composition.
- Cancel component-lifetime subscriptions with `takeUntilDestroyed`.
- Timeouts should be defined by API/platform policy, not arbitrary rendering delays.
- Cancelled actions should restore loading/submitting state without presenting a false failure.

## Error handling

- Use a user-facing error utility/message.
- Preserve or clear page data according to operation semantics.
- Route-load failures should show an error and remove stale/loading overlays.
- Operation failures should restore controls.
- Success/failure feedback should use existing alert/toast components unless critical acknowledgement is required.

## Testing expectations

For each changed async flow test:

- normal success;
- failure and state restoration;
- repeated/duplicate action prevention;
- overlapping requests where applicable;
- stale-response prevention;
- component cleanup for long-lived streams.

## Notification and overlay convention

- Toast: brief non-critical success or recoverable status; existing service replaces duplicate active toast and supports manual dismissal.
- Alert: persistent in-context error or status.
- Confirm dialog: critical/destructive acknowledgement; backdrop and Escape cancel.
- Modal: backdrop click and Escape behavior must be deliberate and components must prevent accidental closure while destructive/submitting operations are in progress.
