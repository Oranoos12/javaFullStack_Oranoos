import { expect, test } from './fixtures';
import { createRecipeWithStock, login } from './helpers';
 
test('US1 + US2 + US3 + US6: a klant orders a box and cancels it', async ({ page, request }) => {
  const recipeName = `E2E-recept ${Date.now()}`;
  await createRecipeWithStock(request, recipeName);
  const customer = `klant-${Date.now()}`;
 
  await login(page, customer);
 
  await page.getByRole('link', { name: 'Weekmenu' }).first().click();
  const card = page.getByRole('article', { name: recipeName });
  await expect(card).toBeVisible();
  await card.getByRole('button', { name: 'Toevoegen aan box' }).click();
  await expect(card.getByRole('button', { name: 'In box ✓' })).toBeVisible();
 
  await page.getByRole('link', { name: 'Verder naar bestellen' }).click();
  await expect(page.getByText(recipeName)).toBeVisible();
  await page.getByLabel('Straat').fill('Elfde-Liniestraat');
  await page.getByLabel('Nr.').fill('24');
  await page.getByLabel('Postcode').fill('3500');
  await page.getByLabel('Gemeente').fill('Hasselt');
  await page.getByRole('group', { name: 'Kies een leverslot' }).getByRole('button', { name: /plaatsen vrij/ }).first().click();
  await page.getByRole('button', { name: 'Bestelling plaatsen' }).click();
 
  await expect(page).toHaveURL(/\/bestellingen/, { timeout: 15000 });
  const row = page.getByRole('row', { name: new RegExp(recipeName) });
  await expect(row.getByText('CONFIRMED')).toBeVisible();
 
  await row.getByRole('button', { name: /Annuleer bestelling/ }).click();
  await row.getByRole('button', { name: 'Ja, annuleren' }).click();
  await expect(row.getByText('CANCELLED')).toBeVisible();
  await expect(row.getByRole('button', { name: /Annuleer bestelling/ })).toBeDisabled();
});