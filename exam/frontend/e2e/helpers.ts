import { APIRequestContext, Page, expect } from '@playwright/test';
 
export const API_URL = process.env['API_URL'] ?? 'http://localhost:8080/api';
export const WEEK = '2026-W46';
 
const medewerker = { 'X-User-Role': 'MEDEWERKER', 'X-User-Id': 'e2e-medewerker' };
 
export async function createRecipeWithStock(request: APIRequestContext, name: string): Promise<void> {
  const ingredientResponse = await request.post(`${API_URL}/ingredients`, {
    headers: medewerker,
    data: { name: `${name} basis`, unit: 'g' }
  });
  expect(ingredientResponse.status()).toBe(201);
  const ingredient = await ingredientResponse.json();
 
  await expect(async () => {
    const replenish = await request.post(`${API_URL}/inventory/${ingredient.id}/replenish`, {
      headers: medewerker,
      data: { quantity: 10000 }
    });
    expect(replenish.status()).toBe(200);
  }).toPass({ timeout: 10000 });
 
  const recipeResponse = await request.post(`${API_URL}/recipes`, {
    headers: medewerker,
    data: {
      name,
      description: 'Recept uit de e2e-test',
      prepTimeMinutes: 20,
      persons: 2,
      week: WEEK,
      allergens: ['GLUTEN'],
      ingredients: [{ ingredientId: ingredient.id, quantityPerPerson: 100 }]
    }
  });
  expect(recipeResponse.status()).toBe(201);
}
 
export async function login(page: Page, username: string, role = 'KLANT'): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Gebruikersnaam').fill(username);
  await page.getByLabel(role).check();
  await page.getByRole('button', { name: 'Inloggen' }).click();
  await expect(page.getByRole('heading', { name: `Welkom, ${username}` })).toBeVisible();
}