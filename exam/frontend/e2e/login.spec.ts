import { expect, test } from './fixtures';
import { login } from './helpers';
 
test('a visitor is sent to the login page', async ({ page }) => {
  await page.goto('/bestellingen');
 
  await expect(page).toHaveURL(/\/login/);
});
 
test('a klant logs in and sees the klant menu', async ({ page }) => {
  await login(page, 'e2e-klant');
 
  await expect(page.getByRole('navigation', { name: 'Hoofdmenu' }).getByRole('link', { name: 'Mijn bestellingen' })).toBeVisible();
  await expect(page.getByText('e2e-klant · KLANT')).toBeVisible();
});
 
test('an unknown page sends the klant back to the welcome page', async ({ page }) => {
  await login(page, 'e2e-klant');
 
  await page.goto('/bestaat-niet');
 
  await expect(page.getByRole('heading', { name: 'Welkom, e2e-klant' })).toBeVisible();
});