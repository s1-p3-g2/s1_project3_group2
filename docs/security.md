# Security threat model

This document records the five required threats and links each threat to the
implementation or test that provides evidence. It also identifies gaps that
should be closed before treating the deployed application as security-complete.

## 1. Cross-user access / IDOR

### Current mitigation

The authenticated application user is derived from the JWT subject rather than
from a user ID supplied by the client. The `/me` rating operations therefore
query, create, update, and delete ratings for the signed-in user only:

- [UserService.requireUser](../backend/src/main/java/org/example/backend/users/UserService.java#L274-L296)
- [RatingService.getMyRating](../backend/src/main/java/org/example/backend/rating/RatingService.java#L215-L221)
- [RatingService.changeMyRating and deleteMyRating](../backend/src/main/java/org/example/backend/rating/RatingService.java#L247-L277)
- [SecurityConfig protected `/api/v1/ratings/me/**` routes](../backend/src/main/java/org/example/backend/SecurityConfig.java#L61-L69)

Administrator-only routes that accept another user's ID are protected by a
database-backed administrator check:

- [UserService.requireAdmin](../backend/src/main/java/org/example/backend/users/UserService.java#L119-L125)
- [RatingService administrator checks](../backend/src/main/java/org/example/backend/rating/RatingService.java#L62-L139)

### Evidence and remaining gap

Authentication and administrator authorization are tested in:

- [SecurityConfigTest](../backend/src/test/java/org/example/backend/SecurityConfigTest.java)
- [UserServiceTest](../backend/src/test/java/org/example/backend/users/UserServiceTest.java#L203-L314)


Rest assured ownership is tested in:

- [RatingRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/RatingRestAssuredTest.java)
- [CommentRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/CommentRestAssuredTest.java)
- [DuckRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/DuckRestAssuredTest.java)
- [UserRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/UserRestAssuredTest.java)

The Testcontainers-backed REST Assured suite also covers the required response
classes across the vertical slices: successful reads/creates/updates/deletes
(`200`, `201`, `204`), malformed requests (`400`), missing authentication
(`401`), forbidden administrator or ownership actions (`403`), and missing
resources (`404`):

- [User status and administrator tests](../backend/src/test/java/org/example/backend/restAssured/UserRestAssuredTest.java)
- [Duck status tests](../backend/src/test/java/org/example/backend/restAssured/DuckRestAssuredTest.java)
- [Rating status and ownership tests](../backend/src/test/java/org/example/backend/restAssured/RatingRestAssuredTest.java)
- [Comment status and ownership tests](../backend/src/test/java/org/example/backend/restAssured/CommentRestAssuredTest.java)

The comment ownership test currently exposes an implementation gap: the
comments service does not yet authorize the comment owner before update or
delete. It is intentionally retained as a regression test and should be made
passing by deriving the caller from the verified JWT and rejecting non-owners.

## 2. Token theft or replay

### Current mitigation

The API is configured as a stateless JWT resource server. It does not create a
session, accepts bearer authentication, and validates the JWT signature,
issuer, audience, and expiration:

- [SecurityConfig stateless resource-server configuration](../backend/src/main/java/org/example/backend/SecurityConfig.java#L41-L47)
- [JwtTokenService token lifetime and signing](../backend/src/main/java/org/example/backend/auth/JwtTokenService.java#L49-L83)
- [JwtTokenService validation rules](../backend/src/main/java/org/example/backend/auth/JwtTokenService.java#L91-L108)
- [JWT settings](../backend/src/main/resources/application.properties#L24-L27)

The configured lifetime is 15 minutes. Tests cover a different signing key,
wrong issuer, wrong audience, expired tokens, and tokens without expiration:

- [JwtTokenServiceTest](../backend/src/test/java/org/example/backend/auth/JwtTokenServiceTest.java#L49-L86)
- [SecurityConfigTest bearer and session tests](../backend/src/test/java/org/example/backend/SecurityConfigTest.java#L84-L157)

### Remaining limitation

A copied, valid JWT can still be replayed until it expires. The API has no
server-side token revocation, refresh-token rotation, or device/session
revocation mechanism. Logout clears the client token, but does not invalidate a
copied token on the server.

### What to do next

- Keep the short lifetime and require HTTPS in every deployed environment.
- Confirm the web client uses an appropriately protected token store and that
  native builds use SecureStore rather than AsyncStorage or plain files.
- If immediate revocation is required, add a token identifier (`jti`) and a
  server-side revocation store, or implement short-lived access tokens with
  rotating refresh tokens and revocation on logout or account changes.
- Add tests for logout and revocation behavior if that mechanism is introduced.

## 3. Secret leakage

### Current mitigation

Secrets are injected through environment variables. The local `.env` file is
ignored, while `.env.example` contains placeholders for setup. Production
Render configuration marks database, JWT, and OAuth secrets as externally
managed values:

- [.gitignore environment rules](../.gitignore#L170-L175)
- [.env.example](../.env.example)
- [Spring environment-based secret configuration](../backend/src/main/resources/application.properties#L14-L27)
- [Render secret environment variables](../render.yaml#L17-L36)

CI runs Gitleaks on pushes and pull requests, and CI generates ephemeral JWT
secrets for tests instead of using a production key:

- [Gitleaks workflow](../.github/workflows/ci.yml#L11-L31)
- [Ephemeral CI JWT secret](../.github/workflows/ci.yml#L108-L117)

### Remaining work / verification

This control is implemented, but repository administrators should also verify
that GitHub secret-scanning push protection is enabled for the public
repository and that any historical credential finding has been revoked, not
merely deleted from the current tree.

### What to do next

- Keep real `.env`, OAuth client secrets, database URLs, and JWT keys out of
  commits, Dockerfiles, images, logs, screenshots, and client `EXPO_PUBLIC_*`
  variables.
- If a secret is exposed, revoke or rotate it immediately, remove it from the
  repository history, and rerun Gitleaks.
- Add a documented secret-rotation procedure to `docs/runbook.md`.

## 4. Vulnerable dependencies

### Current mitigation

Dependabot is configured to check the frontend npm dependencies, Gradle
dependencies, and GitHub Actions weekly. Each ecosystem is capped at two open
pull requests:

- [Dependabot npm configuration](../.github/dependabot.yml#L7-L11)
- [Dependabot Gradle configuration](../.github/dependabot.yml#L12-L16)
- [Dependabot GitHub Actions configuration](../.github/dependabot.yml#L17-L21)

### Remaining work

The repository configuration alone does not prove that at least one update has
been reviewed and merged, or that vulnerable transitive dependencies are
currently absent. CI runs the Gradle checks, but no dependency vulnerability
scan is visible in the listed workflow.

### What to do next

1. Enable Dependabot alerts and security updates in repository settings.
2. Open and review at least one Dependabot pull request for npm, Gradle, or
   GitHub Actions.
3. Merge safe updates and record the PR link in the issue or release notes.
4. For urgent advisories, update or override the affected dependency manually,
   then run the complete test suite and Playwright tests.
5. Consider adding an explicit dependency audit step appropriate to the build
   tools, and make it a required CI check where practical.

## 5. Destructive admin actions

### Current mitigation

Administrative operations require both a valid application user and the
current database record to have administrator status. The check is performed
on every call, so removing the database flag revokes access even if the JWT is
otherwise still valid:

- [UserService.requireAdmin](../backend/src/main/java/org/example/backend/users/UserService.java#L119-L125)
- [Admin status changes](../backend/src/main/java/org/example/backend/users/UserService.java#L227-L239)
- [User listing authorization](../backend/src/main/java/org/example/backend/users/UserService.java#L249-L263)
- [Administrator rating operations](../backend/src/main/java/org/example/backend/rating/RatingService.java#L62-L203)

Tests cover anonymous callers, regular users, self-promotion attempts, missing
targets, promotion, demotion, and invalid target email state:

- [UserServiceTest administrator authorization](../backend/src/test/java/org/example/backend/users/UserServiceTest.java#L203-L314)
- [UserControllerTest HTTP authorization responses](../backend/src/test/java/org/example/backend/users/UserControllerTest.java#L101-L143)

REST Assured/Testcontainers coverage has also been added for comments and
ducks:

- [CommentRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/CommentRestAssuredTest.java)
- [DuckRestAssuredTest](../backend/src/test/java/org/example/backend/restAssured/DuckRestAssuredTest.java)
- [UserRestAssuredTest administrator status coverage](../backend/src/test/java/org/example/backend/restAssured/UserRestAssuredTest.java)

### Remaining gap

The authorization tests cover the service and user-admin controller, but the
rating integration tests execute with filters disabled and do not demonstrate
that an ordinary authenticated user is denied destructive moderation routes.
There is also no documented audit trail or confirmation/recovery process for
high-impact administrative changes.

### What to do next

- Add end-to-end authorization tests for every destructive admin route using a
  non-admin JWT and an admin JWT; assert `403` for the former.
- Keep the authorization decision on the server and derive the caller from the
  verified JWT; never trust an `isAdmin` value supplied by the client.
- Add audit logging for role changes and destructive moderation actions,
  including actor, target, action, timestamp, request ID, and outcome.
- Decide whether role changes and bulk deletes need confirmation, soft-delete,
  or a recovery window. Document that decision in the runbook.

## Deployment review

The Render service is configured with externally supplied production secrets and
the `prod` profile in [render.yaml](../render.yaml#L17-L36). The deployed
configuration should be checked manually after every release:

- Verify the live API uses a production JWT secret and never the example value.
- Verify the E2E profile and `/test/token` endpoint are not active in production.
- Set `APP_ALLOWED_ORIGINS` to the real deployed frontend origin. Without it,
  [SecurityConfig](../backend/src/main/java/org/example/backend/SecurityConfig.java#L79-L90)
  falls back to `http://localhost:8081`, which is unsuitable for the deployed
  web client.
- Verify HTTPS, OAuth redirect URIs, health checks, and secret rotation using
  the procedures in `docs/runbook.md`.

## Overall status

The application has meaningful controls for JWT validation, environment-based
secrets, dependency update automation, and administrator authorization. The
issue is not complete until this document is kept current, explicit ownership
tests are added, non-admin destructive-action tests exercise the real security
filters, deployment settings are verified, and the remaining operational
checks are recorded.
