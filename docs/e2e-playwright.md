# End-to-end testing with Playwright

The Playwright suite tests the web client as a static Expo web export and the E2E Spring Boot/PostgreSQL stack. It does not use the dynamic Expo development bundler or OAuth providers. Instead, the E2E profile exposes a test-only endpoint that issues a JWT for the seeded user.

## Prerequisites

- Docker Desktop with Compose v2 running
- Node.js 22.13.0 or newer and npm
- Java/Gradle available through the repository wrapper

The first run also downloads the Gradle distribution, npm packages, and the Chromium, Firefox, and WebKit browsers. No Google or GitHub OAuth credentials are needed.

## Recommended command

From the repository root, run the complete isolated suite:

```powershell
.\gradlew.bat e2e
```

```bash
./gradlew e2e
```

The task:

1. Creates `.env` from `.env.example` if needed.
2. Starts an isolated PostgreSQL/API stack using `compose.e2e.yaml` and the `e2e` Spring profile.
3. Installs `app` dependencies on a fresh checkout, or repairs the install only when the Playwright executable is missing.
4. Installs the Chromium, Firefox, and WebKit browsers if needed.
5. Exports the Expo app with `expo export --platform web` and serves the static `app/dist` directory on port `8081` through `playwright.config.ts`.
6. Runs the setup project and then the configured Chromium, Firefox, and WebKit slices.
7. Removes the E2E containers and database volume when finished.

For a faster rerun after the E2E stack is already available:

```powershell
cd app
npm run test-playwright
```

By default Playwright starts a fresh static web export on port `8081`. To
intentionally reuse an existing server during local iteration, set
`PLAYWRIGHT_REUSE_SERVER=true` before running the tests. Reusing a server can
run stale frontend code if the export was not rebuilt.

To debug interactively:

```powershell
cd app
npm run test-playwright-ui
```

UI mode does not run the authentication setup projects automatically. Refresh
the saved user and admin states first when they may be stale:

```powershell
npm run test-playwright -- --project=setup --project=admin-setup
npm run test-playwright-ui
```

To list tests without running them:

```powershell
cd app
npx playwright test --list
```

## How authentication works

`e2e/auth.setup.ts` requests a token from the E2E API. Locally the default is:

```text
POST http://localhost:8080/test/token?email=e2e-user@example.test
```

The API host can be overridden with `PLAYWRIGHT_API_URL`. The frontend uses the same local API default and can be overridden with `EXPO_PUBLIC_API_URL`. GitHub Actions and the supported local Gradle workflow use `localhost`.

The endpoint is available only with `SPRING_PROFILES_ACTIVE=e2e`. The user is inserted by `docs/db/e2e-data.sql`. The setup test stores the token in browser local storage and writes the authenticated state to `app/playwright/.auth/user.json`. The Chromium, Firefox, and WebKit projects depend on the setup project and reuse that state.

Do not use real OAuth sign-in in Playwright. Provider login is slow, brittle, and unsuitable for CI. Keep the test token endpoint restricted to the E2E profile and never enable that profile in production.

If setup fails at `expect(response.ok())`, inspect the response status and body first:

```ts
const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';
const response = await request.post(`${apiUrl}/test/token`, {
  params: { email: 'e2e-user@example.test' },
});

const responseBody = await response.text();
expect(
  response.ok(),
  `Token request failed: ${response.status()} ${responseBody}`,
).toBeTruthy();

const body = JSON.parse(responseBody) as { access_token?: string };
```

Common causes are starting the regular Compose stack instead of the E2E stack, or reusing a database volume created before the E2E seed was added. Reset the isolated stack with:

```powershell
docker compose -p rate-my-duck-e2e `
  -f compose.yaml -f compose.e2e.yaml down -v
```

Then run `.\gradlew.bat e2e` again.

## Writing reliable tests

- Test user-visible behavior and outcomes, not React component implementation details.
- Prefer accessible locators such as `getByRole`, `getByLabel`, and `getByText`.
- Give important controls stable accessible names rather than relying on CSS classes or generated selectors.
- Let Playwright auto-wait. Avoid arbitrary `waitForTimeout` calls.
- Keep each test independent. Use setup or fixtures for shared authentication, not test ordering.
- Assert meaningful page state after navigation or an action.
- Use the smallest realistic data set and avoid tests that mutate shared data unless the test owns its cleanup.
- Keep API calls in setup/fixtures when they prepare state; use the browser for the behavior being tested.

Example:

```ts
test('signed-in user can open ratings', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Duck Leaderboard' })).toBeVisible();

  await page.getByRole('link', { name: /ratings/i }).click();
  await expect(page.getByRole('heading', { name: 'Duck Ratings' })).toBeVisible();
});
```

## Accessibility checks

Use `@axe-core/playwright` after the page has reached its meaningful loaded state. The current suite fails on serious or critical violations:

```ts
const results = await new AxeBuilder({ page }).analyze();
const blockingViolations = results.violations.filter(
  violation => violation.impact === 'serious' || violation.impact === 'critical',
);

expect(blockingViolations).toEqual([]);
```

An axe scan complements, but does not replace, keyboard and user-flow assertions. Test important keyboard interaction and visible focus behavior explicitly when the feature requires it.

## Debugging failures

The configuration retains a trace, screenshot, and video when a test fails locally. CI traces are collected on the first retry, and CI also publishes the HTML report. After a local failure, inspect the generated files under `app/test-results` and open a trace with:

```powershell
cd app
npx playwright show-trace test-results\<failed-test>\trace.zip
```

When debugging the API, check:

```powershell
docker compose -p rate-my-duck-e2e `
  -f compose.yaml -f compose.e2e.yaml logs -f api db
```

## CI behavior

GitHub Actions starts the E2E Compose stack, waits for `/actuator/health`, installs npm dependencies and the Chromium, Firefox, and WebKit browsers, runs the suite, uploads `app/playwright-report` and `app/test-results`, and removes the stack in an `always()` cleanup step.

The local and CI commands should remain equivalent. If a test needs a new environment variable or seeded record, update the E2E Compose/database setup and this guide together.

The authoritative CI check is GitHub Actions. The supported local equivalent is `./gradlew e2e` (or `.\gradlew.bat e2e` on PowerShell), which runs the three browser slices directly on the host.
