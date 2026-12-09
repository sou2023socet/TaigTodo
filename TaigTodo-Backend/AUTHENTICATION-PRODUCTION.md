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

Authentication emails are persisted as an authentication token first, then queued for delivery
on a bounded executor with 2 core threads, 4 maximum threads, and a queue of 100 jobs.
Delivery has a maximum of 3 bounded attempts. Email delivery is not confirmed to the caller
before asynchronous delivery succeeds; the API reports that delivery was accepted.

This is an in-process queue. It is reliable within the lifetime of the backend process but is
not durable across process restarts.

## OTP and Reset Security

- Login codes expire in 10 minutes and have a 5-attempt limit.
- Verification links expire in 24 hours.
- Password reset links expire in 30 minutes.
- Login codes use BCrypt hashes; verification/reset tokens use SHA-256 hashes.
- Resend operations enforce a 60-second cooldown.
- Email addresses and account existence are not disclosed in reset/resend responses.

## Database

Hikari is limited to 10 connections by default with 2 minimum idle connections. Pool size,
connection timeout, validation timeout, idle timeout, lifetime, and keepalive are configurable
through `DB_POOL_*`, `DB_CONNECTION_TIMEOUT_MS`, `DB_VALIDATION_TIMEOUT_MS`,
`DB_IDLE_TIMEOUT_MS`, `DB_MAX_LIFETIME_MS`, and `DB_KEEPALIVE_MS`.
