import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AdminDashboard } from './admin-dashboard';

const TODAY = new Date(2026, 9, 19, 12, 0, 0);
const USERS_URL = API_ENDPOINTS.users.collection;
const WALLETS_URL = API_ENDPOINTS.wallets.collection;
const TRANSACTIONS_URL = API_ENDPOINTS.transactions.collection;

function buildPage(
  content: unknown[],
  totalElements = content.length,
  size = 20,
): Record<string, unknown> {
  return { content, page: 0, size, totalElements, totalPages: 1 };
}

function buildUser(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 1,
    firstName: 'Awa',
    lastName: 'Koné',
    email: 'awa@example.com',
    role: 'USER',
    phoneNumber: '+2250712345678',
    createdAt: new Date(2026, 9, 18, 10, 0, 0).toISOString(),
    walletId: 42,
    ...overrides,
  };
}

function buildWallet(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 42,
    userId: 1,
    balance: 3_500_000,
    currency: 'XOF',
    createdAt: new Date(2026, 9, 1, 10, 0, 0).toISOString(),
    ownerFirstName: 'Awa',
    ownerLastName: 'Koné',
    ownerPhoneNumber: '+2250712345678',
    ...overrides,
  };
}

function buildTransaction(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 1,
    reference: 'transaction-123',
    type: 'DEPOSIT',
    status: 'SUCCESS',
    amount: 12_000,
    balanceAfter: 3_500_000,
    walletId: 42,
    description: null,
    counterparty: null,
    transferReference: null,
    reversedAt: null,
    reversalOfTransferReference: null,
    createdAt: new Date(2026, 9, 19, 10, 0, 0).toISOString(),
    ownerName: 'Awa Koné',
    ...overrides,
  };
}

describe('AdminDashboard UI', () => {
  let fixture: ComponentFixture<AdminDashboard>;
  let httpController: HttpTestingController;
  let currentUser: WritableSignal<{ firstName: string; lastName: string } | null>;

  function settle(): void {
    fixture.detectChanges();
    TestBed.tick();
  }

  function openDashboard(): void {
    fixture = TestBed.createComponent(AdminDashboard);
    settle();
  }

  function expectRequest(url: string) {
    return httpController.expectOne((request) => request.url === url);
  }

  async function render(): Promise<void> {
    await fixture.whenStable();
    settle();
  }

  async function answerAll(
    data: {
      users?: unknown[];
      totalUsers?: number;
      wallets?: unknown[];
      totalWallets?: number;
      transactions?: unknown[];
      totalTransactions?: number;
    } = {},
  ): Promise<void> {
    expectRequest(USERS_URL).flush(buildPage(data.users ?? [], data.totalUsers, 5));
    expectRequest(WALLETS_URL).flush(buildPage(data.wallets ?? [], data.totalWallets, 200));
    expectRequest(TRANSACTIONS_URL).flush(
      buildPage(data.transactions ?? [], data.totalTransactions, 100),
    );
    await render();
  }

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(TODAY);
    currentUser = signal({ firstName: 'Yoann', lastName: 'Emmanuel' });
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
    vi.useRealTimers();
  });

  it('waits for all three responses, then displays the indicators, links and recent data', async () => {
    openDashboard();

    expect(fixture.nativeElement.querySelector('[role="status"]')?.textContent).toContain(
      'Chargement du tableau de bord',
    );
    expect(fixture.nativeElement.querySelector('[aria-label="Chiffres clés"]')).toBeNull();

    const usersRequest = expectRequest(USERS_URL);
    expect(usersRequest.request.params.get('size')).toBe('5');
    expect(usersRequest.request.params.get('sort')).toBe('createdAt,desc');
    const walletsRequest = expectRequest(WALLETS_URL);
    expect(walletsRequest.request.params.get('size')).toBe('200');
    const transactionsRequest = expectRequest(TRANSACTIONS_URL);
    expect(transactionsRequest.request.params.get('size')).toBe('100');
    expect(transactionsRequest.request.params.get('sort')).toBe('createdAt,desc');

    usersRequest.flush(buildPage([buildUser()], 1_250, 5));
    walletsRequest.flush(buildPage([buildWallet()], 1_100, 200));
    transactionsRequest.flush(
      buildPage(
        [
          buildTransaction({ amount: 10_000 }),
          buildTransaction({ id: 2, type: 'WITHDRAWAL', amount: 5_000 }),
          buildTransaction({
            id: 3,
            amount: 2_500,
            createdAt: new Date(2026, 9, 18, 10, 0, 0).toISOString(),
          }),
        ],
        4_321,
        100,
      ),
    );
    await render();

    const kpis = fixture.nativeElement.querySelector('[aria-label="Chiffres clés"]');
    const kpiText = (kpis?.textContent ?? '').replace(/\u00a0/g, ' ');
    expect(kpiText).toContain('Utilisateurs');
    expect(kpiText).toContain('1 250');
    expect(kpiText).toContain('Portefeuilles');
    expect(kpiText).toContain('1 100');
    expect(kpiText).toContain('3,5');
    expect(kpiText).toContain('4 321');
    const kpiLinks = Array.from(kpis?.querySelectorAll('a') ?? []) as HTMLAnchorElement[];
    expect(kpiLinks.map((link) => link.getAttribute('href'))).toEqual([
      '/admin/users',
      '/admin/wallets',
      '/admin/wallets',
      '/admin/transactions',
    ]);

    expect(fixture.nativeElement.textContent).toContain('Koné Awa');
    expect(fixture.nativeElement.textContent).toContain('awa@example.com');
    expect(fixture.nativeElement.textContent).toContain('Dernières transactions');
    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('WL-0042');
    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('transaction-123');
    expect(fixture.nativeElement.querySelector('tbody')?.textContent.replace(/\s/g, '')).toContain(
      '+10000FCFA',
    );

    const chart = fixture.nativeElement.querySelector('[role="img"]');
    expect(chart?.getAttribute('aria-label')).toContain('sept derniers jours');
    const chartDays = Array.from(chart?.querySelectorAll(':scope > div') ?? []) as HTMLDivElement[];
    expect(chartDays).toHaveLength(7);
    const todayBars = Array.from(chartDays[6].querySelectorAll(':scope > div')) as HTMLDivElement[];
    const yesterdayBars = Array.from(
      chartDays[5].querySelectorAll(':scope > div'),
    ) as HTMLDivElement[];
    expect(todayBars.map((bar) => bar.style.height)).toEqual(['180px', '90px']);
    expect(yesterdayBars.map((bar) => bar.style.height)).toEqual(['45px', '0px']);
  });

  it('shows an error and reloads all three resources from the retry button', async () => {
    openDashboard();
    expectRequest(WALLETS_URL).flush({}, { status: 503, statusText: 'Service Unavailable' });
    expectRequest(USERS_URL).flush(buildPage([]));
    expectRequest(TRANSACTIONS_URL).flush(buildPage([]));
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
      'Impossible de charger le tableau de bord.',
    );

    (fixture.nativeElement.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    settle();
    await answerAll({ totalUsers: 2_000 });

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    const kpiText = fixture.nativeElement
      .querySelector('[aria-label="Chiffres clés"]')
      ?.textContent.replace(/\u00a0/g, ' ');
    expect(kpiText).toContain('2 000');
  });
});
