import { test, expect } from '@playwright/test';
import path from 'node:path';

const outDir = path.join(process.cwd(), 'playwright-screenshots');

test('capture dashboard at 375/768/1280 in both themes', async ({ page }) => {
  await page.goto('/');
  const email = page.locator('input[type="email"]');
  await email.waitFor({ state: 'visible', timeout: 15_000 }).catch(() => undefined);
  if (await email.isVisible().catch(() => false)) {
    await email.fill('demo@example.test');
    await page.locator('input[type="password"]').fill('DemoPass123!');
    await page.locator('form button.primary-button').last().click();
  }
  await expect(page.getByRole('heading', { name: 'The release signal.' })).toBeVisible({ timeout: 20_000 });

  for (const width of [375, 768, 1280]) {
    await page.setViewportSize({ width, height: 900 });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(outDir, `current-${width}-beige.png`), fullPage: false });
    await page.getByRole('button', { name: 'Toggle theme' }).first().click();
    await page.waitForTimeout(500);
    await page.screenshot({ path: path.join(outDir, `current-${width}-navy.png`), fullPage: false });
    await page.getByRole('button', { name: 'Toggle theme' }).first().click();
    await page.waitForTimeout(300);
  }
});