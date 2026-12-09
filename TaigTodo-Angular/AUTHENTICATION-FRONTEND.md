# TaigTodo Authentication Frontend Notes

- Development API proxy: `/api` is forwarded to `http://localhost:8080`.
- Production API calls use same-origin `/api`, routed by Caddy to the backend.
- Authentication HTTP requests have a 30-second timeout.
- Login and registration submissions ignore repeated submit attempts while pending.
- Loading state is cleared on success or error; HTTP timeout also completes the RxJS request.

## OTP and Timer Behavior

The sign-in code step uses a single challenge value and does not start duplicate UI timers.
Components should clear pending state before navigation and destroy HTTP/RxJS subscriptions
where a component remains mounted. Countdowns, when present, must be cancelled with the
component lifecycle.
