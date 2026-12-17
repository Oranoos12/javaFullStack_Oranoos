import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './services/auth.service';
import { DeliveryStore } from './stores/delivery.store';
import { InventoryStore } from './stores/inventory.store';
import { OrderStore } from './stores/order.store';
import { RecipeStore } from './stores/recipe.store';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html'
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly orderStore = inject(OrderStore);
  private readonly recipeStore = inject(RecipeStore);
  private readonly inventoryStore = inject(InventoryStore);
  private readonly deliveryStore = inject(DeliveryStore);

  protected logout(): void {
    this.auth.logout();
    this.orderStore.reset();
    this.recipeStore.reset();
    this.inventoryStore.reset();
    this.deliveryStore.reset();
    this.router.navigateByUrl('/login');
  }
}
