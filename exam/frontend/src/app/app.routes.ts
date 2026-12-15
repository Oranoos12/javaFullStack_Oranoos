import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './guards/auth.guard';
import { Inventory } from './pages/inventory/inventory';
import { Login } from './pages/login/login';
import { MyRun } from './pages/my-run/my-run';
import { OrderNew } from './pages/order-new/order-new';
import { Orders } from './pages/orders/orders';
import { Recipes } from './pages/recipes/recipes';
import { Weekmenu } from './pages/weekmenu/weekmenu';
import { Welcome } from './pages/welcome/welcome';

export const routes: Routes = [
  { path: 'login', component: Login },
  { path: '', pathMatch: 'full', component: Welcome, canActivate: [authGuard] },
  { path: 'weekmenu', component: Weekmenu, canActivate: [authGuard] },
  { path: 'bestellen', component: OrderNew, canActivate: [authGuard, roleGuard], data: { role: 'KLANT' } },
  { path: 'bestellingen', component: Orders, canActivate: [authGuard, roleGuard], data: { role: 'KLANT' } },
  { path: 'voorraad', component: Inventory, canActivate: [authGuard, roleGuard], data: { role: 'MEDEWERKER' } },
  { path: 'recepten', component: Recipes, canActivate: [authGuard, roleGuard], data: { role: 'MEDEWERKER' } },
  { path: 'mijn-rit', component: MyRun, canActivate: [authGuard, roleGuard], data: { role: 'CHAUFFEUR' } },
  { path: '**', redirectTo: '' }
];
