import {expect, test, type APIRequestContext} from '@playwright/test';

const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';
const seededDuck = {
  name: 'Captain Quackers',
  description: 'A brave yellow duck wearing a tiny sailor hat.',
  score: 3,
};

function uniqueValue(prefix: string) {
  const project = test.info().project.name.replace(/[^a-z0-9]/gi, '-');
  return `${prefix} ${project} ${Date.now()}`;
}

async function tokenFor(request: APIRequestContext, email = 'e2e-user@example.test') {
  const response = await request.post(`${apiUrl}/test/token`, {params: {email}});
  expect(response.status()).toBe(200);
  const body = await response.json() as {access_token: string};
  expect(body.access_token).toBeTruthy();
  return body.access_token;
}

async function profileFor(request: APIRequestContext, token: string) {
  const response = await request.get(`${apiUrl}/api/me`, {
    headers: {Authorization: `Bearer ${token}`},
  });
  expect(response.status()).toBe(200);
  return await response.json() as {userId: number};
}

test('auth setup produces a usable authenticated token', async ({request}) => {
  const token = await tokenFor(request);
  const response = await request.get(`${apiUrl}/api/me`, {
    headers: {Authorization: `Bearer ${token}`},
  });
  expect(response.status()).toBe(200);
  expect((await response.json()).authenticated).toBe(true);
});

test('API returns expected authentication errors', async ({request}) => {
  expect((await request.get(`${apiUrl}/api/me`)).status()).toBe(401);

  const memberToken = await tokenFor(request);
  const forbidden = await request.get(`${apiUrl}/api/users`, {
    headers: {Authorization: `Bearer ${memberToken}`},
  });
  expect(forbidden.status()).toBe(403);

  const invalidToken = await request.get(`${apiUrl}/api/me`, {
    headers: {Authorization: 'Bearer expired-or-invalid-token'},
  });
  expect(invalidToken.status()).toBe(401);
});

test('leaderboard loads seeded data', async ({page, request}) => {
  const leaderboardResponse = await request.get(`${apiUrl}/api/v1/ducks/allRanked`);
  expect(leaderboardResponse.status()).toBe(200);
  const ducks = await leaderboardResponse.json() as Array<Record<string, unknown>>;
  expect(ducks.some(duck => duck.name === seededDuck.name)).toBe(true);

  await page.goto('/');
  await expect(page.getByText('Duck Leaderboard', {exact: true})).toBeVisible();
  const row = page.getByRole('article', {name: /Captain Quackers.*3 points/i});
  await expect(row).toBeVisible();
  await expect(row).toContainText(seededDuck.description);
});

test('creates a unique duck through the UI and verifies persistence', async ({page, request}) => {
  const duckName = uniqueValue('E2E Duck');
  const description = uniqueValue('Created by');

  await page.goto('/');
  await page.getByRole('button', {name: /create duck/i}).click();
  await page.getByPlaceholder('Duck name').fill(duckName);
  await page.getByPlaceholder('Image URL').fill('https://example.com/e2e-duck.jpg');
  await page.getByPlaceholder('Description').fill(description);
  const createResponsePromise = page.waitForResponse(response =>
    response.url().endsWith('/api/v1/ducks') && response.request().method() === 'POST',
  );
  await page.getByRole('button', {name: 'Create', exact: true}).click();
  expect((await createResponsePromise).status()).toBe(201);
  await expect(page.getByText(duckName, {exact: true})).toBeVisible();

  const persisted = await request.get(`${apiUrl}/api/v1/ducks/allRanked`);
  expect(persisted.status()).toBe(200);
  expect((await persisted.json()).some((duck: {name: string; description: string}) =>
    duck.name === duckName && duck.description === description,
  )).toBe(true);
});

test('creates, reads, updates, and deletes a rating as the signed-in user', async ({request}) => {
  const token = await tokenFor(request);
  const headers = {Authorization: `Bearer ${token}`};
  const duckResponse = await request.post(`${apiUrl}/api/v1/ducks`, {
    headers: {...headers, 'Content-Type': 'application/json'},
    data: {
      name: uniqueValue('Rating Duck'),
      imageLink: 'https://example.com/rating-duck.jpg',
      description: uniqueValue('Rating target'),
    },
  });
  expect(duckResponse.status()).toBe(201);
  const {duckId} = await duckResponse.json();

  const created = await request.post(`${apiUrl}/api/v1/ratings/me/${duckId}`, {
    headers: {...headers, 'Content-Type': 'application/json'}, data: true,
  });
  expect(created.status()).toBe(201);
  expect((await created.json()).isPositive).toBe(true);

  const viewed = await request.get(`${apiUrl}/api/v1/ratings/me/${duckId}`, {headers});
  expect(viewed.status()).toBe(200);
  expect((await viewed.json()).duckId).toBe(duckId);

  const updated = await request.put(`${apiUrl}/api/v1/ratings/me/${duckId}`, {
    headers: {...headers, 'Content-Type': 'application/json'}, data: false,
  });
  expect(updated.status()).toBe(200);
  expect((await updated.json()).isPositive).toBe(false);

  const deleted = await request.delete(`${apiUrl}/api/v1/ratings/me/${duckId}`, {headers});
  expect(deleted.status()).toBe(204);
  const missing = await request.get(`${apiUrl}/api/v1/ratings/me/${duckId}`, {headers});
  expect(missing.status()).toBe(404);
});

