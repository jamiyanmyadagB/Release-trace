import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';

const password = 'correct-horse-battery-staple';
const screenshotDir = process.env.E2E_SCREENSHOT_DIR ?? 'playwright-screenshots';

type Bootstrapped = { email: string; releaseId: string };

let sequence = 0;

// Registering through page.request keeps the HttpOnly rt_refresh cookie in the
// browser context, which is exactly how a real sign-in behaves. A plain API
// fixture has its own cookie jar and would not restore the session.
async function bootstrap(page: Page, label = 'qa'): Promise<Bootstrapped> {
  sequence += 1;
  const runId = `${Date.now()}`.slice(-7) + sequence;
  const email = `${label}-${runId}@northstar.test`;
  const register = await page.request.post('/api/v1/auth/register', {
    data: {
      organizationName: `Northstar ${label} ${runId}`,
      fullName: 'QA Admin',
      email,
      password,
      stakeholderType: 'EXECUTIVE',
    },
  });
  expect(register.status(), await register.text()).toBe(201);
  const session = (await register.json()) as { accessToken: string };

  const commitSha = `c${runId}`.padEnd(40, 'a').slice(0, 40);
  const release = await page.request.post('/api/v1/releases', {
    headers: { Authorization: `Bearer ${session.accessToken}` },
    data: {
      provider: 'github-actions',
      repository: 'northstar/api',
      commitSha,
      pipelineId: `run-${runId}`,
    },
  });
  expect(release.status(), await release.text()).toBe(201);
  const body = (await release.json()) as { releaseId: string };
  return { email, releaseId: body.releaseId };
}

async function setTheme(page: Page, theme: 'cream' | 'ink') {
  await page.evaluate((value) => {
    window.localStorage.setItem('release-trace:theme', value);
    document.documentElement.dataset.theme = value;
  }, theme);
  await expect(page.locator('html')).toHaveAttribute('data-theme', theme);
}

test.describe('authenticated workspace', () => {
  test('every screen renders real API data with explicit states', async ({ page }) => {
    const { releaseId } = await bootstrap(page);

    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: 'The release signal.' })).toBeVisible();
    await expect(page.getByText(releaseId)).toBeVisible();

    await page.getByRole('button', { name: releaseId }).first().click();
    await expect(page.getByRole('heading', { name: releaseId })).toBeVisible();
    await expect(page.getByText('No evidence attached')).toBeVisible();
    await expect(page.getByText('northstar/api').first()).toBeVisible();

    await page.goto('/workspace/feedback');
    await expect(page.getByRole('heading', { name: /Feedback, from the people who ship/ })).toBeVisible();
    await expect(page.getByText('No responses to summarize')).toBeVisible();

    await page.goto('/emails');
    await expect(page.getByRole('heading', { name: 'Email, without guesswork.' })).toBeVisible();
    await expect(page.getByText('No delivery attempts yet')).toBeVisible();

    await page.goto('/team');
    await expect(page.getByRole('heading', { name: /The people behind delivery/ })).toBeVisible();
    await expect(page.getByText('QA Admin').first()).toBeVisible();

    await page.goto('/audit');
    await expect(page.getByRole('heading', { name: 'A record of what happened.' })).toBeVisible();

    await page.goto('/settings');
    await expect(page.getByRole('heading', { name: 'Settings, kept safe.' })).toBeVisible();
    await expect(page.getByText('GitHub webhook secret')).toBeVisible();
    await expect(page.getByText('Read-only status')).toBeVisible();
  });

  test('an admin can add a teammate from the Team screen', async ({ page }) => {
    await bootstrap(page);
    await page.goto('/team');
    const teammateEmail = `dev-${Date.now()}@northstar.test`;
    await page.getByRole('button', { name: 'Add teammate' }).click();
    await page.getByLabel('Full name').fill('Developer One');
    await page.getByLabel('Email', { exact: true }).fill(teammateEmail);
    await page.getByLabel('Temporary password').fill('long-password-123');
    await page.getByLabel('RBAC role').selectOption('DEVELOPER');
    await page.getByRole('button', { name: 'Create teammate' }).click();
    await expect(page.getByText(teammateEmail)).toBeVisible();
    await expect(page.getByText('Developer One')).toBeVisible();
  });

  test('the theme toggle switches between Cream and Ink', async ({ page }) => {
    await bootstrap(page);
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: 'The release signal.' })).toBeVisible();
    const toggle = page.getByRole('button', { name: /theme/i }).first();
    const start = await page.locator('html').getAttribute('data-theme');
    await toggle.click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', start === 'ink' ? 'cream' : 'ink');
  });

  test('unauthenticated visitors see the sign-in screen', async ({ browser }) => {
    const context = await browser.newContext({ storageState: { cookies: [], origins: [] } });
    const page = await context.newPage();
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: 'Sign in to continue.' })).toBeVisible();
    await context.close();
  });
});

test.describe('visual checks', () => {
  test.beforeAll(() => {
    mkdirSync(screenshotDir, { recursive: true });
  });

  for (const width of [375, 768, 1280] as const) {
    for (const theme of ['cream', 'ink'] as const) {
      test(`dashboard ${width}px ${theme}`, async ({ page }) => {
        await bootstrap(page, `visual${width}${theme}`);
        await page.setViewportSize({ width, height: width === 375 ? 780 : 900 });
        await page.goto('/dashboard');
        await expect(page.getByRole('heading', { name: 'The release signal.' })).toBeVisible();
        await setTheme(page, theme);
        await page.waitForTimeout(400);
        // Viewport capture: a sticky header is repainted at the top of a
        // full-page capture, which looks like a stray band in review.
        await page.screenshot({
          path: `${screenshotDir}/dashboard-${width}-${theme}.png`,
          fullPage: false,
        });
      });
    }
  }
});

test.describe('public feedback route', () => {
  test('an unknown token shows the unavailable state', async ({ page }) => {
    await page.goto('/feedback/not-a-real-token-value');
    await expect(page.getByRole('heading', { name: /We couldn.t open this request/ })).toBeVisible();
  });
});
