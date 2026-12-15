import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  reporter: [
    ['list'],
    ['monocart-reporter', {
      name: 'Maaltijdboxen e2e',
      outputFile: './e2e-report/index.html',
      coverage: {
        entryFilter: (entry: { url: string }) => entry.url.includes('localhost:4200'),
        sourceFilter: (sourcePath: string) => sourcePath.includes('src/app'),
        reports: ['v8', 'console-summary']
      }
    }]
  ],
  use: {
    baseURL: 'http://localhost:4200',
    trace: 'on-first-retry'
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: 'npm start',
    url: 'http://localhost:4200',
    reuseExistingServer: true,
    timeout: 120000
  }
});
