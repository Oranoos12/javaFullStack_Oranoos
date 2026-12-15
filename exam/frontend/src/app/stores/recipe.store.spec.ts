import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Recipe } from '../models/recipe';
import { RecipeService } from '../services/recipe.service';
import { RecipeStore } from './recipe.store';
import { replaceById } from './replace-by-id';
 
const recipe: Recipe = {
  id: 1, name: 'Risotto', description: 'Romig', prepTimeMinutes: 35, persons: 2, week: '2026-W46',
  allergens: ['LACTOSE'], ingredients: [{ ingredientId: 1, name: 'Arborio', unit: 'g', quantityPerPerson: 75 }]
};
 
describe('RecipeStore', () => {
  let store: InstanceType<typeof RecipeStore>;
  const recipeServiceMock = {
    findByWeek: vi.fn(() => of([recipe]))
  };
 
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [RecipeStore, { provide: RecipeService, useValue: recipeServiceMock }] });
    store = TestBed.inject(RecipeStore);
  });
 
  afterEach(() => {
    vi.clearAllMocks();
  });
 
  it('loadWeek() should load the recipes of that week', () => {
    store.loadWeek('2026-W46');
 
    expect(recipeServiceMock.findByWeek).toHaveBeenCalledWith('2026-W46');
    expect(store.recipes()).toEqual([recipe]);
    expect(store.loading()).toBe(false);
  });
 
  it('loadWeek() should show an error when loading fails', () => {
    recipeServiceMock.findByWeek.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 500 })));
 
    store.loadWeek('2026-W46');
 
    expect(store.error()).toBe('Het weekmenu kon niet geladen worden.');
    expect(store.loading()).toBe(false);
  });
});
 
describe('replaceById', () => {
  it('should replace an existing item and add a new one', () => {
    const list = [{ id: 1, name: 'a' }, { id: 2, name: 'b' }];
 
    expect(replaceById(list, { id: 2, name: 'B' })).toEqual([{ id: 1, name: 'a' }, { id: 2, name: 'B' }]);
    expect(replaceById(list, { id: 3, name: 'c' }).length).toBe(3);
  });
});
