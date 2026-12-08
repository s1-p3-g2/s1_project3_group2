import { expect, test as setup } from '@playwright/test';
import { ACCESS_TOKEN_KEY } from '@/services/service-constants';

const authFile = 'playwright/.auth/admin.json';

setup('authenticate the seeded E2E admin', async ({ page, request }) => {
  const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';

  const response = await request.post(`${apiUrl}/test/token`, {
    params: { email: 'e2e-admin@example.test' },
  });

  const responseBody = await response.text();

  expect(
      response.ok(),
      `Admin token request failed: ${response.status()} ${responseBody}`,
  ).toBeTruthy();

  const body = JSON.parse(responseBody) as { access_token?: string };
  expect(body.access_token).toBeTruthy();

  if (!body.access_token) {
    throw new Error('E2E admin token response did not contain access_token');
  }

  const profileResponse = await request.get(`${apiUrl}/api/me`, {
    headers: {Authorization: `Bearer ${body.access_token}`},
  });
  const profile = await profileResponse.json();
  expect(profileResponse.status()).toBe(200);
  expect(profile.authenticated).toBe(true);
  expect(profile.isAdmin).toBe(true);

  await page.addInitScript(
      ({ key, token }) => window.localStorage.setItem(key, token),
      {
        key: ACCESS_TOKEN_KEY,
        token: body.access_token,
      },
  );

  await page.goto('/login', { waitUntil: 'domcontentloaded' });
  await page.context().storageState({ path: authFile });
});
