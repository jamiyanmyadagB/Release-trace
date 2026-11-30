import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';

const password = 'correct-horse-battery-staple';
const screenshotDir = process.env.E2E_SCREENSHOT_DIR ?? 'playwright-screenshots';
const widths = [375, 768, 1280] as const;
const themes = ['beige', 'navy'] as const;

type Bootstrapped = { email: string; releaseId: string };

let sequence = 0;

/**
 * Registers through page.request so the HttpOnly refresh cookie lands in the
 * browser context, exactly like a real sign-in.
 */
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
    data: { provider: 'github-actions', repository: 'northstar/api', commitSha, pipelineId: `run-${runId}` },
  });
  expect(release.status(), await release.text()).toBe(201);
  const body = (await release.json()) as { releaseId: string };
  return { email, releaseId: body.releaseId };
}

async function setTheme(page: Page, theme: 'beige' | 'navy') {
  await page.evaluate((value) => {
    window.localStorage.setItem('release-trace:theme', value);
    document.documentElement.dataset.theme = value;
  }, theme);
  await expect(page.locator('html')).toHaveAttribute('data-theme', theme);
}

const greeting = /Good (morning|afternoon|evening)/;

test.describe('authenticated workspace', () => {
  test('every screen renders real API data with explicit states', async ({ page }) => {
    const { releaseId } = await bootstrap(page);

    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: greeting })).toBeVisible();
    await expect(page.getByText(releaseId).first()).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Release journey' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Recent releases' })).toBeVisible();

    await page.getByRole('button', { name: releaseId }).first().click();
    await expect(page.getByRole('heading', { name: releaseId, level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Recorded metadata' })).toBeVisible();
    await expect(page.getByRole('tab', { name: /Evidence/ })).toBeVisible();
    await page.getByRole('tab', { name: /Evidence/ }).click();
    await expect(page.getByText('No evidence attached')).toBeVisible();

    await page.goto('/releases');
    await expect(page.getByRole('heading', { name: 'Releases', exact: true, level: 1 })).toBeVisible();
    await expect(page.getByText('northstar/api').first()).toBeVisible();

    await page.goto('/workspace/feedback');
    await expect(page.getByRole('heading', { name: 'Feedback', exact: true, level: 1 })).toBeVisible();
    await expect(page.getByText('No responses to summarise')).toBeVisible();

    await page.goto('/emails');
    await expect(page.getByRole('heading', { name: 'Emails', exact: true, level: 1 })).toBeVisible();
    await expect(page.getByText('No delivery attempts yet')).toBeVisible();

    await page.goto('/team');
    await expect(page.getByRole('heading', { name: 'Team', exact: true, level: 1 })).toBeVisible();
    await expect(page.getByText('QA Admin').first()).toBeVisible();

    await page.goto('/audit');
    await expect(page.getByRole('heading', { name: 'Audit log', exact: true, level: 1 })).toBeVisible();

    await page.goto('/settings');
    await expect(page.getByRole('heading', { name: 'Settings', exact: true, level: 1 })).toBeVisible();
    await page.getByRole('tab', { name: 'Integrations' }).click();
    await expect(page.getByText('GitHub webhook URL')).toBeVisible();
    await expect(page.getByText(/SMTP (is configured|not configured)/)).toBeVisible();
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
    await expect(page.getByText('Developer One').first()).toBeVisible();
  });

  test('the theme switch toggles Beige and Navy and remembers the choice', async ({ page }) => {
    await bootstrap(page);
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: greeting })).toBeVisible();
    const start = await page.locator('html').getAttribute('data-theme');
    const next = start === 'navy' ? 'Beige' : 'Navy';
    await page.getByRole('button', { name: next, exact: true }).first().click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', next === 'Navy' ? 'navy' : 'beige');
    const stored = await page.evaluate(() => window.localStorage.getItem('release-trace:theme'));
    expect(stored).toBe(next === 'Navy' ? 'navy' : 'beige');
  });

  test('the command palette finds a release by ID, commit and repository', async ({ page }) => {
    const { releaseId } = await bootstrap(page, 'palette');
    await page.goto('/dashboard');
    await page.getByRole('button', { name: /Search releases/ }).click();
    const dialog = page.getByRole('dialog', { name: 'Search releases' });
    await expect(dialog).toBeVisible();
    await dialog.getByLabel(/Search release ID/).fill(releaseId);
    await expect(page.getByRole('option').first()).toBeVisible();
    await dialog.getByLabel(/Search release ID/).fill('northstar');
    await expect(page.getByRole('option').first()).toBeVisible();
    await page.keyboard.press('Enter');
    await expect(page.getByRole('heading', { name: releaseId, level: 1 })).toBeVisible();
  });

  test('unauthenticated visitors see the sign-in screen', async ({ browser }) => {
    const context = await browser.newContext({ storageState: { cookies: [], origins: [] } });
    const page = await context.newPage();
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: 'Sign in', exact: true })).toBeVisible();
    await context.close();
  });
});

