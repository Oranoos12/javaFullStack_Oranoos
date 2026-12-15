import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { StockItem } from '../models/stock';

@Injectable({ providedIn: 'root' })
export class InventoryService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/inventory`;

  findAll(): Observable<StockItem[]> {
    return this.http.get<StockItem[]>(this.baseUrl);
  }

  replenish(ingredientId: number, quantity: number): Observable<StockItem> {
    return this.http.post<StockItem>(`${this.baseUrl}/${ingredientId}/replenish`, { quantity });
  }
}
