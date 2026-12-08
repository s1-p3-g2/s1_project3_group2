import AxeBuilder from '@axe-core/playwright';
import {expect, test} from '@playwright/test';

test('admin ratings page has no blocking accessibility violations', async ({page}) => {
  await page.goto('/admin', {waitUntil: 'domcontentloaded'});
  await expect(page.getByText('Rating administration', {exact: true})).toBeVisible();
  await expect(page.getByRole('button', {name: 'Operation'})).toBeVisible();

  const results = await new AxeBuilder({page}).analyze();
  const blockingViolations = results.violations.filter(
    violation => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(blockingViolations).toEqual([]);
});

test('admin users page has no blocking accessibility violations', async ({page}) => {
  await page.goto('/admin', {waitUntil: 'domcontentloaded'});
  await expect(page.getByRole('heading', {name: 'Manage admins'})).toBeVisible();

  const results = await new AxeBuilder({page}).analyze();
  const blockingViolations = results.violations.filter(
    violation => violation.impact === 'serious' || violation.impact === 'critical',
  );
  expect(blockingViolations).toEqual([]);
});
