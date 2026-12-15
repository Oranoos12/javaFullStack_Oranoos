import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Run, Slot } from '../models/delivery';

@Injectable({ providedIn: 'root' })
export class DeliveryService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/delivery`;

  findSlots(): Observable<Slot[]> {
    return this.http.get<Slot[]>(`${this.baseUrl}/slots`);
  }

  findMyRuns(): Observable<Run[]> {
    return this.http.get<Run[]>(`${this.baseUrl}/runs/mine`);
  }

  startRun(runId: number): Observable<Run> {
    return this.http.post<Run>(`${this.baseUrl}/runs/${runId}/start`, {});
  }

  markDelivered(runId: number, orderId: number): Observable<Run> {
    return this.http.post<Run>(`${this.baseUrl}/runs/${runId}/stops/${orderId}/delivered`, {});
  }
}
