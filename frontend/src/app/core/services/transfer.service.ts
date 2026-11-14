import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { Transaction, TransferPayload } from '@/core/models/transaction.model';

/** Client-side money transfers between KobaPay users. */
@Injectable({ providedIn: 'root' })
export class TransferService {
  private readonly http = inject(HttpClient);

  /** Returns the sender-side transaction (a withdrawal carrying the recipient as counterparty). */
  send(payload: TransferPayload): Observable<Transaction> {
    return this.http.post<Transaction>(API_ENDPOINTS.transfers.collection, payload);
  }
}
