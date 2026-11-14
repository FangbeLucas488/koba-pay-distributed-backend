import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { UserService } from '@/core/services/user.service';
import { AdminWallets } from './admin-wallets';

const WALLETS_URL = API_ENDPOINTS.wallets.collection;
const PAGE_SIZE = 8;

function buildWallet(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 7,
    userId: 2,
    balance: 12_500,
    currency: 'XOF',
    createdAt: new Date(2026, 9, 1, 10, 0, 0).toISOString(),
    ownerFirstName: 'Awa',
    ownerLastName: 'Koné',
    ownerPhoneNumber: '+2250712345678',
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

describe('AdminWallets UI', () => {
  let fixture: ComponentFixture<AdminWallets>;
  let httpController: HttpTestingController;
  let getUserById: ReturnType<typeof vi.fn>;

  function settle(): void {
    fixture.detectChanges();
    TestBed.tick();
  }

  function openPage(): void {
    fixture = TestBed.createComponent(AdminWallets);
    settle();
  }

  async function render(): Promise<void> {
    await fixture.whenStable();
    settle();
  }

  beforeEach(() => {
    getUserById = vi.fn((id: number) => of({ id, firstName: 'Awa', lastName: 'Koné' }));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: UserService, useValue: { getById: getUserById } },
      ],
    });
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpController.verify());

  it('displays the loading state, then the wallets, their owner and their balance', async () => {
    openPage();

    expect(fixture.nativeElement.querySelector('[role="status"]')?.textContent).toContain(
      'Chargement des portefeuilles',
    );

    const request = httpController.expectOne((candidate) => candidate.url === WALLETS_URL);
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe(String(PAGE_SIZE));
    expect(request.request.params.get('sort')).toBe('createdAt,desc');
    request.flush(buildPage([buildWallet(), buildWallet({ id: 8, userId: 2, balance: 0 })], 9));
    await vi.waitFor(async () => {
      await render();
      expect(fixture.nativeElement.querySelectorAll('tbody tr')).toHaveLength(2);
    });

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('9 portefeuilles.');
    expect(text).toContain('WL-0007');
    expect(text).toContain('Awa Koné');
    expect(text.replace(/\s/g, '')).toContain('12500FCFA');
    expect(text).toContain('0 FCFA');
    expect(fixture.nativeElement.querySelector('tbody a')?.getAttribute('href')).toBe(
      '/admin/users/2',
    );
    expect(getUserById).toHaveBeenCalledTimes(1);
  });

  it('shows the recoverable error, then the empty state after a successful retry', async () => {
    openPage();
    httpController
      .expectOne((request) => request.url === WALLETS_URL)
      .flush({}, { status: 503, statusText: 'Service Unavailable' });
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
      'Impossible de charger les portefeuilles.',
    );

    (fixture.nativeElement.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    settle();
    httpController.expectOne((request) => request.url === WALLETS_URL).flush(buildPage([]));
    await render();

    expect(fixture.nativeElement.textContent).toContain('Aucun portefeuille pour le moment.');
    expect(fixture.nativeElement.querySelector('table')).toBeNull();
  });

  it('loads the next page from the pagination button', async () => {
    openPage();
    httpController
      .expectOne((request) => request.url === WALLETS_URL)
      .flush(buildPage([buildWallet()], 9));
    await render();

    const nextButton = fixture.nativeElement.querySelector(
      'app-pagination button:last-child',
    ) as HTMLButtonElement;
    expect(nextButton.disabled).toBe(false);
    nextButton.click();
    settle();

    const nextRequest = httpController.expectOne((request) => request.url === WALLETS_URL);
    expect(nextRequest.request.params.get('page')).toBe('1');
    nextRequest.flush(buildPage([buildWallet({ id: 9 })], 9, 1));
    await render();

    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('WL-0009');
    expect(fixture.nativeElement.querySelector('app-pagination')?.textContent).toContain(
      'Page 2 sur 2',
    );
  });
});
