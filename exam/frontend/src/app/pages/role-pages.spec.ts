import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { App } from '../app';
import { Recipe } from '../models/recipe';
import { AuthService } from '../services/auth.service';
import { DeliveryService } from '../services/delivery.service';
import { InventoryService } from '../services/inventory.service';
import { OrderService } from '../services/order.service';
import { RecipeService } from '../services/recipe.service';
import { Inventory } from './inventory/inventory';
import { Login } from './login/login';
import { MyRun } from './my-run/my-run';
import { OrderNew } from './order-new/order-new';
import { Recipes } from './recipes/recipes';
import { Welcome } from './welcome/welcome';

const recipe: Recipe = {
  id: 1, name: 'Risotto', description: 'Romig', prepTimeMinutes: 35, persons: 2, week: '2026-W46',
  allergens: ['LACTOSE'], ingredients: [{ ingredientId: 1, name: 'Arborio', unit: 'g', quantityPerPerson: 75 }]
};
const slot = { id: 7, date: '2026-11-17', startTime: '17:00:00', endTime: '19:00:00', capacity: 5, booked: 1, freePlaces: 4 };
const fullSlot = { id: 8, date: '2026-11-17', startTime: '19:00:00', endTime: '21:00:00', capacity: 5, booked: 5, freePlaces: 0 };
const run = { id: 3, slotId: 7, driverId: 'chauffeur', status: 'PLANNED' as const, stops: [{ orderId: 1, address: 'Elfde-Liniestraat 24', delivered: false }] };
const item = { id: 1, ingredientId: 4, ingredientName: 'Arborio', unit: 'g', quantityAvailable: 100, minimumLevel: 500, low: true };

const recipeServiceMock = {
  findByWeek: vi.fn(() => of([recipe])),
  findAll: vi.fn(() => of([recipe])),
  findIngredients: vi.fn(() => of([{ id: 1, name: 'Arborio', unit: 'g' }])),
  create: vi.fn(() => of({ ...recipe, id: 2 })),
  update: vi.fn(() => of(recipe)),
  createIngredient: vi.fn(() => of({ id: 2, name: 'Basilicum', unit: 'g' }))
};
const deliveryServiceMock = {
  findSlots: vi.fn(() => of([slot, fullSlot])),
  findMyRuns: vi.fn(() => of([run])),
  startRun: vi.fn(() => of({ ...run, status: 'IN_PROGRESS' as const })),
  markDelivered: vi.fn(() => of({ ...run, status: 'DONE' as const, stops: [{ ...run.stops[0], delivered: true }] }))
};
const inventoryServiceMock = {
  findAll: vi.fn(() => of([item])),
  replenish: vi.fn(() => of({ ...item, quantityAvailable: 600, low: false }))
};

function text(element: HTMLElement): string {
  return element.textContent ?? '';
}

function buttonWithText(root: HTMLElement, label: string): HTMLButtonElement {
  const buttons = Array.from(root.querySelectorAll('button'));
  return buttons.find((button) => text(button).includes(label)) as HTMLButtonElement;
}

