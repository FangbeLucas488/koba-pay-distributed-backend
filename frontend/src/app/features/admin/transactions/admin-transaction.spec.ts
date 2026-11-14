import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { ToastService } from '@/core/services/toast.service';
import { TransactionService } from '@/core/services/transaction.service';
import { TransferReversalService } from '@/core/services/transfer-reversal.service';
import { AdminTransactions } from './admin-transactions';

const TRANSACTIONS_URL = API_ENDPOINTS.transactions.collection;
const PAGE_SIZE = 8;
const SEARCH_DEBOUNCE_MS = 300;

function buildTransaction(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 1,
    reference: 'transaction-1',
    ownerName: 'Awa Koné',
    walletId: 42,
    type: 'DEPOSIT',
    status: 'SUCCESS',
    amount: 1_000,
    balanceAfter: 10_000,
    description: null,
    counterparty: null,
    transferReference: null,
    reversedAt: null,
    reversalOfTransferReference: null,
    createdAt: new Date(2026, 9, 19, 10, 0, 0).toISOString(),
    ...overrides,
  };
}

function buildPage(
  content: unknown[],
  totalElements = content.length,
  page = 0,
): Record<string, unknown> {
  return {
    content,
    page,
    size: PAGE_SIZE,
    totalElements,
    totalPages: Math.max(1, Math.ceil(totalElements / PAGE_SIZE)),
  };
}

