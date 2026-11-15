import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AdminTransactionPayload, Transaction } from '@/core/models/transaction.model';

/** Back-office write operations on transactions. */
@Injectable({ providedIn: 'root' })
export class TransactionService {
  private readonly http = inject(HttpClient);

  create(payload: AdminTransactionPayload): Observable<Transaction> {
    return this.http.post<Transaction>(API_ENDPOINTS.transactions.collection, payload);
  }

  delete(transactionId: number): Observable<void> {
    return this.http.delete<void>(API_ENDPOINTS.transactions.byId(transactionId));
  }
}
