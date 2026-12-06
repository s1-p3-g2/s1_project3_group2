# Rate My Duck runbook

This runbook is for a fresh local checkout. Commands are shown for PowerShell and bash unless a shell is called out.

## Prerequisites

- Docker Desktop with Docker Compose v2
- Node.js 20 or newer and npm
- A browser for the Expo web client
- Optional: Google and/or GitHub OAuth applications for testing sign-in

Java 21 is only needed when running the backend directly with Gradle. The recommended path uses the Dockerfile.

## First-time setup

From the repository root, create the ignored environment file:

```powershell
Copy-Item .env.example .env
```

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

For a physical device, use the computer's LAN IP instead of `localhost` in `app/src/services/ratings-api.ts`, and make sure the device and computer are on the same network. The backend CORS and OAuth redirect settings currently target Expo web at `http://localhost:8081`, so a non-localhost deployment needs matching application configuration changes.

## Test OAuth sign-in

OAuth is optional for inspecting the local stack. To enable it:

1. Create a development OAuth application with Google and/or GitHub.
2. Put the client ID and secret in `.env`.
3. Configure the provider callback URL to the callback endpoint used by Spring Security, typically `http://localhost:8080/login/oauth2/code/google` or `http://localhost:8080/login/oauth2/code/github`.
4. Restart the API with `docker compose up --build`.
5. Open `/login` in the Expo web client and select the configured provider.

The placeholder values from `.env.example` will not authenticate. Never paste real credentials into the README, runbook, or a commit.

## Run end-to-end tests

For the recommended Playwright workflow, including the seeded E2E user, static Expo web export, test-writing practices, accessibility checks, and failure debugging, see [`e2e-playwright.md`](e2e-playwright.md).

The shortest complete command from the repository root is:

```powershell
.\gradlew.bat e2e
```

This command is the local equivalent of the GitHub Actions E2E job. It starts the isolated Compose stack, waits for the database and API health checks, exports the Expo app as a static web site, serves it on port `8081`, and runs the setup project plus Chromium, Firefox, and WebKit. The E2E stack is removed when the command finishes, including after a test failure.

For a shorter rerun when the E2E services are already running, install the app dependencies and browsers once, then run Playwright directly:

```powershell
cd app
npm ci
npx playwright install chromium firefox webkit
npm run test-playwright
```

The direct command assumes the isolated E2E services are already running. Start them from the repository root with:

```powershell
docker compose -p rate-my-duck-e2e `
  -f compose.yaml -f compose.e2e.yaml up -d --build --wait
```

For fast iteration, run only one browser project, for example `npx playwright test --project=chromium`. The setup project remains a dependency of the browser projects.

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
- Playwright reports a frontend `404`: do not start the E2E server with `expo start --web`. The Playwright configuration must run `npm run e2e:web`, which exports a static site and serves `app/dist`. Remove a stale `app/dist` and retry if necessary.
- Playwright cannot obtain the E2E token: make sure the isolated E2E API is running, then check `docker compose -p rate-my-duck-e2e -f compose.yaml -f compose.e2e.yaml logs api db`. The test-only token endpoint exists only under the `e2e` Spring profile.
- OAuth fails: confirm provider credentials, callback URLs, the `.env` values, and that the API was restarted after changing them.
- A physical device cannot reach the API: replace `localhost` with the host machine's LAN IP in the frontend API client and check the firewall.
- To inspect container output, use `docker compose logs -f api` or `docker compose logs -f db`.

## Direct backend development

For contributors with Java 21 installed:

```bash
./gradlew test
```

The direct Gradle application still needs a PostgreSQL `DATABASE_URL` and the OAuth/JWT environment variables. Using Compose is the least surprising local development setup.
