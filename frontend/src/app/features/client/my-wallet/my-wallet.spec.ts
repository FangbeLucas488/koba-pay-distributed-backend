import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { ClientWalletStore } from '@/core/services/client-wallet.store';
import { MyWallet } from './my-wallet';

// ---------------------------------------------------------------------------
// Test data
// ---------------------------------------------------------------------------

/** "Today" for every test: 19 October 2026 (month index 9 = October). */
const TODAY = new Date(2026, 9, 19, 12, 0, 0);

const WALLET_ID = 42;
const TRANSACTIONS_URL = API_ENDPOINTS.transactions.me;

/** Same values as the constants in `my-wallet.ts`. */
const EXPECTED_FETCH_SIZE = 100;
const EXPECTED_RECENT_COUNT = 6;

interface FakeUser {
  id: number;
  firstName: string;
  lastName: string;
}

interface FakeWallet {
  id: number;
  balance: number;
}

let transactionIdCounter = 0;

/** Builds an ISO date string for a given local calendar day (monthIndex: 0 = January). */
function isoDate(year: number, monthIndex: number, day: number): string {
  return new Date(year, monthIndex, day, 10, 0, 0).toISOString();
}

/** Builds a backend-like transaction. By default: a successful deposit of 1,000 FCFA made today. */
function buildTransaction(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  transactionIdCounter += 1;
  return {
    id: transactionIdCounter,
    reference: `123e4567-e89b-12d3-a456-426614174${String(transactionIdCounter).padStart(3, '0')}`,
    type: 'DEPOSIT',
    status: 'SUCCESS',
    amount: 1_000,
    balanceAfter: 51_000,
    walletId: WALLET_ID,
    description: null,
    counterparty: null,
    transferReference: null,
    reversedAt: null,
    reversalOfTransferReference: null,
    createdAt: isoDate(2026, 9, 19),
    ownerName: 'Yoann Kouassi',
    ...overrides,
  };
}

