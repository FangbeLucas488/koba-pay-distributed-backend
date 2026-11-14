import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { MyTransactionPayload, Transaction } from '@/core/models/transaction.model';

/** Client balance operations routed through transaction management. */
@Injectable({ providedIn: 'root' })
export class WalletService {
  private readonly http = inject(HttpClient);

  /** Performs a deposit or withdrawal on the authenticated user's wallet. */
  operate(payload: MyTransactionPayload): Observable<Transaction> {
    return this.http.post<Transaction>(API_ENDPOINTS.transactions.me, payload);
  }
}
