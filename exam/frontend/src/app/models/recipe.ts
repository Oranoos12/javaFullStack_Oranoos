export type Allergen = 'GLUTEN' | 'LACTOSE' | 'NOTEN' | 'VIS' | 'EI' | 'SOJA';

export interface RecipeIngredient {
  ingredientId: number;
  name: string;
  unit: string;
  quantityPerPerson: number;
}

export interface Recipe {
  id: number;
  name: string;
  description: string;
  prepTimeMinutes: number;
  persons: number;
  week: string;
  allergens: Allergen[];
  ingredients: RecipeIngredient[];
}

export const ALLERGENS: Allergen[] = ['GLUTEN', 'LACTOSE', 'NOTEN', 'VIS', 'EI', 'SOJA'];

export interface RecipeRequest {
  name: string;
  description: string;
  prepTimeMinutes: number;
  persons: number;
  week: string;
  allergens: Allergen[];
  ingredients: { ingredientId: number; quantityPerPerson: number }[];
}

export interface Ingredient {
  id: number;
  name: string;
  unit: string;
}
