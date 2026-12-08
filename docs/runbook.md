# Rate My Duck runbook

This runbook covers production operations first. Local-development instructions
are at the end.

## Production

Production is the Render Docker service `rate-my-duck-api`, built from
[`Dockerfile`](../Dockerfile) and configured by [`render.yaml`](../render.yaml).
Its health check is `/actuator/health`.

### Deploy a release

1. Confirm the commit is merged to `main` and CI passes.
2. Create a new immutable GitHub Release tag, such as `v1.2.3`.
3. In Render, choose **Manual Deploy** for `rate-my-duck-api` and deploy that
   exact tag or commit.
4. Watch the deployment logs, then verify:

   ```bash
   curl --fail --silent --show-error \
     https://<production-api-host>/actuator/health
   ```

   Expected response: HTTP `200` and `{"status":"UP"}`. Health details are
   hidden by `management.endpoint.health.show-details=never`. Also run a
   representative read-only API request before announcing the release.

### Roll back

Deploy the previous known-good GitHub Release tag or commit through Render's
**Manual Deploy** menu. Confirm deployment logs, `/actuator/health`, and a
read-only API request. Record the failed release and rollback. If the release
changed the database schema, involve the database owner first; this project has
no automatic database migration rollback.

### Rotate secrets

Change production secrets only in Render **Environment**, then restart/redeploy
and verify health and a database-backed request.

- `JWT_SECRET`: invalidates existing JWTs; users must sign in again.
- `DATABASE_URL`: update the complete JDBC URL after rotating database access.
- `GITHUB_CLIENT_SECRET` / `GOOGLE_CLIENT_SECRET`: rotate in the provider
  console first, then update Render and test sign-in.

Never commit or log these values. If exposed, revoke them at the provider or
database first.

### Logs and request lookup

- API logs: Render service **Logs** for `rate-my-duck-api`.
- Database logs: managed PostgreSQL resource **Logs**.
- Search by UTC timestamp, method, path, status, and any Render/client request
  ID.

This application currently does not generate an `X-Request-ID` or correlation
ID in its logs. If no edge/client request ID exists, use the timestamp, method,
and path. Do not copy tokens or credentials into tickets.

### Database outage

If PostgreSQL is unavailable during startup, Spring Boot cannot start and
Render keeps the deployment unhealthy. If it fails after startup, affected
requests return a server-side 5xx; users may see a generic frontend error or
an edge 502/503. The app does not show a custom database-outage page.

Operator response:

1. Check `/actuator/health`, the Render deployment timeline, API logs, and
   database logs.
2. Look for database restarts, authentication failures, connection exhaustion,
   storage, or capacity problems.
3. Wait if the database is restarting. If the database is healthy but the API
   cannot reconnect, restart/redeploy the API once.
4. Verify health and a database-backed read-only request.
5. Preserve UTC timestamps and redacted logs. Escalate before destructive
   database actions.

## Local development only

### Setup and start

Prerequisites: Docker Desktop with Compose v2, Node.js 22.13.0+, npm, and a
browser. Java 21 is only needed for direct Gradle runs.

```bash
cp .env.example .env
docker compose up --build
```

Compose starts PostgreSQL as `db`, initializes the schema and sample data, and
starts the API as `api`. Verify locally:

```bash
docker compose ps
curl --fail http://localhost:8080/actuator/health
curl http://localhost:8080/api/v1/ratings/rank/1
```

The local health response should be `{"status":"UP"}`. The API is on port
`8080`; PostgreSQL is on port `5432`. The API connects to Compose service
`db`, not `localhost`.

### Expo client and OAuth

Create `app/.env`:

```dotenv
EXPO_PUBLIC_API_URL=http://localhost:8080
EXPO_PUBLIC_GITHUB_CLIENT_ID=your-github-client-id
EXPO_PUBLIC_GOOGLE_CLIENT_ID=your-google-web-client-id
```

Then run:

```bash
cd app
npm ci
npm run web
```

Expo normally opens `http://localhost:8081`. For OAuth, register
`http://localhost:8081/auth` with the provider, keep secrets only in the root
`.env`, and restart the API and Expo after configuration changes. The active
exchange endpoints are `POST /auth/github` and `POST /auth/google`.

### Stop, reset, and troubleshoot

```bash
docker compose down       # stop; keep local data
docker compose down -v    # reset local database and seed data
docker compose up --build # rebuild
docker compose logs -f api
docker compose logs -f db
```

- Missing `.env`: run `cp .env.example .env` from the repository root.
- API cannot connect to PostgreSQL: inspect both logs, then reset with
  `docker compose down -v` if needed.
- Busy ports: stop the conflicting process or change `POSTGRES_PORT` in `.env`.
- `401`/`403`: authenticate; the ranking endpoint is a public smoke test.
- OAuth failure: check credentials, callback URLs, and restart both services.
- Direct backend tests require Java 21, PostgreSQL, and the required
  OAuth/JWT environment variables:

  ```bash
  ./gradlew test
  ```
