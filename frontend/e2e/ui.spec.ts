import { test, expect, type Page } from '@playwright/test';

async function login(page: Page) {
  await page.goto('/');
  const email = page.locator('input[type="email"]');
  await email.waitFor({ state: 'visible', timeout: 15_000 }).catch(() => undefined);
  if (await email.isVisible().catch(() => false)) {
    await email.fill('demo@example.test');
    await page.locator('input[type="password"]').fill('DemoPass123!');
    await page.locator('form button.primary-button').last().click();
  }
  await expect(page.getByRole('heading', { name: 'The release signal.' })).toBeVisible({ timeout: 20_000 });
}

test('mobile layout stays inside the viewport', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 });
  await login(page);
  await expect(page.getByRole('navigation', { name: 'Main navigation' })).toHaveCount(1);
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow).toBeLessThanOrEqual(1);
});

test('Ctrl+K search opens and Escape closes it', async ({ page }) => {
  await login(page);
  await page.keyboard.press('Control+k');
  const search = page.locator('input.search-input');
  await expect(search).toBeVisible();
  await expect(search).toHaveAttribute('placeholder', 'Search releases…');
  await page.keyboard.press('Escape');
  await expect(search).toBeHidden();
});

test('feedback, email activity and audit screens show live sections', async ({ page }) => {
  await login(page);
  await page.getByRole('button', { name: 'Stakeholder feedback' }).click();
  await expect(page.getByRole('heading', { name: /Feedback, from the people who ship/ })).toBeVisible();
  await expect(page.getByText('Live data endpoint unavailable')).toHaveCount(0);

  await page.getByRole('button', { name: 'Email activity' }).click();
  await expect(page.getByRole('heading', { name: 'Email activity.' })).toBeVisible();
  await expect(page.getByText('Live data endpoint unavailable')).toHaveCount(0);

  await page.getByRole('button', { name: 'Audit trail' }).click();
  await expect(page.getByRole('heading', { name: 'Audit trail.' })).toBeVisible();
  await expect(page.getByText('Live data endpoint unavailable')).toHaveCount(0);
});