/** Wraps transactions in the paginated envelope returned by the backend. */
function buildPage(transactions: Record<string, unknown>[]): Record<string, unknown> {
  return {
    content: transactions,
    page: 0,
    size: EXPECTED_FETCH_SIZE,
    totalElements: transactions.length,
    totalPages: 1,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('MyWallet (client dashboard)', () => {
  let fixture: ComponentFixture<MyWallet>;
  let component: MyWallet;
  let httpController: HttpTestingController;

  // Fakes of the collaborators, controllable from each test.
  let currentUser: WritableSignal<FakeUser | null>;
  let currentWallet: WritableSignal<FakeWallet | null>;
  let reloadWalletStore: ReturnType<typeof vi.fn>;

  /** Creates the component. Call it AFTER preparing `currentWallet` / `currentUser` in the test. */
  function createDashboard(): void {
    fixture = TestBed.createComponent(MyWallet);
    component = fixture.componentInstance;
    settle();
  }

  /** Runs change detection so signals, effects and `httpResource` requests are processed. */
  function settle(): void {
    fixture.detectChanges();
    TestBed.tick();
  }

  /** Answers the pending "list transactions" request with the given transactions. */
  async function respondWithTransactions(
    transactions: Record<string, unknown>[],
  ): Promise<TestRequest> {
    const pendingRequest = httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
    pendingRequest.flush(buildPage(transactions));
    // `httpResource` publishes the response asynchronously: wait for it before reading signals.
    await fixture.whenStable();
    settle();
    return pendingRequest;
  }

  beforeEach(() => {
    // Freeze ONLY the clock (not timers) so "current month" is deterministic.
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(TODAY);

    currentUser = signal<FakeUser | null>({
      id: 7,
      firstName: 'Yoann Emmanuel',
      lastName: 'Kouassi',
    });
    currentWallet = signal<FakeWallet | null>({ id: WALLET_ID, balance: 50_000 });
    reloadWalletStore = vi.fn();

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { currentUser } },
        { provide: ClientWalletStore, useValue: { wallet: currentWallet, reload: reloadWalletStore } },
      ],
    });

    // The view is not under test here: we test the component logic only (signals, totals, requests).
    TestBed.overrideComponent(MyWallet, { set: { template: '', imports: [] } });

    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    // Fails the test if an unexpected HTTP request was left unanswered.
    httpController.verify();
    vi.useRealTimers();
  });

  // -------------------------------------------------------------------------
  describe('user identity', () => {
    it('exposes only the first word of the first name as the greeting name', async () => {
      // Arrange: the user's first name is "Yoann Emmanuel".
      createDashboard();
      httpController.expectOne(() => true).flush(buildPage([]));

      // Assert
      expect(component['firstName']()).toBe('Yoann');
    });

    it('exposes the full name as "<first name> <last name>"', async () => {
      createDashboard();
      httpController.expectOne(() => true).flush(buildPage([]));

      expect(component['fullName']()).toBe('Yoann Emmanuel Kouassi');
    });

    it('returns empty strings when no user is logged in', async () => {
      // Arrange: nobody is logged in and no wallet is loaded yet.
      currentUser.set(null);
      currentWallet.set(null);

      // Act
      createDashboard();

      // Assert
      expect(component['firstName']()).toBe('');
      expect(component['fullName']()).toBe('');
    });
  });

  // -------------------------------------------------------------------------
  describe('loading transactions', () => {
    it('loads the authenticated user transactions without waiting for the wallet', async () => {
      currentWallet.set(null);
      createDashboard();

      const request = httpController.expectOne((candidate) => candidate.url === TRANSACTIONS_URL);
      expect(request.request.method).toBe('GET');
      expect(request.request.params.get('page')).toBe('0');
      expect(request.request.params.get('size')).toBe(String(EXPECTED_FETCH_SIZE));
      request.flush(buildPage([]));
    });

    it("requests the latest 100 transactions of the authenticated user, newest first", async () => {
      // Act: the wallet is available, so the component loads its transactions.
      createDashboard();

      // Assert: URL and query parameters sent to the backend.
      const sentRequest = httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
      expect(sentRequest.request.method).toBe('GET');
      expect(sentRequest.request.params.get('page')).toBe('0');
      expect(sentRequest.request.params.get('size')).toBe(String(EXPECTED_FETCH_SIZE));
      expect(sentRequest.request.params.get('sort')).toBe('createdAt,desc');
      sentRequest.flush(buildPage([]));
    });

    it('lists no transaction and shows zero totals when the wallet has no operation', async () => {
      createDashboard();
      await respondWithTransactions([]);

      expect(component['recentTransactions']()).toEqual([]);
      expect(component['monthlyDepositTotal']()).toBe(0);
      expect(component['monthlyWithdrawalTotal']()).toBe(0);
    });
  });

  // -------------------------------------------------------------------------
  describe('recent transactions list', () => {
    it('keeps only the 6 most recent transactions, in the order given by the backend', async () => {
      // Arrange: the backend returns 8 transactions (already sorted newest first).
      const eightTransactions = Array.from({ length: 8 }, (_, index) =>
        buildTransaction({ reference: `ref-${index + 1}` }),
      );
      createDashboard();

      // Act
      await respondWithTransactions(eightTransactions);

      // Assert: the first 6 are kept, the last 2 are dropped.
      const displayedReferences = component['recentTransactions']().map(
        (transaction) => transaction.reference,
      );
      expect(displayedReferences).toHaveLength(EXPECTED_RECENT_COUNT);
      expect(displayedReferences).toEqual(['ref-1', 'ref-2', 'ref-3', 'ref-4', 'ref-5', 'ref-6']);
    });

    it('shows all transactions when there are fewer than 6', async () => {
      createDashboard();

      await respondWithTransactions([buildTransaction(), buildTransaction()]);

      expect(component['recentTransactions']()).toHaveLength(2);
    });
  });

  // -------------------------------------------------------------------------
  describe('monthly totals', () => {
    it('adds up the successful deposits of the current month', async () => {
      // Arrange: two successful deposits this month (10,000 + 5,000).
      createDashboard();

      // Act
      await respondWithTransactions([
        buildTransaction({ type: 'DEPOSIT', amount: 10_000 }),
        buildTransaction({ type: 'DEPOSIT', amount: 5_000 }),
      ]);

      // Assert
      expect(component['monthlyDepositTotal']()).toBe(15_000);
    });

    it('adds up the successful withdrawals of the current month', async () => {
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ type: 'WITHDRAWAL', amount: 2_000 }),
        buildTransaction({ type: 'WITHDRAWAL', amount: 3_500 }),
      ]);

      expect(component['monthlyWithdrawalTotal']()).toBe(5_500);
    });

    it('keeps deposits and withdrawals separate from each other', async () => {
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ type: 'DEPOSIT', amount: 20_000 }),
        buildTransaction({ type: 'WITHDRAWAL', amount: 8_000 }),
      ]);

      expect(component['monthlyDepositTotal']()).toBe(20_000);
      expect(component['monthlyWithdrawalTotal']()).toBe(8_000);
    });

    it('ignores deposits that are PENDING or FAILED (only SUCCESS counts)', async () => {
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ type: 'DEPOSIT', status: 'SUCCESS', amount: 1_000 }),
        buildTransaction({ type: 'DEPOSIT', status: 'PENDING', amount: 90_000 }),
        buildTransaction({ type: 'DEPOSIT', status: 'FAILED', amount: 80_000 }),
      ]);

      expect(component['monthlyDepositTotal']()).toBe(1_000);
    });

    it('ignores withdrawals that are PENDING or FAILED (only SUCCESS counts)', async () => {
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ type: 'WITHDRAWAL', status: 'SUCCESS', amount: 4_000 }),
        buildTransaction({ type: 'WITHDRAWAL', status: 'PENDING', amount: 70_000 }),
        buildTransaction({ type: 'WITHDRAWAL', status: 'FAILED', amount: 60_000 }),
      ]);

      expect(component['monthlyWithdrawalTotal']()).toBe(4_000);
    });

    it('ignores operations made in a previous month', async () => {
      // Arrange: today is 19 Oct 2026, so 30 Sep 2026 is the previous month.
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ amount: 1_000, createdAt: isoDate(2026, 9, 5) }),
        buildTransaction({ amount: 50_000, createdAt: isoDate(2026, 8, 30) }),
      ]);

      expect(component['monthlyDepositTotal']()).toBe(1_000);
    });

    it('ignores operations made in the same month of a previous YEAR', async () => {
      // Arrange: October 2025 must not be mixed up with October 2026.
      createDashboard();

      await respondWithTransactions([
        buildTransaction({ amount: 2_500, createdAt: isoDate(2026, 9, 1) }),
        buildTransaction({ amount: 99_000, createdAt: isoDate(2025, 9, 19) }),
      ]);

      expect(component['monthlyDepositTotal']()).toBe(2_500);
    });

    it('counts an operation made on the first day of the current month', async () => {
      createDashboard();

      await respondWithTransactions([buildTransaction({ amount: 7_000, createdAt: isoDate(2026, 9, 1) })]);

      expect(component['monthlyDepositTotal']()).toBe(7_000);
    });
  });

  // -------------------------------------------------------------------------
  describe('reload', () => {
    it('reloads the wallet balance AND fetches the transactions again', async () => {
      // Arrange: dashboard already loaded once.
      createDashboard();
      await respondWithTransactions([buildTransaction({ amount: 1_000 })]);

      // Act: the user clicks the "reload" button.
      component['reload']();
      settle();

      // Assert: the wallet store is reloaded...
      expect(reloadWalletStore).toHaveBeenCalledTimes(1);

      // ...and a second transactions request is sent; the new data replaces the old one.
      await respondWithTransactions([
        buildTransaction({ amount: 1_000 }),
        buildTransaction({ amount: 4_000 }),
      ]);
      expect(component['monthlyDepositTotal']()).toBe(5_000);
    });
  });
});