import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Run } from '../../models/delivery';
import { DeliveryStore } from '../../stores/delivery.store';

@Component({
  selector: 'app-my-run',
  imports: [RouterLink],
  templateUrl: './my-run.html'
})
export class MyRun implements OnInit {
  protected readonly store = inject(DeliveryStore);

  ngOnInit(): void {
    this.store.load();
    this.store.loadSlots();
  }

  protected slotLabel(run: Run): string {
    const slot = this.store.slots().find((item) => item.id === run.slotId);
    if (!slot) {
      return 'Leverslot ' + run.slotId;
    }
    const day = new Date(slot.date).toLocaleDateString('nl-BE', { weekday: 'short', day: 'numeric', month: 'short' });
    return `${day} · ${slot.startTime.slice(0, 5)} – ${slot.endTime.slice(0, 5)}`;
  }

  protected deliveredCount(run: Run): number {
    let count = 0;
    for (const stop of run.stops) {
      if (stop.delivered) {
        count++;
      }
    }
    return count;
  }

  protected start(runId: number): void {
    this.store.start(runId);
  }

  protected deliver(runId: number, orderId: number): void {
    this.store.deliver({ runId, orderId });
  }
}
