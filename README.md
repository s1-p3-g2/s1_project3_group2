# Rate My Duck

Rate My Duck is a Spring Boot API and Expo client for submitting, viewing, rating, and commenting on ducks.

## Quick start

Prerequisites: Docker Desktop with Compose, Node.js 20+, and npm. Java and Gradle are not required for the containerized path.

```bash
cp .env.example .env
docker compose up --build
```

PowerShell:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

The first startup builds the API image, creates a local PostgreSQL database, applies `docs/db/database.sql`, and loads the sample ducks from `docs/db/sample-data.sql`. The API is available at [http://localhost:8080](http://localhost:8080).

In a second terminal:

```bash
cd app
npm ci
npm run web
```

Open [http://localhost:8081](http://localhost:8081). For the full walkthrough, troubleshooting, and stop/reset commands, see [`docs/runbook.md`](docs/runbook.md).

## What works from a fresh clone

The local API/database stack and the seeded read-only ranking endpoint work without third-party accounts. OAuth sign-in through Google or GitHub requires real credentials in `.env`; the placeholder values in `.env.example` intentionally do not enable provider login.

Useful local API checks:

```bash
curl http://localhost:8080/api/v1/ratings/rank/1
docker compose ps
docker compose logs -f api
```

## Repository guide

- [`docs/runbook.md`](docs/runbook.md): setup, run, verify, stop, reset, and troubleshooting instructions.
- [`docs/architecture.md`](docs/architecture.md): system design notes.
- [`docs/prd.md`](docs/prd.md): product requirements and intended behavior.
- [`docs/openapi.yaml`](docs/openapi.yaml): API contract.
- [`docs/db/`](docs/db/): database schema and sample data.
- [`backend/`](backend/): Spring Boot API source and tests.
- [`app/`](app/): Expo Router frontend.

## Security note

Never commit `.env` or real OAuth/JWT credentials. Use `.env.example` as the shareable template; local secrets belong only in the ignored `.env` file.
