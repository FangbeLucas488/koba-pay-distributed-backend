import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { MyTransactions } from './my-transactions';

// ---------------------------------------------------------------------------
// Test data
// ---------------------------------------------------------------------------

const USER_ID = 7;

/** Must match the constant in `my-transactions.ts`. */
const EXPECTED_PAGE_SIZE = 10;

const TRANSACTIONS_URL = API_ENDPOINTS.transactions.me;

let transactionIdCounter = 0;

function buildTransaction(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  transactionIdCounter += 1;
  return {
    id: transactionIdCounter,
    reference: `123e4567-e89b-12d3-a456-426614174${String(transactionIdCounter).padStart(3, '0')}`,
    type: 'DEPOSIT',
    status: 'SUCCESS',
    amount: 1_000,
    balanceAfter: 50_000,
    walletId: 42,
    description: null,
    counterparty: null,
    transferReference: null,
    reversedAt: null,
    reversalOfTransferReference: null,
    createdAt: new Date(2026, 9, 19, 10, 0, 0).toISOString(),
    ownerName: 'Yoann Kouassi',
    ...overrides,
  };
}

function buildPage(
  transactions: Record<string, unknown>[],
  pageNumber = 0,
  totalElements = transactions.length,
): Record<string, unknown> {
  return {
    content: transactions,
    page: pageNumber,
    size: EXPECTED_PAGE_SIZE,
    totalElements,
    totalPages: Math.max(1, Math.ceil(totalElements / EXPECTED_PAGE_SIZE)),
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('MyTransactions', () => {
  let fixture: ComponentFixture<MyTransactions>;
  let component: MyTransactions;
  let httpController: HttpTestingController;
  let currentUser: WritableSignal<{ id: number } | null>;

  // ----- Helpers -----------------------------------------------------------

  function settle(): void {
    fixture.detectChanges();
    TestBed.tick();
  }

  function openPage(): void {
    fixture = TestBed.createComponent(MyTransactions);
    component = fixture.componentInstance;
    settle();
  }

  function expectTransactionsRequest(): TestRequest {
    return httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
  }

  async function respondWithTransactionsPage(
    transactions: Record<string, unknown>[],
    pageNumber = 0,
    totalElements = transactions.length,
  ): Promise<void> {
    expectTransactionsRequest().flush(buildPage(transactions, pageNumber, totalElements));
    await fixture.whenStable();
    settle();
  }

  async function openPageAndLoad(
    transactions: Record<string, unknown>[] = [],
    totalElements = transactions.length,
  ): Promise<void> {
    openPage();
    await respondWithTransactionsPage(transactions, 0, totalElements);
  }

  beforeEach(() => {
    currentUser = signal<{ id: number } | null>({ id: USER_ID });

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { currentUser } },
      ],
    });

    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpController.verify();
  });

  // =========================================================================
  // NETWORK / LOGIC
  // =========================================================================

  describe('backend requests', () => {
    it('sends no request when nobody is logged in', () => {
      currentUser.set(null);

      openPage();

      httpController.expectNone(() => true);
    });

    it('requests the authenticated user transaction history (page 0, 10 per page)', async () => {
      openPage();
      const request = expectTransactionsRequest();
      expect(request.request.method).toBe('GET');
      expect(request.request.params.get('page')).toBe('0');
      expect(request.request.params.get('size')).toBe(String(EXPECTED_PAGE_SIZE));
      request.flush(buildPage([]));
    });
  });

  // =========================================================================
  // UI
  // =========================================================================

  describe('UI', () => {
    describe('loading and empty states', () => {
      it('shows loading while data is pending and an empty message when no transactions exist', async () => {
        openPage();

        expect(fixture.nativeElement.querySelector('[role="status"]')?.textContent).toContain(
          'Chargement des transactions',
        );

        await respondWithTransactionsPage([]);

        expect(fixture.nativeElement.textContent).toContain(
          "Vous n'avez encore effectué aucune transaction.",
        );
        expect(fixture.nativeElement.querySelector('table')).toBeNull();
      });
    });

    describe('error state', () => {
      it('shows an error and recovers when the user retries', async () => {
        openPage();
        httpController
          .expectOne((request) => request.url === TRANSACTIONS_URL)
          .flush({ message: 'Unavailable' }, { status: 503, statusText: 'Service Unavailable' });
        await fixture.whenStable();
        settle();

        expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
          'Impossible de charger vos transactions.',
        );

        const retryButton = fixture.nativeElement.querySelector(
          '[role="alert"] button',
        ) as HTMLButtonElement | null;
        expect(retryButton).not.toBeNull();
        retryButton?.click();
        settle();

        await respondWithTransactionsPage([buildTransaction()]);

        expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
        expect(fixture.nativeElement.querySelector('tbody tr')).not.toBeNull();
      });
    });

    describe('transactions table', () => {
      it('shows the reference, transfer recipient, signed amount, and resulting balance', async () => {
        await openPageAndLoad([
          buildTransaction({
            reference: '123e4567-e89b-12d3-a456-426614174000',
            type: 'WITHDRAWAL',
            amount: 2_000,
            balanceAfter: 48_000,
            counterparty: {
              userId: 8,
              firstName: 'Awa',
              lastName: 'Traoré',
              phoneNumber: '+2250102030405',
            },
          }),
        ]);

        const table = fixture.nativeElement.querySelector('table') as HTMLTableElement | null;
        expect(table).not.toBeNull();
        expect(table?.querySelectorAll('tbody tr')).toHaveLength(1);

        const text = table?.textContent ?? '';
        expect(text).toContain('TX-123E4567');
        expect(text).toContain('Transfert envoyé');
        expect(text).toContain('À Awa Traoré');

        const normalizedText = text.replace(/\s/g, '');
        expect(normalizedText).toContain('−2000FCFA');
        expect(normalizedText).toContain('48000FCFA');
      });
    });

    describe('pagination', () => {
      it('navigates with the page controls and disables them at the boundaries', async () => {
        await openPageAndLoad([buildTransaction({ reference: 'first-page-ref' })], 20);

        const [previousButton, nextButton] = Array.from(
          fixture.nativeElement.querySelectorAll('app-pagination button'),
        ) as HTMLButtonElement[];
        expect(fixture.nativeElement.querySelector('app-pagination')?.textContent).toContain(
          'Page 1 sur 2',
        );
        expect(previousButton.disabled).toBe(true);
        expect(nextButton.disabled).toBe(false);

        nextButton.click();
        settle();

        const request = expectTransactionsRequest();
        expect(request.request.params.get('page')).toBe('1');
        request.flush(buildPage([buildTransaction({ reference: 'second-page-ref' })], 1, 20));
        await fixture.whenStable();
        settle();

        expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain(
          'second-page-ref',
        );
        expect(fixture.nativeElement.querySelector('app-pagination')?.textContent).toContain(
          'Page 2 sur 2',
        );
        const [updatedPreviousButton, updatedNextButton] = Array.from(
          fixture.nativeElement.querySelectorAll('app-pagination button'),
        ) as HTMLButtonElement[];
        expect(updatedPreviousButton.disabled).toBe(false);
        expect(updatedNextButton.disabled).toBe(true);
      });
    });
  });
});
