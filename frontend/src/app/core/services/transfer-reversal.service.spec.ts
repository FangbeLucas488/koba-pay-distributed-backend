import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { API_ENDPOINTS, TRANSACTION } from '@/core/config/api-endpoints';
import { TransferReversalService } from './transfer-reversal.service';

const TRANSFER_REFERENCE = '3f0e7a52-5b1c-4f6e-9a3d-2f0c7e1b9d10';

describe('TransferReversalService', () => {
  let service: TransferReversalService;
  let httpController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TransferReversalService);
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    // Fails the test if an unexpected HTTP request was left unanswered.
    httpController.verify();
  });

  it('posts to the reversal endpoint of the given transfer, without any body', () => {
    let result: unknown;

    service.reverse(TRANSFER_REFERENCE).subscribe((transaction) => (result = transaction));

    const request = httpController.expectOne(API_ENDPOINTS.transfers.reversal(TRANSFER_REFERENCE));
    expect(request.request.method).toBe('POST');
    expect(request.request.url).toBe(`${TRANSACTION}/transfers/${TRANSFER_REFERENCE}/reversal`);
    expect(request.request.body).toBeNull();
    request.flush({ id: 202 });
    expect(result).toEqual({ id: 202 });
  });
});
