import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { Transaction } from '@/core/models/transaction.model';

/** Back-office: cancels a transfer that was sent to the wrong person. */
@Injectable({ providedIn: 'root' })
export class TransferReversalService {
  private readonly http = inject(HttpClient);

  /**
   * Takes the money back from the recipient and refunds the sender.
   * Returns the refund transaction seen by the sender.
   */
  reverse(transferReference: string): Observable<Transaction> {
    return this.http.post<Transaction>(API_ENDPOINTS.transfers.reversal(transferReference), null);
  }
}
