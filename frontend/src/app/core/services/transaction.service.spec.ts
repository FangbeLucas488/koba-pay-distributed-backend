import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AdminTransactionPayload, Transaction } from '@/core/models/transaction.model';
import { TransactionService } from './transaction.service';

const TRANSACTION: Transaction = {
  id: 12,
  reference: 'transaction-12',
  type: 'DEPOSIT',
  status: 'SUCCESS',
  amount: 2_500,
  balanceAfter: 7_500,
  walletId: 3,
  description: null,
  counterparty: null,
  transferReference: null,
  reversedAt: null,
  reversalOfTransferReference: null,
  createdAt: '2026-10-28T10:00:00Z',
  ownerName: 'Awa Kone',
};

describe('TransactionService', () => {
  let service: TransactionService;
  let httpController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TransactionService);
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpController.verify());

  it('creates a transaction with the provided payload', () => {
    const payload: AdminTransactionPayload = { walletId: 3, type: 'DEPOSIT', amount: 2_500 };
    let result: Transaction | undefined;

    service.create(payload).subscribe((transaction) => (result = transaction));

    const request = httpController.expectOne(API_ENDPOINTS.transactions.collection);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(payload);
    request.flush(TRANSACTION);
    expect(result).toEqual(TRANSACTION);
  });

  it('deletes the transaction with the given ID', () => {
    service.delete(12).subscribe();

    const request = httpController.expectOne(API_ENDPOINTS.transactions.byId(12));
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
  });
});
