import { inject } from '@angular/core';
import { tapResponse } from '@ngrx/operators';
import { patchState, signalStore, withMethods, withState } from '@ngrx/signals';
import { rxMethod } from '@ngrx/signals/rxjs-interop';
import { concatMap, pipe, switchMap, tap } from 'rxjs';
import { Ingredient, Recipe, RecipeRequest } from '../models/recipe';
import { errorMessage } from '../services/error-message';
import { RecipeService } from '../services/recipe.service';
import { replaceById } from './replace-by-id';

type RecipeState = {
  recipes: Recipe[];
  ingredients: Ingredient[];
  loading: boolean;
  error: string | null;
};

const initialState: RecipeState = {
  recipes: [],
  ingredients: [],
  loading: false,
  error: null
};

export const RecipeStore = signalStore(
  { providedIn: 'root' },
  withState(initialState),
  withMethods((store, recipeService = inject(RecipeService)) => ({
    reset(): void {
      patchState(store, initialState);
    },

    loadWeek: rxMethod<string>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap((week) =>
          recipeService.findByWeek(week).pipe(
            tapResponse({
              next: (recipes) => patchState(store, { recipes }),
              error: (error) => patchState(store, { error: errorMessage(error, 'Het weekmenu kon niet geladen worden.') }),
              finalize: () => patchState(store, { loading: false })
            })
          )
        )
      )
    ),

    loadAll: rxMethod<void>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap(() =>
          recipeService.findAll().pipe(
            tapResponse({
              next: (recipes) => patchState(store, { recipes }),
              error: (error) => patchState(store, { error: errorMessage(error, 'De recepten konden niet geladen worden.') }),
              finalize: () => patchState(store, { loading: false })
            })
          )
        )
      )
    ),

    loadIngredients: rxMethod<void>(
      pipe(
        switchMap(() =>
          recipeService.findIngredients().pipe(
            tapResponse({
              next: (ingredients) => patchState(store, { ingredients }),
              error: (error) => patchState(store, { error: errorMessage(error, 'De ingrediënten konden niet geladen worden.') })
            })
          )
        )
      )
    ),

    save: rxMethod<{ id: number | null; recipe: RecipeRequest; onSuccess: () => void }>(
      pipe(
        tap(() => patchState(store, { error: null })),
        concatMap((input) => {
          const request = input.id === null
            ? recipeService.create(input.recipe)
            : recipeService.update(input.id, input.recipe);
          return request.pipe(
            tapResponse({
              next: (saved) => {
                patchState(store, { recipes: replaceById(store.recipes(), saved) });
                input.onSuccess();
              },
              error: (error) => patchState(store, { error: errorMessage(error, 'Het recept kon niet opgeslagen worden.') })
            })
          );
        })
      )
    ),

    createIngredient: rxMethod<{ name: string; unit: string; onSuccess: () => void }>(
      pipe(
        tap(() => patchState(store, { error: null })),
        concatMap((input) =>
          recipeService.createIngredient(input.name, input.unit).pipe(
            tapResponse({
              next: (ingredient) => {
                patchState(store, { ingredients: [...store.ingredients(), ingredient] });
                input.onSuccess();
              },
              error: (error) => patchState(store, { error: errorMessage(error, 'Het ingrediënt kon niet aangemaakt worden.') })
            })
          )
        )
      )
    )
  }))
);
