import AxeBuilder from '@axe-core/playwright';
import {expect, test} from '@playwright/test';

test('admin ratings page has no blocking accessibility violations', async ({page}) => {
  await page.goto('/ratings', {waitUntil: 'domcontentloaded'});
  await expect(page.getByText('Duck Ratings', {exact: true})).toBeVisible();
  await expect(page.getByText('Admin API', {exact: true})).toBeVisible();

  const results = await new AxeBuilder({page}).analyze();
  const blockingViolations = results.violations.filter(
    violation => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(blockingViolations).toEqual([]);
});
