import AxeBuilder from '@axe-core/playwright';
import {expect, test, type Page} from '@playwright/test';

async function expectNoBlockingViolations(page: Page) {
  const results = await new AxeBuilder({page}).analyze();
  const blockingViolations = results.violations.filter(
    violation => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(blockingViolations).toEqual([]);
}

test('leaderboard has no blocking accessibility violations', async ({page}) => {
  await page.goto('/');
  await expect(page.getByText('Duck Leaderboard', {exact: true})).toBeVisible();
  await expectNoBlockingViolations(page);
});

test('settings has no blocking accessibility violations', async ({page}) => {
  await page.goto('/settings');
  await expect(page.getByRole('heading', {name: 'Settings'})).toBeVisible();
  await expectNoBlockingViolations(page);
});

test('ratings has no blocking accessibility violations', async ({page}) => {
  await page.goto('/ratings');
  await expect(page.getByRole('heading', {name: 'Duck Ratings'})).toBeVisible();
  await expectNoBlockingViolations(page);
});
