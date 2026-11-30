import { defineConfig, devices } from '@playwright/test';

// E2E runs against the real Vite dev server, which proxies /api and /actuator to
// the Spring API (SERVER_PORT from the repository-root .env, 8080 by default).
// Start the API and Composer dependencies first; see docs/VERIFICATION_LOG.md.
export default defineConfig({
  testDir: './e2e',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list'], ['html', { outputFolder: 'playwright-report', open: 'never' }]],
  use: {
    // Must match FRONTEND_ORIGIN (CORS). http://127.0.0.1:5173 is a different
    // origin for Spring Security and makes the refresh POST fail with 403.
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:5173',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: process.env.E2E_NO_SERVER
    ? undefined
    : {
        command: 'npm run dev',
        url: 'http://localhost:5173',
        reuseExistingServer: true,
        timeout: 120_000,
      },
});
