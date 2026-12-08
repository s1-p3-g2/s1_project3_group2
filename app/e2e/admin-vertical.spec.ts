import {expect, test, type APIRequestContext} from '@playwright/test';

const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';

function uniqueValue(prefix: string) {
  const project = test.info().project.name.replace(/[^a-z0-9]/gi, '-');
  return `${prefix} ${project} ${Date.now()}`;
}

async function adminToken(request: APIRequestContext) {
  const response = await request.post(`${apiUrl}/test/token`, {
    params: {email: 'e2e-admin@example.test'},
  });
  expect(response.status()).toBe(200);
  return (await response.json()).access_token as string;
}

test('admin can open the admin panel and ratings section', async ({page}) => {
  await page.goto('/admin', {waitUntil: 'domcontentloaded'});
  await expect(page.getByRole('heading', {name: 'Manage admins'})).toBeVisible();

  await page.goto('/ratings', {waitUntil: 'domcontentloaded'});
  await expect(page.getByText('Duck Ratings', {exact: true})).toBeVisible();
  await expect(page.getByText('Admin API', {exact: true})).toBeVisible();

});

test('admin can perform rating CRUD and receives persisted API responses', async ({request}) => {
  const token = await adminToken(request);
  const headers = {Authorization: `Bearer ${token}`};
  const profileResponse = await request.get(`${apiUrl}/api/me`, {headers});
  expect(profileResponse.status()).toBe(200);
  const adminId = (await profileResponse.json()).userId as number;

  const duckResponse = await request.post(`${apiUrl}/api/v1/ducks`, {
    headers: {...headers, 'Content-Type': 'application/json'},
    data: {
      name: uniqueValue('Admin Rating Duck'),
      image_link: 'https://example.com/admin-rating-duck.jpg',
      description: uniqueValue('Created by admin test'),
      creator_id: adminId,
    },
  });
  expect(duckResponse.status()).toBe(201);
  const duckId = (await duckResponse.json()).duck_id as number;

  const created = await request.post(`${apiUrl}/api/v1/ratings`, {
    headers: {...headers, 'Content-Type': 'application/json'},
    data: {userId: adminId, duckId, isPositive: true},
  });
  expect(created.status()).toBe(201);

  const viewed = await request.get(`${apiUrl}/api/v1/ratings/ducks/${duckId}`, {headers});
  expect(viewed.status()).toBe(200);
  expect((await viewed.json()).content.some((rating: {duckId: number}) => rating.duckId === duckId)).toBe(true);

  const updated = await request.put(`${apiUrl}/api/v1/ratings`, {
    headers: {...headers, 'Content-Type': 'application/json'},
    data: {userId: adminId, duckId, isPositive: false},
  });
  expect(updated.status()).toBe(200);
  expect((await updated.json()).isPositive).toBe(false);

  const deleted = await request.delete(`${apiUrl}/api/v1/ratings/ducks/${duckId}/users/${adminId}`, {headers});
  expect(deleted.status()).toBe(204);

  const missing = await request.get(`${apiUrl}/api/v1/ratings/ducks/${duckId}/users/${adminId}`, {headers});
  expect(missing.status()).toBe(404);
});
