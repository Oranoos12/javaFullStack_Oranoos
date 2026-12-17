import { inject } from '@angular/core';
import { tapResponse } from '@ngrx/operators';
import { patchState, signalStore, withMethods, withState } from '@ngrx/signals';
import { rxMethod } from '@ngrx/signals/rxjs-interop';
import { concatMap, pipe, switchMap, tap } from 'rxjs';
import { Run, Slot } from '../models/delivery';
import { DeliveryService } from '../services/delivery.service';
import { errorMessage } from '../services/error-message';
import { replaceById } from './replace-by-id';

type DeliveryState = {
  runs: Run[];
  slots: Slot[];
  loading: boolean;
  error: string | null;
};

const initialState: DeliveryState = {
  runs: [],
  slots: [],
  loading: false,
  error: null
};

export const DeliveryStore = signalStore(
  { providedIn: 'root' },
  withState(initialState),
  withMethods((store, deliveryService = inject(DeliveryService)) => ({
    reset(): void {
      patchState(store, initialState);
    },

    load: rxMethod<void>(
      pipe(
        tap(() => patchState(store, { loading: true, error: null })),
        switchMap(() =>
          deliveryService.findMyRuns().pipe(
            tapResponse({
              next: (runs) => patchState(store, { runs }),
              error: (error) => patchState(store, { error: errorMessage(error, 'Je ritten konden niet geladen worden.') }),
              finalize: () => patchState(store, { loading: false })
            })
          )
        )
      )
    ),

    loadSlots: rxMethod<void>(
      pipe(
        switchMap(() =>
          deliveryService.findSlots().pipe(
            tapResponse({
              next: (slots) => patchState(store, { slots }),
              error: (error) => patchState(store, { error: errorMessage(error, 'De leverslots konden niet geladen worden.') })
            })
          )
        )
      )
    ),

    start: rxMethod<number>(
      pipe(
        concatMap((runId) =>
          deliveryService.startRun(runId).pipe(
            tapResponse({
              next: (run) => patchState(store, { runs: replaceById(store.runs(), run) }),
              error: (error) => patchState(store, { error: errorMessage(error, 'De rit kon niet gestart worden.') })
            })
          )
        )
      )
    ),

    deliver: rxMethod<{ runId: number; orderId: number }>(
      pipe(
        concatMap((input) =>
          deliveryService.markDelivered(input.runId, input.orderId).pipe(
            tapResponse({
              next: (run) => patchState(store, { runs: replaceById(store.runs(), run) }),
              error: (error) => patchState(store, { error: errorMessage(error, 'Markeren als geleverd is mislukt.') })
            })
          )
        )
      )
    )
  }))
);
