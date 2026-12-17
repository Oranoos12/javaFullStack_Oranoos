import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Recipe } from '../models/recipe';
import { DeliveryService } from '../services/delivery.service';
import { InventoryService } from '../services/inventory.service';
import { RecipeService } from '../services/recipe.service';
import { DeliveryStore } from './delivery.store';
import { InventoryStore } from './inventory.store';
import { RecipeStore } from './recipe.store';

const recipe: Recipe = {
  id: 1, name: 'Risotto', description: 'Romig', prepTimeMinutes: 35, persons: 2, week: '2026-W46',
  allergens: ['LACTOSE'], ingredients: [{ ingredientId: 1, name: 'Arborio', unit: 'g', quantityPerPerson: 75 }]
};

describe('RecipeStore beheer', () => {
  let store: InstanceType<typeof RecipeStore>;
  const recipeServiceMock = {
    findAll: vi.fn(() => of([recipe])),
    findIngredients: vi.fn(() => of([{ id: 1, name: 'Arborio', unit: 'g' }])),
    create: vi.fn(() => of({ ...recipe, id: 2, name: 'Soep' })),
    update: vi.fn(() => of({ ...recipe, name: 'Risotto deluxe' })),
    createIngredient: vi.fn(() => of({ id: 2, name: 'Basilicum', unit: 'g' }))
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [RecipeStore, { provide: RecipeService, useValue: recipeServiceMock }] });
    store = TestBed.inject(RecipeStore);
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it('save() without id should create, with id should update', () => {
    const onSuccess = vi.fn();
    store.loadAll();

    store.save({ id: null, recipe: { ...recipe }, onSuccess });
    store.save({ id: 1, recipe: { ...recipe }, onSuccess });

    expect(recipeServiceMock.create).toHaveBeenCalled();
    expect(recipeServiceMock.update).toHaveBeenCalledWith(1, expect.anything());
    expect(store.recipes().length).toBe(2);
    expect(store.recipes()[0].name).toBe('Risotto deluxe');
    expect(onSuccess).toHaveBeenCalledTimes(2);
  });

  it('loadIngredients() and createIngredient() should keep the ingredient list', () => {
    const onSuccess = vi.fn();
    store.loadIngredients();
    store.createIngredient({ name: 'Basilicum', unit: 'g', onSuccess });

    expect(store.ingredients().length).toBe(2);
    expect(onSuccess).toHaveBeenCalled();
  });

  it('reset() should empty the store', () => {
    store.loadIngredients();

    store.reset();

    expect(store.ingredients()).toEqual([]);
  });
});

describe('InventoryStore', () => {
  let store: InstanceType<typeof InventoryStore>;
  const item = { id: 1, ingredientId: 1, ingredientName: 'Arborio', unit: 'g', quantityAvailable: 100, minimumLevel: 500, low: true };
  const inventoryServiceMock = {
    findAll: vi.fn(() => of([item])),
    replenish: vi.fn(() => of({ ...item, quantityAvailable: 1000, low: false }))
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [InventoryStore, { provide: InventoryService, useValue: inventoryServiceMock }] });
    store = TestBed.inject(InventoryStore);
  });

  it('load() should fill items and compute the low items', () => {
    store.load();

    expect(store.lowItems().length).toBe(1);
  });

  it('replenish() should replace the item', () => {
    store.load();

    store.replenish({ ingredientId: 1, quantity: 900 });

    expect(store.items()[0].quantityAvailable).toBe(1000);
    expect(store.lowItems().length).toBe(0);
  });

  it('reset() should empty the store', () => {
    store.load();

    store.reset();

    expect(store.items()).toEqual([]);
  });
});

describe('DeliveryStore', () => {
  let store: InstanceType<typeof DeliveryStore>;
  const run = { id: 3, slotId: 7, driverId: 'chauffeur', status: 'PLANNED' as const, stops: [{ orderId: 1, address: 'adres', delivered: false }] };
  const deliveryServiceMock = {
    findSlots: vi.fn(() => of([{ id: 7, date: '2026-11-17', startTime: '17:00:00', endTime: '19:00:00', capacity: 5, booked: 1, freePlaces: 4 }])),
    findMyRuns: vi.fn(() => of([run])),
    startRun: vi.fn(() => of({ ...run, status: 'IN_PROGRESS' as const })),
    markDelivered: vi.fn(() => of({ ...run, status: 'DONE' as const, stops: [{ orderId: 1, address: 'adres', delivered: true }] }))
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [DeliveryStore, { provide: DeliveryService, useValue: deliveryServiceMock }] });
    store = TestBed.inject(DeliveryStore);
  });

  it('load(), start() and deliver() should keep the run up to date', () => {
    store.load();
    store.loadSlots();
    expect(store.slots().length).toBe(1);

    store.start(3);
    expect(store.runs()[0].status).toBe('IN_PROGRESS');

    store.deliver({ runId: 3, orderId: 1 });
    expect(store.runs()[0].stops[0].delivered).toBe(true);

    store.reset();
    expect(store.runs()).toEqual([]);
  });
});
