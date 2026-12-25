# TaigTodo Authentication Frontend Notes

- Development API proxy: `/api` is forwarded to `http://localhost:8080`.
- Production API calls use same-origin `/api`, routed by Caddy to the backend.
- Authentication HTTP requests have a 30-second timeout.
- Login and registration submissions ignore repeated submit attempts while pending.
- Loading state is cleared on success or error; HTTP timeout also completes the RxJS request.

## Account recovery and password security

- Forgot account asks only for the email address and CAPTCHA. The response does not
  disclose whether an account exists. If it does, the email contains the username,
  workspace ID, and a single-use password-reset link.
- Password reset links open the new-password screen and expire after 30 minutes.
- Password changes from account settings require the current password and the new
  password confirmation; the backend emails a security notification after the change.
- An arithmetic CAPTCHA is loaded from the configured API base by default. Turnstile can
  replace it through `captchaEnabled` and `captchaSiteKey` runtime settings. Login,
  registration, password-reset requests, account recovery, and social registration all
  require the active CAPTCHA token; failed widget loads are shown with a retry action.

## Social sign-in and registration

- Google, GitHub, and LinkedIn buttons use the configured runtime URLs, which default to
  backend OAuth start routes. Provider credentials must be configured on the backend.
- A verified provider email signs in the existing active account associated with that
  email, regardless of workspace.
- New social identities continue to registration, where the user chooses a username,
  workspace ID, password, and CAPTCHA. The provider-verified name and email are shown
  read-only; password confirmation is checked before submission.
- The short-lived signup token is kept in application memory after the callback and
  removed from the URL fragment before the application calls the backend.

## Email links

The frontend does not hard-code email link domains. The backend uses the trusted browser
`Origin` or `Referer` when it matches a configured CORS origin, with `APP_FRONTEND_URL`
as a fallback for clients that do not send either header.

## OTP and Timer Behavior

The sign-in code step uses a single challenge value and does not start duplicate UI timers.
Components should clear pending state before navigation and destroy HTTP/RxJS subscriptions
where a component remains mounted. Countdowns, when present, must be cancelled with the
component lifecycle.
