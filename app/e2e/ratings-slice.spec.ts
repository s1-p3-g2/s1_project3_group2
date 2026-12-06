import { expect, test } from '@playwright/test';

test('signed-in user can view the ratings screen', async ({ page }) => {
  await page.goto('/ratings', {
    waitUntil: 'domcontentloaded',
    timeout: 60_000,
  });


  await expect(page.getByText('Duck Ratings', { exact: true })).toBeVisible();
});