test('user rating dropdowns show only relevant ducks', async ({page, request}) => {
  const token = await tokenFor(request);
  const headers = {Authorization: `Bearer ${token}`};

  async function createDuck(name: string) {
    const response = await request.post(`${apiUrl}/api/v1/ducks`, {
      headers: {...headers, 'Content-Type': 'application/json'},
      data: {
        name,
        imageLink: 'https://example.com/user-rating-filter.jpg',
        description: uniqueValue('Dropdown filter target'),
      },
    });
    expect(response.status()).toBe(201);
    return (await response.json()).duckId as number;
  }

  const ratedDuckName = uniqueValue('Rated dropdown duck');
  const unratedDuckName = uniqueValue('Unrated dropdown duck');
  const ratedDuckId = await createDuck(ratedDuckName);
  const unratedDuckId = await createDuck(unratedDuckName);

  const ratingResponse = await request.post(`${apiUrl}/api/v1/ratings/me/${ratedDuckId}`, {
    headers: {...headers, 'Content-Type': 'application/json'},
    data: true,
  });
  expect(ratingResponse.status()).toBe(201);

  await page.goto('/ratings', {waitUntil: 'domcontentloaded'});
  await expect(page.getByText('My Ratings', {exact: true})).toBeVisible();

  async function expectOptions(
    buttonName: string,
    includedDuckId: number,
    excludedDuckId: number,
  ) {
    await page.getByRole('button', {name: buttonName}).click();
    const dialog = page.locator(`[role="dialog"][aria-label="${buttonName} options"]`);
    const option = (duckId: number) => dialog.locator(`[data-testid="rating-option-${duckId}"]:visible`);
    await expect(dialog).toBeVisible();
    await expect(option(includedDuckId)).toBeVisible();
    await expect(option(excludedDuckId)).toHaveCount(0);
    await option(includedDuckId).click();
  }

  await expectOptions('Get my rating duck', ratedDuckId, unratedDuckId);
  await expectOptions('Create my rating duck', unratedDuckId, ratedDuckId);
  await expectOptions('Update my rating duck', ratedDuckId, unratedDuckId);
  await expectOptions('Delete my rating duck', ratedDuckId, unratedDuckId);
});

test('rejects invalid rating ids and values', async ({request}) => {
  const token = await tokenFor(request);
  const headers = {Authorization: `Bearer ${token}`};
  const missing = await request.get(`${apiUrl}/api/v1/ratings/me/999999999`, {headers});
  expect(missing.status()).toBe(404);
  const invalid = await request.post(`${apiUrl}/api/v1/ratings/me/-1`, {
    headers: {...headers, 'Content-Type': 'application/json'}, data: true,
  });
  expect([400, 404]).toContain(invalid.status());
});

test('settings edits persist and the settings page is accessible', async ({page, request}) => {
  const username = uniqueValue('E2E User');
  const bio = uniqueValue('Updated bio');
  await page.goto('/settings');
  await expect(page.getByRole('heading', {name: 'Settings'})).toBeVisible();
  await page.getByLabel('Display name').fill(username);
  await page.getByLabel('Bio').fill(bio);
  await page.getByRole('button', {name: 'Save profile'}).click();
  await expect(page.getByText('Profile saved.', {exact: true})).toBeVisible();

  const token = await tokenFor(request);
  const response = await request.get(`${apiUrl}/api/me`, {
    headers: {Authorization: `Bearer ${token}`},
  });
  expect(response.status()).toBe(200);
  const profile = await response.json();
  expect(profile.username).toBe(username);
  expect(profile.bio).toBe(bio);
});

test('renders a server failure from the leaderboard as an error state', async ({page}) => {
  await page.route('**/api/v1/ducks/allRanked', route =>
    route.fulfill({status: 500, body: JSON.stringify({message: 'forced E2E failure'})}),
  );
  await page.goto('/');
  await expect(page.getByText('Could not load the leaderboard.', {exact: true})).toBeVisible();
});
