# Rate My Duck runbook

This runbook is for a fresh local checkout. Commands are shown for PowerShell and bash unless a shell is called out.

## Prerequisites

- Docker Desktop with Docker Compose v2
- Node.js 22.13.0 or newer and npm
- A browser for the Expo web client
- Optional: Google and/or GitHub OAuth applications for testing sign-in

Java 21 is only needed when running the backend directly with Gradle. The recommended path uses the Dockerfile.

## First-time setup

From the repository root, create the ignored environment file:

```powershell
Copy-Item .env.example .env
```
Create a separate `app/.env` for frontend configuration:

```dotenv
EXPO_PUBLIC_API_URL=http://localhost:8080
EXPO_PUBLIC_GITHUB_CLIENT_ID=your-github-client-id
EXPO_PUBLIC_GOOGLE_CLIENT_ID=your-google-web-client-id
```

Use the same client IDs as the backend. Client IDs are public; client secrets, JWT signing keys, and database credentials must stay in backend configuration. Keep both `.env` files uncommitted. Restart Expo after changing `app/.env`.

Note if you have problems with npm do not run npm audit fix --force
it will cause the entire library to be unusable.

The Expo development server displays options for opening the app:

The example file contains safe local database values and placeholder OAuth values. Do not replace `.env` with credentials from source control or commit it.

## Start the backend and database

```bash
docker compose up --build
```

Compose starts PostgreSQL as `db`, waits for its health check, initializes the schema, loads sample data, and then starts the Spring Boot API as `api`.

Verify the services from another terminal:

```bash
docker compose ps
curl http://localhost:8080/api/v1/ratings/rank/1
```

The API is on port `8080`. The database is exposed on port `5432` for local inspection, but the API connects to the Compose service name `db`, not `localhost`.

## Start the Expo client

Keep Compose running, open a second terminal, and run:

```bash
cd app
npm ci
npm run web
```

Open the URL printed by Expo, normally [http://localhost:8081](http://localhost:8081). Routes include `/ratings`, `/leaderboard`, and `/login`.

OAuth currently supports Expo web. Native SecureStore token storage is implemented, but Android provider sign-in and development-build configuration remain unfinished. The backend CORS and default OAuth callback settings target `http://localhost:8081`; deployment requires matching origins and registered callbacks.

## Test OAuth sign-in

To enable real provider sign-in:

1. Use the existing Google Web application client and GitHub OAuth application.
2. Put their client IDs and secrets in the root `.env`, supplied to the backend.
3. Put only the matching public client IDs in `app/.env`.
4. Register `http://localhost:8081/auth` as the callback URL in both provider consoles.
5. Restart the backend and Expo after configuration changes.
6. Confirm the backend is running on port `8080`, then open `http://localhost:8081/login`.
7. Select a provider, complete authorization in the popup, and confirm the app signs you in.

Expo generates the PKCE challenge and handles the provider callback. It sends the authorization code, original verifier, and redirect URI to `POST /auth/github` or `POST /auth/google`. The API verifies the provider identity and email, finds or creates the user, and returns its own short-lived JWT. Protected requests use `Authorization: Bearer <app JWT>`.

The old `/oauth2/authorization/{provider}`, `/login/oauth2/code/{provider}`, and `/api/auth/token` flow is no longer used.

GitHub requires a verified primary email; Google requires a verified email. An email already registered through the other provider returns `409 Conflict`, and the login screen names the provider to use. Use different verified emails to test successful login with both providers.

Sign out through Settings. This removes the app token from client storage; it does not sign out of the provider or revoke a copied JWT before expiration.

If the login buttons are disabled, check the names and location of `app/.env` and restart Expo. If login reports “Failed to fetch,” inspect the browser Network panel and confirm the backend is running.

Placeholder credentials will not authenticate. Never commit client secrets, JWT signing keys, or database credentials.
## Stop, reset, and rebuild

Stop containers while keeping the database volume:

```bash
docker compose down
```

Stop containers and delete the local database volume, causing schema and sample data to be recreated next time:

```bash
docker compose down -v
```

Rebuild after backend or Dockerfile changes:

```bash
docker compose up --build
```

The initialization SQL runs only when PostgreSQL starts with an empty data directory. Use `docker compose down -v` when you need a clean schema and seed data.

## Troubleshooting

- `env file ... .env not found`: copy `.env.example` to `.env` from the repository root.
- API exits while connecting to PostgreSQL: inspect `docker compose logs db api`; Compose should wait for the database health check, and a reset may be needed with `docker compose down -v`.
- Port `5432`, `8080`, or `8081` is busy: stop the conflicting process or change `POSTGRES_PORT` in `.env` (the API and Expo ports are currently fixed in the project configuration).
- API returns `401` or `403`: most protected routes require OAuth/JWT authentication. The public ranking endpoint is a useful smoke test.
- OAuth fails: confirm provider credentials, callback URLs, the `.env` values, and that the API was restarted after changing them.
- A physical device cannot reach the API: replace `localhost` with the host machine's LAN IP in the frontend API client and check the firewall.
- To inspect container output, use `docker compose logs -f api` or `docker compose logs -f db`.

## Direct backend development

For contributors with Java 21 installed:

```bash
./gradlew test
```

The direct Gradle application still needs a PostgreSQL `DATABASE_URL` and the OAuth/JWT environment variables. Using Compose is the least surprising local development setup.
