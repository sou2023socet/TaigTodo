# TaigTodo Authentication Production Notes

## URL Configuration

- Development frontend URL: `http://localhost:4200`
- Production frontend URL: set `APP_FRONTEND_URL` to the public HTTPS origin.
- Frontend API calls use same-origin `/api`.
- Production startup validation is enabled by setting `TAIGTODO_VALIDATE_PRODUCTION_CONFIG=true`.
- CORS allows the configured `APP_FRONTEND_URL` origin and local development origins.

The backend fails startup in production validation mode when `APP_FRONTEND_URL`, `DB_URL`,
`JWT_SECRET`, SMTP host/user/password, or sender configuration is missing. A localhost
frontend URL is rejected in production validation mode.

## Email Delivery

Authentication emails are sent synchronously and retried up to 3 times. The API reports success
only after the configured SMTP server accepts the message; SMTP acceptance does not guarantee
delivery to the recipient's inbox. SMTP failures are logged and returned to the caller instead of
being silently reported as successful. If registration creates an account but email delivery
fails, the user can request verification again.

Authentication messages use responsive HTML with a plain-text alternative. Verification,
password-reset, and account-recovery links use the trusted frontend `Origin` or `Referer`
when it matches a configured CORS origin. Requests without either header use
`APP_FRONTEND_URL`; requests with an untrusted origin are rejected. Configure the CORS
allowlist and `APP_FRONTEND_URL` together.

## OTP and Reset Security

- Login codes expire in 10 minutes and have a 5-attempt limit.
- Verification links expire in 24 hours.
- Password reset links expire in 30 minutes.
- Login codes use BCrypt hashes; verification/reset tokens use SHA-256 hashes.
- Resend operations enforce a 60-second cooldown.
- Email addresses and account existence are not disclosed in reset/resend responses.
- Forgot-account requests accept email and CAPTCHA only. When a verified active account
  matches, the email includes its username, workspace ID, and a one-time password-reset
  link. If no account matches, the email instead offers a dynamic link to the registration
  screen; no account is created automatically. Registration invitations have a 60-second
  per-address cooldown. The API response remains generic.
- Authenticated password changes require the current password and send a security notice
  to the account email after the update.

## CAPTCHA and Social Provider Configuration

- When `TAIGTODO_CAPTCHA_SECRET` is empty, the backend issues short-lived, single-use
  arithmetic challenges through `/api/auth/captcha`; the login, registration,
  password-reset, and account-recovery screens render this fallback automatically.
- Keep `TAIGTODO_CAPTCHA_SECRET` in the selected backend profile's `.env.<profile>` file
  or secret store (for example, `.env.dev` for local development). Leave it empty to use
  the local arithmetic challenge.
- To use Cloudflare Turnstile instead, set `TAIGTODO_CAPTCHA_SECRET` in that backend
  profile and set the public `captchaSiteKey` plus `captchaEnabled: true` in the frontend
  runtime config. Never put the secret in frontend config.
- Frontend runtime config points Google, GitHub, and LinkedIn buttons to the backend
  `/api/auth/oauth/{provider}/start` routes by default. Configure the matching client ID
  and secret environment variables listed in `.env.example`.
- Register these exact callback URLs with each provider:
  `${APP_OAUTH_REDIRECT_BASE}/google/callback`,
  `${APP_OAUTH_REDIRECT_BASE}/github/callback`, and
  `${APP_OAUTH_REDIRECT_BASE}/linkedin/callback`.
- OAuth requires a verified provider email. It signs in the existing active account
  associated with that email, regardless of workspace. New identities continue through
  the registration form to choose a username, workspace ID, and password, and must
  complete CAPTCHA before the account is created.
- Pending social registrations are held in memory for 10 minutes. They are single-instance
  and are lost when the backend restarts; use a shared persistent store before deploying
  multiple backend instances or requiring restart-resilient signup.
- OAuth state is one-time and bound to a short-lived, HttpOnly, SameSite=Lax cookie.
  Set `OAUTH_STATE_COOKIE_SECURE=true` when the public backend uses HTTPS, including
  when TLS terminates at a reverse proxy.
- Account email addresses are globally unique; an email already attached to a different
  workspace cannot be registered a second time.
- Never place OAuth client secrets in frontend runtime config or source control.

## Database

Hikari is limited to 10 connections by default with 2 minimum idle connections. Pool size,
connection timeout, validation timeout, idle timeout, lifetime, and keepalive are configurable
through `DB_POOL_*`, `DB_CONNECTION_TIMEOUT_MS`, `DB_VALIDATION_TIMEOUT_MS`,
`DB_IDLE_TIMEOUT_MS`, `DB_MAX_LIFETIME_MS`, and `DB_KEEPALIVE_MS`.
