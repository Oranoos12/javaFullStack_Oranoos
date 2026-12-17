import { expect, test } from './fixtures';
import { login } from './helpers';

test('US4: a medewerker adds an ingredient and replenishes the stock', async ({ page }) => {
  const ingredient = `E2E-ingredient ${Date.now()}`;
  await login(page, 'e2e-medewerker', 'MEDEWERKER');

  await page.getByRole('link', { name: 'Recepten' }).first().click();
  await page.locator('#ingredient-name').fill(ingredient);
  await page.getByRole('button', { name: 'Toevoegen' }).click();
  await expect(page.locator('#ingredient-name')).toHaveValue('');

  await page.getByRole('link', { name: 'Voorraad' }).first().click();
  const row = page.getByRole('row', { name: new RegExp(ingredient) });
  await expect(async () => {
    await page.reload();
    await expect(row).toBeVisible({ timeout: 1000 });
  }).toPass({ timeout: 15000 });
  await expect(row.getByText('Raakt op')).toBeVisible();

  await row.getByRole('button', { name: `Vul ${ingredient} aan` }).click();
  await page.getByLabel(/Hoeveelheid toevoegen/).fill('1000');
  await page.getByRole('button', { name: 'Opslaan' }).click();
  await expect(row.getByText('1000')).toBeVisible();
  await expect(row.getByText('OK')).toBeVisible();
});

test('a klant cannot open a medewerker page', async ({ page }) => {
  await login(page, 'e2e-klant');

  await page.goto('/voorraad');

  await expect(page.getByRole('heading', { name: 'Welkom, e2e-klant' })).toBeVisible();
});