describe('AdminTransactions UI', () => {
  let fixture: ComponentFixture<AdminTransactions>;
  let httpController: HttpTestingController;
  let deleteTransaction: ReturnType<typeof vi.fn>;
  let reverseTransfer: ReturnType<typeof vi.fn>;

  beforeAll(() => {
    HTMLDialogElement.prototype.showModal = function () {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close = function () {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };
  });

  afterAll(() => {
    delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).showModal;
    delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).close;
  });

  function settle(): void {
    fixture.detectChanges();
    TestBed.tick();
  }

  function openPage(): void {
    fixture = TestBed.createComponent(AdminTransactions);
    settle();
  }

  async function render(): Promise<void> {
    await fixture.whenStable();
    settle();
  }

  async function answer(
    transactions: unknown[],
    totalElements = transactions.length,
  ): Promise<void> {
    httpController
      .expectOne((request) => request.url === TRANSACTIONS_URL)
      .flush(buildPage(transactions, totalElements));
    await render();
  }

  beforeEach(() => {
    deleteTransaction = vi.fn().mockReturnValue(of(undefined));
    reverseTransfer = vi.fn().mockReturnValue(of({}));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: TransactionService, useValue: { delete: deleteTransaction } },
        { provide: TransferReversalService, useValue: { reverse: reverseTransfer } },
        { provide: ToastService, useValue: { success: vi.fn() } },
      ],
    });
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpController.verify();
  });

  it('displays the table, amounts, links and the allowed reversal action', async () => {
    openPage();
    expect(fixture.nativeElement.querySelector('[role="status"]')?.textContent).toContain(
      'Chargement des transactions',
    );

    const request = httpController.expectOne((candidate) => candidate.url === TRANSACTIONS_URL);
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe(String(PAGE_SIZE));
    expect(request.request.params.get('sort')).toBe('createdAt,desc');
    request.flush(
      buildPage(
        [
          buildTransaction({ id: 1, reference: 'dep-1', amount: 10_000 }),
          buildTransaction({
            id: 2,
            reference: 'transfer-1',
            type: 'WITHDRAWAL',
            amount: 7_000,
            transferReference: 'transfer-ref-1',
            counterparty: {
              userId: 2,
              firstName: 'Moussa',
              lastName: 'Traoré',
              phoneNumber: '+2250712345678',
            },
          }),
          buildTransaction({
            id: 3,
            reference: 'transfer-2',
            type: 'WITHDRAWAL',
            transferReference: 'transfer-ref-2',
            reversedAt: new Date(2026, 9, 18).toISOString(),
          }),
        ],
        16,
      ),
    );
    await render();

    const rows = fixture.nativeElement.querySelectorAll('tbody tr');
    expect(rows).toHaveLength(3);
    const tableText = (fixture.nativeElement.querySelector('table')?.textContent ?? '').replace(
      /\u00a0/g,
      ' ',
    );
    expect(tableText).toContain('Awa Koné');
    expect(tableText).toContain('Dépôt');
    expect(tableText).toContain('Retrait');
    expect(tableText).toContain('+ 10 000 FCFA');
    expect(tableText).toContain('− 7 000 FCFA');

    const totals = fixture.nativeElement.querySelector('[aria-label="Totaux de la sélection"]');
    const totalsText = (totals?.textContent ?? '').replace(/\u00a0/g, ' ');
    expect(totalsText).toContain('10 000');
    expect(totalsText).toContain('8 000');

    const viewLink = fixture.nativeElement.querySelector(
      'a[aria-label="Voir la transaction dep-1"]',
    ) as HTMLAnchorElement;
    expect(viewLink.getAttribute('href')).toBe('/admin/transactions/1');
    expect(fixture.nativeElement.querySelectorAll('tbody .btn-secondary')).toHaveLength(1);

    (fixture.nativeElement.querySelector('tbody .btn-secondary') as HTMLButtonElement).click();
    settle();
    expect(fixture.nativeElement.querySelector('app-reverse-transfer-dialog dialog')?.open).toBe(
      true,
    );

    const nextButton = fixture.nativeElement.querySelector(
      'app-pagination button:last-child',
    ) as HTMLButtonElement;
    expect(nextButton.disabled).toBe(false);
    nextButton.click();
    settle();
    const nextRequest = httpController.expectOne((candidate) => candidate.url === TRANSACTIONS_URL);
    expect(nextRequest.request.params.get('page')).toBe('1');
    nextRequest.flush(buildPage([buildTransaction({ id: 9, reference: 'dep-page-2' })], 16, 1));
    await render();
    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('dep-page-2');
  });

  it('combines the filter and the search without sending a request before the debounce ends', async () => {
    openPage();
    await answer([buildTransaction()]);

    const filterButtons = Array.from(
      fixture.nativeElement.querySelectorAll('[aria-label="Filtrer par type"] button'),
    ) as HTMLButtonElement[];
    const withdrawalFilter = filterButtons.find(
      (button) => button.textContent?.trim() === 'Retraits',
    ) as HTMLButtonElement;
    withdrawalFilter.click();
    settle();
    const filterRequest = httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
    expect(filterRequest.request.params.get('type')).toBe('WITHDRAWAL');
    filterRequest.flush(buildPage([]));
    await render();

    const searchInput = fixture.nativeElement.querySelector(
      '#transactions-search',
    ) as HTMLInputElement;
    searchInput.value = '  ref-12  ';
    searchInput.dispatchEvent(new Event('input', { bubbles: true }));
    settle();
    await new Promise((resolve) => globalThis.setTimeout(resolve, SEARCH_DEBOUNCE_MS - 50));
    settle();
    httpController.expectNone((request) => request.url === TRANSACTIONS_URL);

    await new Promise((resolve) => globalThis.setTimeout(resolve, 100));
    settle();
    const searchRequest = httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
    expect(searchRequest.request.params.get('search')).toBe('ref-12');
    expect(searchRequest.request.params.get('type')).toBe('WITHDRAWAL');
    expect(searchRequest.request.params.get('page')).toBe('0');
    searchRequest.flush(buildPage([]));
    await render();
    expect(fixture.nativeElement.textContent).toContain(
      'Aucune transaction ne correspond à votre recherche.',
    );
  });

  it('shows a recoverable error and redisplays the transactions after a retry', async () => {
    openPage();
    httpController
      .expectOne((request) => request.url === TRANSACTIONS_URL)
      .flush({}, { status: 503, statusText: 'Service Unavailable' });
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
      'Impossible de charger les transactions.',
    );
    (fixture.nativeElement.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    settle();
    await answer([buildTransaction({ reference: 'retried-transaction' })]);

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain(
      'retried-transaction',
    );
  });

  it('cancels the deletion with no effect, then confirms it and refreshes the list', async () => {
    openPage();
    await answer([buildTransaction({ id: 77, reference: 'ref-delete' })]);

    const deleteButton = () =>
      fixture.nativeElement.querySelector(
        'button[aria-label="Supprimer la transaction ref-delete"]',
      ) as HTMLButtonElement;
    deleteButton().click();
    settle();

    let dialog = fixture.nativeElement.querySelector(
      'app-confirm-dialog dialog',
    ) as HTMLDialogElement;
    expect(dialog.open).toBe(true);
    expect(dialog.textContent).toContain('Supprimer la transaction ref-delete ?');
    (
      Array.from(dialog.querySelectorAll('button')).find((button) =>
        button.textContent?.includes('Annuler'),
      ) as HTMLButtonElement
    ).click();
    settle();
    expect(deleteTransaction).not.toHaveBeenCalled();
    expect(dialog.open).toBe(false);

    deleteButton().click();
    settle();
    dialog = fixture.nativeElement.querySelector('app-confirm-dialog dialog') as HTMLDialogElement;
    (
      Array.from(dialog.querySelectorAll('button')).find((button) =>
        button.textContent?.includes('Supprimer'),
      ) as HTMLButtonElement
    ).click();
    await vi.waitFor(() => {
      settle();
      expect(deleteTransaction).toHaveBeenCalledWith(77);
      expect(
        (fixture.nativeElement.querySelector('app-confirm-dialog dialog') as HTMLDialogElement)
          .open,
      ).toBe(false);
    });

    const reloadRequest = httpController.expectOne((request) => request.url === TRANSACTIONS_URL);
    reloadRequest.flush(buildPage([]));
    await render();
    expect(fixture.nativeElement.querySelector('tbody tr')).toBeNull();
    expect(fixture.nativeElement.querySelector('app-confirm-dialog dialog')?.open).toBe(false);
  });
});