describe('pages per rol', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        { provide: RecipeService, useValue: recipeServiceMock },
        { provide: DeliveryService, useValue: deliveryServiceMock },
        { provide: InventoryService, useValue: inventoryServiceMock },
        { provide: OrderService, useValue: { findMine: vi.fn(() => of([])) } }
      ]
    });
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it('Login should log in with the chosen role', async () => {
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    const username = root.querySelector('#username') as HTMLInputElement;
    username.value = 'mia';
    username.dispatchEvent(new Event('input'));
    (root.querySelectorAll('input[type=radio]')[1] as HTMLInputElement).click();
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    expect(TestBed.inject(AuthService).user()).toEqual({ id: 'mia', role: 'MEDEWERKER' });
  });

  it('App and Welcome should show the links of a medewerker', async () => {
    TestBed.inject(AuthService).login('mia', 'MEDEWERKER');
    const app = TestBed.createComponent(App);
    const welcome = TestBed.createComponent(Welcome);
    await app.whenStable();
    await welcome.whenStable();

    expect(text(app.nativeElement)).toContain('Voorraad');
    expect(text(app.nativeElement)).not.toContain('Mijn bestellingen');
    expect(text(welcome.nativeElement)).toContain('Recepten');
  });

  it('App should show Mijn rit for a chauffeur', async () => {
    TestBed.inject(AuthService).login('chauffeur', 'CHAUFFEUR');
    const app = TestBed.createComponent(App);
    await app.whenStable();

    expect(text(app.nativeElement)).toContain('Mijn rit');
    expect(text(app.nativeElement)).not.toContain('Weekmenu');
  });

  it('OrderNew should show the slots of a day as tiles and choose one', async () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
    const fixture = TestBed.createComponent(OrderNew);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    expect(text(root)).toContain('17:00 – 19:00');
    expect(text(root)).toContain('4 plaatsen vrij');
    expect(text(root)).toContain('Volzet');
    expect(buttonWithText(root, 'Volzet').disabled).toBe(true);

    buttonWithText(root, '4 plaatsen vrij').click();
    await fixture.whenStable();

    expect(text(root)).toContain('Leverslot:');
    expect((fixture.componentInstance as unknown as { form: { value: { slotId: number } } }).form.value.slotId).toBe(7);
  });

  it('Inventory should warn for low stock and replenish the chosen item', async () => {
    TestBed.inject(AuthService).login('mia', 'MEDEWERKER');
    const fixture = TestBed.createComponent(Inventory);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    expect(text(root)).toContain('1 ingrediënt(en) raken op');

    buttonWithText(root, 'Aanvullen').click();
    await fixture.whenStable();
    const input = root.querySelector('#quantity') as HTMLInputElement;
    input.value = '500';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();

    expect(text(root)).toContain('Nieuwe stock: 600 g');

    buttonWithText(root, 'Opslaan').click();

    expect(inventoryServiceMock.replenish).toHaveBeenCalledWith(4, 500);
  });

  it('Recipes should create a new recipe', async () => {
    TestBed.inject(AuthService).login('mia', 'MEDEWERKER');
    const fixture = TestBed.createComponent(Recipes);
    await fixture.whenStable();
    const page = fixture.componentInstance as unknown as {
      form: { patchValue(value: object): void };
      lines: { at(index: number): { patchValue(value: object): void } };
      save(): void;
    };

    page.form.patchValue({ name: 'Soep' });
    page.lines.at(0).patchValue({ ingredientId: 1, quantityPerPerson: 50 });
    page.save();

    expect(recipeServiceMock.create).toHaveBeenCalledWith(expect.objectContaining({
      name: 'Soep',
      ingredients: [{ ingredientId: 1, quantityPerPerson: 50 }]
    }));
  });

  it('Recipes should fill the form when editing and add an ingredient', async () => {
    TestBed.inject(AuthService).login('mia', 'MEDEWERKER');
    const fixture = TestBed.createComponent(Recipes);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    buttonWithText(root, 'Bewerken').click();
    await fixture.whenStable();
    (root.querySelector('input[aria-label=VIS]') as HTMLInputElement).click();
    buttonWithText(root, 'Opslaan').click();

    expect(text(root)).toContain('Recept bewerken');
    expect(recipeServiceMock.update).toHaveBeenCalledWith(1, expect.objectContaining({ name: 'Risotto', allergens: ['LACTOSE', 'VIS'] }));

    const ingredient = root.querySelector('#ingredient-name') as HTMLInputElement;
    ingredient.value = 'Basilicum';
    ingredient.dispatchEvent(new Event('input'));
    buttonWithText(root, 'Toevoegen').click();

    expect(recipeServiceMock.createIngredient).toHaveBeenCalledWith('Basilicum', 'g');
  });

  it('MyRun should start the run and mark a stop as delivered', async () => {
    TestBed.inject(AuthService).login('chauffeur', 'CHAUFFEUR');
    const fixture = TestBed.createComponent(MyRun);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    expect(text(root)).toContain('17:00 – 19:00');
    expect(buttonWithText(root, 'Markeer als geleverd').disabled).toBe(true);

    buttonWithText(root, 'Rit starten').click();
    await fixture.whenStable();
    buttonWithText(root, 'Markeer als geleverd').click();
    await fixture.whenStable();

    expect(deliveryServiceMock.startRun).toHaveBeenCalledWith(3);
    expect(deliveryServiceMock.markDelivered).toHaveBeenCalledWith(3, 1);
    expect(text(root)).toContain('1 van 1 geleverd');
  });
});
