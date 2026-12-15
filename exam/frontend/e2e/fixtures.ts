import { test as base, expect } from '@playwright/test';
import { addCoverageReport } from 'monocart-reporter';
 
export const test = base.extend<{ autoCoverage: void }>({
  autoCoverage: [
    async ({ page }, use, testInfo) => {
      await page.coverage.startJSCoverage({ resetOnNavigation: false });
      await use();
      const coverage = await page.coverage.stopJSCoverage();
      await addCoverageReport(coverage, testInfo);
    },
    { auto: true }
  ]
});
 
export { expect };