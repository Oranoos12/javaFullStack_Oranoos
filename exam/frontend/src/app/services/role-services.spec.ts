import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../environments/environment';
import { DeliveryService } from './delivery.service';
import { InventoryService } from './inventory.service';
import { RecipeService } from './recipe.service';

describe('HTTP services per rol', () => {
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('RecipeService should GET, POST and PUT recipes and ingredients', () => {
    const service = TestBed.inject(RecipeService);
    const recipe = { name: 'Soep', description: '', prepTimeMinutes: 10, persons: 2, week: '2026-W46', allergens: [], ingredients: [] };

    service.findAll().subscribe();
    service.create(recipe).subscribe();
    service.update(3, recipe).subscribe();
    service.findIngredients().subscribe();
    service.createIngredient('Arborio', 'g').subscribe();

    const requests = httpMock.match(() => true);
    expect(requests.map((request) => `${request.request.method} ${request.request.url}`)).toEqual([
      `GET ${environment.apiUrl}/recipes`,
      `POST ${environment.apiUrl}/recipes`,
      `PUT ${environment.apiUrl}/recipes/3`,
      `GET ${environment.apiUrl}/ingredients`,
      `POST ${environment.apiUrl}/ingredients`
    ]);
    expect(requests[4].request.body).toEqual({ name: 'Arborio', unit: 'g' });
    requests.forEach((request) => request.flush({}));
  });

  it('DeliveryService should call the run endpoints of the chauffeur', () => {
    const service = TestBed.inject(DeliveryService);

    service.findMyRuns().subscribe();
    service.startRun(2).subscribe();
    service.markDelivered(2, 9).subscribe();

    const requests = httpMock.match(() => true);
    expect(requests.map((request) => `${request.request.method} ${request.request.url}`)).toEqual([
      `GET ${environment.apiUrl}/delivery/runs/mine`,
      `POST ${environment.apiUrl}/delivery/runs/2/start`,
      `POST ${environment.apiUrl}/delivery/runs/2/stops/9/delivered`
    ]);
    requests.forEach((request) => request.flush({}));
  });

  it('InventoryService should GET the stock and POST the replenish quantity', () => {
    const service = TestBed.inject(InventoryService);

    service.findAll().subscribe();
    service.replenish(4, 500).subscribe();

    httpMock.expectOne(`${environment.apiUrl}/inventory`).flush([]);
    const replenish = httpMock.expectOne(`${environment.apiUrl}/inventory/4/replenish`);
    expect(replenish.request.body).toEqual({ quantity: 500 });
    replenish.flush({});
  });
});
