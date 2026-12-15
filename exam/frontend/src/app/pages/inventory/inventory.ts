import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { StockItem } from '../../models/stock';
import { InventoryStore } from '../../stores/inventory.store';

@Component({
  selector: 'app-inventory',
  imports: [RouterLink],
  templateUrl: './inventory.html'
})
export class Inventory implements OnInit {
  protected readonly store = inject(InventoryStore);
  protected readonly selected = signal<StockItem | null>(null);
  protected readonly quantity = signal(1000);

  protected readonly lowNames = computed(() =>
    this.store.lowItems().map((item) => item.ingredientName).join(', ')
  );

  ngOnInit(): void {
    this.store.load();
  }

  protected select(item: StockItem): void {
    this.selected.set(item);
    this.quantity.set(1000);
  }

  protected setQuantity(value: string): void {
    this.quantity.set(Number(value));
  }

  protected cancel(): void {
    this.selected.set(null);
  }

  protected save(): void {
    const item = this.selected();
    if (item && this.quantity() > 0) {
      this.store.replenish({ ingredientId: item.ingredientId, quantity: this.quantity() });
      this.selected.set(null);
    }
  }
}
