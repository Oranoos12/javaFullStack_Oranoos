import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { App } from '../app';
import { Order } from '../models/order';
import { Recipe } from '../models/recipe';
import { AuthService } from '../services/auth.service';
import { DeliveryService } from '../services/delivery.service';
import { OrderService } from '../services/order.service';
import { RecipeService } from '../services/recipe.service';
import { Login } from './login/login';
import { OrderNew } from './order-new/order-new';
import { Orders } from './orders/orders';
import { Weekmenu } from './weekmenu/weekmenu';
import { Welcome } from './welcome/welcome';
 
const recipe: Recipe = {
  id: 1, name: 'Risotto', description: 'Romig', prepTimeMinutes: 35, persons: 2, week: '2026-W46',
  allergens: ['LACTOSE'], ingredients: [{ ingredientId: 1, name: 'Arborio', unit: 'g', quantityPerPerson: 75 }]
};
 
const order: Order = {
  id: 4, customerId: 'jan', persons: 2, slotId: 7,
  address: { street: 'Elfde-Liniestraat', number: '24', postalCode: '3500', city: 'Hasselt' },
  status: 'DELIVERED', createdAt: '2026-11-16T10:00:00', lines: [{ recipeId: 1, recipeName: 'Risotto' }]
};
 
const recipeServiceMock = {
  findByWeek: vi.fn(() => of([recipe]))
};
const orderServiceMock = {
  findMine: vi.fn(() => of([order])),
  place: vi.fn(() => of(order)),
  cancel: vi.fn(() => of(order))
};
const deliveryServiceMock = {
  findSlots: vi.fn(() => of([{ id: 7, date: '2026-11-17', startTime: '17:00:00', endTime: '19:00:00', capacity: 5, booked: 1, freePlaces: 4 }]))
};
 
function text(element: HTMLElement): string {
  return element.textContent ?? '';
}
 
function setValue(root: HTMLElement, selector: string, value: string): void {
  const input = root.querySelector(selector) as HTMLInputElement;
  input.value = value;
  input.dispatchEvent(new Event('input'));
}
 
describe('pages', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        { provide: RecipeService, useValue: recipeServiceMock },
        { provide: OrderService, useValue: orderServiceMock },
        { provide: DeliveryService, useValue: deliveryServiceMock }
      ]
    });
  });
 
  afterEach(() => {
    vi.clearAllMocks();
  });
 
  it('Login should log in as klant and go to the welcome page', async () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigateByUrl');
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    setValue(root, '#username', 'jan');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
 
    expect(TestBed.inject(AuthService).user()).toEqual({ id: 'jan', role: 'KLANT' });
    expect(navigate).toHaveBeenCalledWith('/');
  });
 
  it('Login should show an error when the username is empty', async () => {
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
 
    expect(text(root)).toContain('Gebruikersnaam is verplicht');
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
  });
 
  it('App and Welcome should show the links of a klant', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const app = TestBed.createComponent(App);
    const welcome = TestBed.createComponent(Welcome);
    await app.whenStable();
    await welcome.whenStable();
 
    expect(text(app.nativeElement)).toContain('Mijn bestellingen');
    expect(text(app.nativeElement)).toContain('jan · KLANT');
    expect(text(welcome.nativeElement)).toContain('Welkom, jan');
  });
 
  it('App logout should clear the user and go to /login', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    const app = TestBed.createComponent(App);
    await app.whenStable();
 
    (app.nativeElement.querySelector('.header-right button') as HTMLButtonElement).click();
 
    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith('/login');
  });
 
  it('Weekmenu should show recipes and add one to the box', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const fixture = TestBed.createComponent(Weekmenu);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    expect(recipeServiceMock.findByWeek).toHaveBeenCalledWith('2026-W46');
    expect(text(root)).toContain('Risotto');
    expect(text(root)).toContain('LACTOSE');
 
    (root.querySelector('article button') as HTMLButtonElement).click();
    await fixture.whenStable();
 
    expect(text(root)).toContain('In box ✓');
    expect(text(root)).toContain('1 recept(en) gekozen');
  });
 
  it('OrderNew should place the order with the chosen slot and address', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    const fixture = TestBed.createComponent(OrderNew);
    await fixture.whenStable();
 
    const page = fixture.componentInstance as unknown as {
      orderStore: { toggleRecipe(id: number): void };
      form: { setValue(value: object): void };
      onSubmit(): void;
    };
    page.orderStore.toggleRecipe(1);
    page.form.setValue({ persons: 2, slotId: 7, street: 'Elfde-Liniestraat', number: '24', postalCode: '3500', city: 'Hasselt' });
    page.onSubmit();
 
    expect(orderServiceMock.place).toHaveBeenCalledWith({
      persons: 2,
      slotId: 7,
      address: { street: 'Elfde-Liniestraat', number: '24', postalCode: '3500', city: 'Hasselt' },
      recipeIds: [1]
    });
    expect(navigate).toHaveBeenCalledWith('/bestellingen');
  });
 
  it('OrderNew should not place an order when the form is invalid', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const fixture = TestBed.createComponent(OrderNew);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
 
    expect(orderServiceMock.place).not.toHaveBeenCalled();
    expect(text(root)).toContain('Je box is leeg');
  });
 
  it('Orders should list orders and disable cancel for a delivered order', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const fixture = TestBed.createComponent(Orders);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    expect(text(root)).toContain('#4');
    expect(text(root)).toContain('DELIVERED');
    expect((root.querySelector('tbody button') as HTMLButtonElement).disabled).toBe(true);
  });
 
  it('Orders should cancel a confirmed order', async () => {
    orderServiceMock.findMine.mockReturnValueOnce(of([{ ...order, status: 'CONFIRMED' }]));
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const fixture = TestBed.createComponent(Orders);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
 
    (root.querySelector('tbody button') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(text(root)).toContain('Bestelling #4 annuleren?');
    expect(orderServiceMock.cancel).not.toHaveBeenCalled();
 
    const buttons = Array.from(root.querySelectorAll('tbody button')) as HTMLButtonElement[];
    buttons.find((button) => button.textContent?.includes('Ja, annuleren'))!.click();
 
    expect(orderServiceMock.cancel).toHaveBeenCalledWith(4);
  });
});