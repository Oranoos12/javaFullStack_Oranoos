import { computed, inject } from '@angular/core';
import { tapResponse } from '@ngrx/operators';
import { patchState, signalStore, withComputed, withMethods, withState } from '@ngrx/signals';
import { rxMethod } from '@ngrx/signals/rxjs-interop';
import { concatMap, pipe, switchMap, tap } from 'rxjs';
import { StockItem } from '../models/stock';
import { errorMessage } from '../services/error-message';
import { InventoryService } from '../services/inventory.service';
import { replaceById } from './replace-by-id';

type InventoryState = {
  items: StockItem[];
  loading: boolean;
  error: string | null;
};

const initialState: InventoryState = {
  items: [],
  loading: false,
  error: null
};

export const InventoryStore = signalStore(
  { providedIn: 'root' },
  withState(initialState),
  withComputed((store) => ({
    lowItems: computed(() => store.items().filter((item) => item.low))
  })),
  withMethods((store, inventoryService = inject(InventoryService)) => ({
    reset(): void {
      patchState(store, initialState);
    },

    load: rxMethod<void>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap(() =>
          inventoryService.findAll().pipe(
            tapResponse({
              next: (items) => patchState(store, { items }),
              error: (error) => patchState(store, { error: errorMessage(error, 'De voorraad kon niet geladen worden.') }),
              finalize: () => patchState(store, { loading: false })
            })
          )
        )
      )
    ),

    replenish: rxMethod<{ ingredientId: number; quantity: number }>(
      pipe(
        tap(() => patchState(store, { error: null })),
        concatMap((input) =>
          inventoryService.replenish(input.ingredientId, input.quantity).pipe(
            tapResponse({
              next: (item) => patchState(store, { items: replaceById(store.items(), item) }),
              error: (error) => patchState(store, { error: errorMessage(error, 'Aanvullen is mislukt.') })
            })
          )
        )
      )
    )
  }))
);