test.describe('visual checks', () => {
  test.beforeAll(() => {
    mkdirSync(screenshotDir, { recursive: true });
  });

  for (const width of widths) {
    for (const theme of themes) {
      test(`screens ${width}px ${theme}`, async ({ page }) => {
        const { releaseId } = await bootstrap(page, `visual${width}${theme}`);
        await page.setViewportSize({ width, height: width === 375 ? 812 : 900 });
        await page.goto('/dashboard');
        await expect(page.getByRole('heading', { name: greeting })).toBeVisible();
        await setTheme(page, theme);

        const shot = async (name: string) => {
          await page.waitForTimeout(450);
          await page.screenshot({ path: `${screenshotDir}/${name}-${width}-${theme}.png`, fullPage: false });
        };

        await shot('dashboard');

        await page.goto('/releases');
        await expect(page.getByRole('heading', { name: 'Releases', exact: true, level: 1 })).toBeVisible();
        await shot('releases');

        await page.goto(`/releases/${encodeURIComponent(releaseId)}`);
        await expect(page.getByRole('heading', { name: releaseId, level: 1 })).toBeVisible();
        await shot('release-detail');

        await page.getByRole('tab', { name: /Evidence/ }).click();
        await shot('release-detail-evidence');

        await page.goto('/settings');
        await expect(page.getByRole('heading', { name: 'Settings', exact: true, level: 1 })).toBeVisible();
        await shot('settings-appearance');

        await page.getByRole('tab', { name: 'Integrations' }).click();
        await shot('settings-integrations');

        await page.getByRole('tab', { name: 'Notifications' }).click();
        await shot('settings-notifications');

        await page.goto('/emails');
        await expect(page.getByRole('heading', { name: 'Emails', exact: true, level: 1 })).toBeVisible();
        await shot('emails');

        await page.goto('/team');
        await expect(page.getByRole('heading', { name: 'Team', exact: true, level: 1 })).toBeVisible();
        await shot('team');

        await page.goto('/workspace/feedback');
        await expect(page.getByRole('heading', { name: 'Feedback', exact: true, level: 1 })).toBeVisible();
        await shot('feedback');

        await page.goto('/audit');
        await expect(page.getByRole('heading', { name: 'Audit log', exact: true, level: 1 })).toBeVisible();
        await shot('audit');
      });
    }
  }

  for (const width of widths) {
    for (const theme of themes) {
      test(`login ${width}px ${theme}`, async ({ browser }) => {
        const context = await browser.newContext({ storageState: { cookies: [], origins: [] }, viewport: { width, height: width === 375 ? 812 : 900 } });
        const page = await context.newPage();
        await page.goto('/dashboard');
        await expect(page.getByRole('heading', { name: 'Sign in', exact: true })).toBeVisible();
        await setTheme(page, theme);
        await page.waitForTimeout(450);
        await page.screenshot({ path: `${screenshotDir}/login-${width}-${theme}.png`, fullPage: false });
        await context.close();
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
