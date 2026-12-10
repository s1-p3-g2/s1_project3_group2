import { expect, test } from '@playwright/test';

test('signed-in user can post a comment on a duck', async ({ page, request }) => {
  const apiUrl = process.env.PLAYWRIGHT_API_URL ?? 'http://localhost:8080';
  const ducksResponse = await request.get(`${apiUrl}/api/v1/ducks/allRanked`);
  expect(ducksResponse.ok()).toBeTruthy();

  const ducks = (await ducksResponse.json()) as Array<{
    duckId: number;
    name: string;
  }>;
  expect(ducks.length).toBeGreaterThan(0);

  const duck = ducks[0];
  const comment = `Playwright comment ${Date.now()}`;

  await page.goto('/leaderboard');
  await expect(
    page.getByRole('heading', { name: 'Duck Leaderboard' }),
  ).toBeVisible();

  await page.getByRole('button', {
    name: `View ${duck.name} and its comments`,
  }).click();
  await expect(page.getByText('Comments', { exact: true })).toBeVisible();

  const commentsPath = `/api/v1/ducks/${duck.duckId}/comments`;
  await page.getByRole('textbox', { name: 'Write a comment' }).fill(comment);
  const postResponsePromise = page.waitForResponse(
    (response) =>
      response.url().endsWith(commentsPath) &&
      response.request().method() === 'POST',
  );

  await page.getByRole('button', { name: 'Post comment' }).click();

  const postResponse = await postResponsePromise;
  expect(postResponse.ok()).toBeTruthy();

  const commentsList = page.getByTestId('comments-list');
  await commentsList.evaluate((element) => {
    element.scrollTop = element.scrollHeight;
  });

  await expect(page.getByText(comment, { exact: true })).toBeVisible({
    timeout: 15_000,
  });

  const reloadComments = page.waitForResponse(
    (response) =>
      response.url().endsWith(commentsPath) &&
      response.request().method() === 'GET',
  );

  await page.reload();

  const response = await reloadComments;
  expect(response.ok()).toBeTruthy();

  const savedComments = (await response.json()) as Array<{ comment: string }>;
  expect(savedComments.some((item) => item.comment === comment)).toBeTruthy();

  await commentsList.evaluate((element) => {
    element.scrollTop = element.scrollHeight;
  });

  await expect(page.getByText(comment, { exact: true })).toBeVisible({
    timeout: 15_000,
  });
});
