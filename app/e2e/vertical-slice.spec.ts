import { expect, test } from '@playwright/test';

test('signed-in user can post a comment on a duck', async ({ page, request }) => {
  const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';
  const ducksResponse = await request.get(`${apiUrl}/api/v1/ducks/allRanked`);
  expect(ducksResponse.ok(), 'The E2E API should return the public duck leaderboard').toBeTruthy();

  const ducks = await ducksResponse.json() as Array<{ duckId: number; name: string }>;
  expect(ducks.length, 'The E2E database should have at least one seeded duck').toBeGreaterThan(0);
  const duck = ducks[0];
  const comment = `Playwright comment ${Date.now()}`;

  await page.goto('/leaderboard');
  await expect(page.getByRole('heading', { name: 'Duck Leaderboard' })).toBeVisible();
  await page.getByRole('button', { name: `View ${duck.name} and its comments` }).click();
  await expect(page.getByText('Comments', { exact: true })).toBeVisible();

  await page.getByRole('textbox', { name: 'Write a comment' }).fill(comment);
  await page.getByRole('button', { name: 'Post comment' }).click();

  await expect(page.getByText(comment, { exact: true })).toBeVisible();

  // Reload to verify the comment came back from the API, not only local state.
  await page.reload();
  await expect(page.getByText(comment, { exact: true })).toBeVisible();
});
