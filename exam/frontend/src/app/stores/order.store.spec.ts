import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Order, OrderRequest } from '../models/order';
import { DeliveryService } from '../services/delivery.service';
import { OrderService } from '../services/order.service';
import { OrderStore } from './order.store';
 
const order: Order = {
  id: 1,
  customerId: 'jan',
  persons: 2,
  slotId: 7,
  address: { street: 'Elfde-Liniestraat', number: '24', postalCode: '3500', city: 'Hasselt' },
  status: 'CONFIRMED',
  createdAt: '2026-11-16T10:00:00',
  lines: [{ recipeId: 1, recipeName: 'Risotto' }]
};
 
const request: OrderRequest = { persons: 2, slotId: 7, address: order.address, recipeIds: [1] };
 
describe('OrderStore', () => {
  let store: InstanceType<typeof OrderStore>;
  const orderServiceMock = {
    findMine: vi.fn(() => of([order])),
    place: vi.fn(() => of(order)),
    cancel: vi.fn(() => of({ ...order, status: 'CANCELLED' }))
  };
  const deliveryServiceMock = {
    findSlots: vi.fn(() => of([{ id: 7, date: '2026-11-17', startTime: '17:00:00', endTime: '19:00:00', capacity: 5, booked: 1, freePlaces: 4 }]))
  };
 
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        OrderStore,
        { provide: OrderService, useValue: orderServiceMock },
        { provide: DeliveryService, useValue: deliveryServiceMock }
      ]
    });
    store = TestBed.inject(OrderStore);
  });
 
  afterEach(() => {
    vi.clearAllMocks();
  });
 
  it('toggleRecipe() should add and remove a recipe from the box', () => {
    store.toggleRecipe(1);
    store.toggleRecipe(2);
    expect(store.box()).toEqual([1, 2]);
    expect(store.boxSize()).toBe(2);
 
    store.toggleRecipe(1);
    expect(store.box()).toEqual([2]);
  });
 
  it('loadOrders() should fill the orders', () => {
    store.loadOrders();
 
    expect(store.orders()).toEqual([order]);
    expect(store.loading()).toBe(false);
  });
 
  it('loadSlots() should fill the slots', () => {
    store.loadSlots();
 
    expect(store.slots()[0].freePlaces).toBe(4);
  });
 
  it('place() should add the order, empty the box and call onSuccess', () => {
    const onSuccess = vi.fn();
    store.toggleRecipe(1);
 
    store.place({ order: request, onSuccess });
 
    expect(store.orders()[0]).toEqual(order);
    expect(store.box()).toEqual([]);
    expect(onSuccess).toHaveBeenCalled();
  });
 
  it('place() should show the 409 message of the backend and keep the box', () => {
    const onSuccess = vi.fn();
    orderServiceMock.place.mockReturnValueOnce(throwError(() => new HttpErrorResponse({
      status: 409,
      error: { code: 'INSUFFICIENT_STOCK', message: 'Onvoldoende Arborio' }
    })));
    store.toggleRecipe(1);
 
    store.place({ order: request, onSuccess });
 
    expect(store.error()).toBe('Onvoldoende Arborio');
    expect(store.box()).toEqual([1]);
    expect(onSuccess).not.toHaveBeenCalled();
  });

  it('place() should call onError when the backend refuses', () => {
    const onError = vi.fn();
    orderServiceMock.place.mockReturnValueOnce(throwError(() => new HttpErrorResponse({
      status: 409,
      error: { code: 'SLOT_FULL', message: 'Leverslot 7 is volzet' }
    })));

    store.place({ order: request, onSuccess: vi.fn(), onError });

    expect(onError).toHaveBeenCalled();
  });
 
  it('cancel() should replace the order with the cancelled one', () => {
    store.loadOrders();
 
    store.cancel(1);
 
    expect(orderServiceMock.cancel).toHaveBeenCalledWith(1);
    expect(store.orders()[0].status).toBe('CANCELLED');
  });
 
  it('cancel() should show an error when the backend refuses', () => {
    orderServiceMock.cancel.mockReturnValueOnce(throwError(() => new HttpErrorResponse({
      status: 409,
      error: { code: 'NOT_CANCELLABLE', message: 'Kan niet meer geannuleerd worden' }
    })));
 
    store.cancel(1);
 
    expect(store.error()).toBe('Kan niet meer geannuleerd worden');
  });
 
  it('reset() should empty the box and the orders', () => {
    store.loadOrders();
    store.toggleRecipe(1);
 
    store.reset();
 
    expect(store.box()).toEqual([]);
    expect(store.orders()).toEqual([]);
  });
});