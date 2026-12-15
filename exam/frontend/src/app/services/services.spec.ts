import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { DeliveryService } from './delivery.service';
import { errorMessage } from './error-message';
import { OrderService } from './order.service';
import { RecipeService } from './recipe.service';
 
describe('HTTP services', () => {
  let httpMock: HttpTestingController;
 
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });
 
  afterEach(() => {
    httpMock.verify();
  });
 
  it('RecipeService.findByWeek() should GET /recipes with the week as query param', () => {
    TestBed.inject(RecipeService).findByWeek('2026-W46').subscribe();
 
    const request = httpMock.expectOne(`${environment.apiUrl}/recipes?week=2026-W46`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
 
  it('OrderService.findMine() should GET /orders', () => {
    TestBed.inject(OrderService).findMine().subscribe();
 
    const request = httpMock.expectOne(`${environment.apiUrl}/orders`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
 
  it('OrderService.place() should POST the order request', () => {
    const order = {
      persons: 2,
      slotId: 7,
      address: { street: 'Elfde-Liniestraat', number: '24', postalCode: '3500', city: 'Hasselt' },
      recipeIds: [1]
    };
 
    TestBed.inject(OrderService).place(order).subscribe();
 
    const request = httpMock.expectOne(`${environment.apiUrl}/orders`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(order);
    request.flush({});
  });
 
  it('OrderService.cancel() should POST /orders/{id}/cancel', () => {
    TestBed.inject(OrderService).cancel(5).subscribe();
 
    const request = httpMock.expectOne(`${environment.apiUrl}/orders/5/cancel`);
    expect(request.request.method).toBe('POST');
    request.flush({});
  });
 
  it('DeliveryService.findSlots() should GET /delivery/slots', () => {
    TestBed.inject(DeliveryService).findSlots().subscribe();
 
    const request = httpMock.expectOne(`${environment.apiUrl}/delivery/slots`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
});
 
describe('errorMessage', () => {
  it('should return the message from the backend error body', () => {
    const error = new HttpErrorResponse({ status: 409, error: { code: 'INSUFFICIENT_STOCK', message: 'Onvoldoende Arborio' } });
 
    expect(errorMessage(error, 'fallback')).toBe('Onvoldoende Arborio');
  });
 
  it('should explain when the server cannot be reached', () => {
    const error = new HttpErrorResponse({ status: 0 });
 
    expect(errorMessage(error, 'fallback')).toContain('niet bereikbaar');
  });
 
  it('should use the fallback for other errors', () => {
    expect(errorMessage(new Error('boom'), 'fallback')).toBe('fallback');
  });
});