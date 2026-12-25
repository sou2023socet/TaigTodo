# Authentication Token Transaction RCA

## Symptom

Backend login requests could return HTTP 500 with:

`No EntityManager with actual transaction available for current thread - cannot reliably process 'remove' call`

The backend could stop accepting login requests after the failure.

## Evidence

- Runtime log stacktrace pointed to JPA `EntityManager.remove` in `JpaAuthTokenConsumer.consume`.
- `AuthEmailWorkflowService.startLogin` deleted existing login-code tokens with a derived repository delete.
- `JpaAuthTokenConsumer.consume` itself had `@Transactional`, but the surrounding auth workflow had repository mutations outside a Spring transaction.
- Derived deletes and JPA token removal can require an active transaction in relational persistence.

## Root cause

Auth email workflow operations performed JPA repository delete/save/remove operations without a transaction boundary on the workflow service.

## Fix

Added `@Transactional` to `AuthEmailWorkflowService`, covering start-login, complete-login, verification, recovery, and password-reset operations that mutate auth tokens or users.

## Verification

- Targeted authentication tests: 8 passed.
- Full backend test suite: 52 passed.
- Live PostgreSQL login start and login-code verify API calls returned HTTP 200.
- The login-code challenge was consumed successfully and a JWT was returned.

## Prevention

- Treat repository methods that delete entities or use derived delete queries as transaction-sensitive.
- Prefer explicit service transaction boundaries for multi-step auth workflows.
- Retain integration tests that exercise relational auth-token removal.
