import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { UserService } from '@/core/services/user.service';
import { AdminUsers } from './admin-users';

const USERS_URL = API_ENDPOINTS.users.collection;
const WALLETS_URL = API_ENDPOINTS.wallets.collection;
const PAGE_SIZE = 8;
const SEARCH_DEBOUNCE_MS = 300;

function buildUser(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 1,
    firstName: 'Awa',
    lastName: 'Koné',
    email: 'awa@example.com',
    phoneNumber: '+2250712345678',
    phoneNumber: '+2250712345678',
    role: 'USER',
    createdAt: new Date(2026, 9, 1, 10, 0, 0).toISOString(),
    walletId: 1,
    ...overrides,
  };
}

function buildPage(
  content: unknown[],
  totalElements = content.length,
  size = PAGE_SIZE,
  page = 0,
): Record<string, unknown> {
  return {
    content,
    page,
    size,
    totalElements,
    totalPages: Math.max(1, Math.ceil(totalElements / PAGE_SIZE)),
  };
}

describe('AdminUsers UI', () => {
  let fixture: ComponentFixture<AdminUsers>;
  let httpController: HttpTestingController;
  let getById: ReturnType<typeof vi.fn>;
  let deleteUser: ReturnType<typeof vi.fn>;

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
    fixture = TestBed.createComponent(AdminUsers);
    settle();
  }

  async function render(): Promise<void> {
    await fixture.whenStable();
    settle();
  }

  async function answerInitial(
    users: unknown[],
    wallets: unknown[],
    totalUsers = users.length,
  ): Promise<void> {
    httpController
      .expectOne((request) => request.url === USERS_URL)
      .flush(buildPage(users, totalUsers));
    httpController
      .expectOne((request) => request.url === WALLETS_URL)
      .flush(buildPage(wallets, wallets.length, 200));
    await render();
  }

  beforeEach(() => {
    getById = vi.fn();
    deleteUser = vi.fn().mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: UserService, useValue: { getById, delete: deleteUser } },
      ],
    });
    httpController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpController.verify());

  it('displays the loading state, then the users, roles, phone numbers and balances', async () => {
    openPage();
    expect(fixture.nativeElement.querySelector('[role="status"]')?.textContent).toContain(
      'Chargement des utilisateurs',
    );

    const usersRequest = httpController.expectOne((request) => request.url === USERS_URL);
    expect(usersRequest.request.params.get('page')).toBe('0');
    expect(usersRequest.request.params.get('size')).toBe(String(PAGE_SIZE));
    expect(usersRequest.request.params.get('sort')).toBe('createdAt,desc');
    const walletsRequest = httpController.expectOne((request) => request.url === WALLETS_URL);
    expect(walletsRequest.request.params.get('page')).toBe('0');
    expect(walletsRequest.request.params.get('size')).toBe('200');
    expect(walletsRequest.request.params.get('sort')).toBe('id');

    usersRequest.flush(
      buildPage(
        [
          buildUser(),
          buildUser({ id: 2, firstName: 'Moussa', role: 'ADMIN', email: 'moussa@example.com' }),
        ],
        1_250,
      ),
    );
    walletsRequest.flush(
      buildPage(
        [
          {
            id: 10,
            userId: 1,
            balance: 12_500,
            currency: 'XOF',
            createdAt: new Date(2026, 9, 1, 10, 0, 0).toISOString(),
            ownerFirstName: 'Awa',
            ownerLastName: 'Koné',
            ownerPhoneNumber: '+2250712345678',
          },
        ],
        1,
        200,
      ),
    );
    await render();

    expect(fixture.nativeElement.querySelectorAll('tbody tr')).toHaveLength(2);
    const tableText = (fixture.nativeElement.querySelector('table')?.textContent ?? '').replace(
      /\u00a0/g,
      ' ',
    );
    expect(tableText).toContain('Koné Awa');
    expect(tableText).toContain('awa@example.com');
    expect(tableText).toContain('Client');
    expect(tableText).toContain('Admin');
    expect(tableText.replace(/\D/g, '')).toContain('2250712345678');
    expect(tableText).toContain('12 500 FCFA');
    expect(tableText).toContain('-');
    expect(fixture.nativeElement.textContent.replace(/\u00a0/g, ' ')).toContain(
      '1 250 comptes enregistrés.',
    );
    expect(
      (
        fixture.nativeElement.querySelector(
          'a[aria-label="Modifier Koné Awa"]',
        ) as HTMLAnchorElement
      ).getAttribute('href'),
    ).toBe('/admin/users/1');
  });

  it('applies the role and the typed search before displaying the empty state', async () => {
    openPage();
    await answerInitial([buildUser()], []);

    const roleButtons = Array.from(
      fixture.nativeElement.querySelectorAll('[aria-label="Filtrer par rôle"] button'),
    ) as HTMLButtonElement[];
    const adminFilter = roleButtons.find(
      (button) => button.textContent?.trim() === 'Administrateurs',
    ) as HTMLButtonElement;
    adminFilter.click();
    settle();

    const roleRequest = httpController.expectOne((request) => request.url === USERS_URL);
    expect(roleRequest.request.params.get('role')).toBe('ADMIN');
    roleRequest.flush(buildPage([buildUser({ role: 'ADMIN' })]));
    await render();

    const searchInput = fixture.nativeElement.querySelector('#users-search') as HTMLInputElement;
    searchInput.value = 'awa';
    searchInput.dispatchEvent(new Event('input', { bubbles: true }));
    settle();
    await new Promise((resolve) => globalThis.setTimeout(resolve, SEARCH_DEBOUNCE_MS + 50));
    settle();

    const searchRequest = httpController.expectOne((request) => request.url === USERS_URL);
    expect(searchRequest.request.params.get('search')).toBe('awa');
    expect(searchRequest.request.params.get('role')).toBe('ADMIN');
    searchRequest.flush(buildPage([]));
    await render();

    expect(fixture.nativeElement.textContent).toContain(
      'Aucun utilisateur ne correspond à votre recherche.',
    );
    expect(fixture.nativeElement.querySelector('table')).toBeNull();
  });

  it('loads the next page from the pagination controls', async () => {
    openPage();
    await answerInitial([buildUser()], [], 17);

    const nextButton = fixture.nativeElement.querySelector(
      'app-pagination button:last-child',
    ) as HTMLButtonElement;
    expect(nextButton.disabled).toBe(false);
    nextButton.click();
    settle();

    const request = httpController.expectOne((candidate) => candidate.url === USERS_URL);
    expect(request.request.params.get('page')).toBe('1');
    request.flush(buildPage([buildUser({ id: 9, lastName: 'Traoré' })], 17, PAGE_SIZE, 1));
    await render();

    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('Traoré Awa');
    expect(fixture.nativeElement.querySelector('app-pagination')?.textContent).toContain(
      'Page 2 sur 3',
    );
  });

  it('shows a loading error, then recovers the list with the retry button', async () => {
    openPage();
    httpController
      .expectOne((request) => request.url === USERS_URL)
      .flush({}, { status: 503, statusText: 'Service Unavailable' });
    httpController.expectOne((request) => request.url === WALLETS_URL).flush(buildPage([]));
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
      'Impossible de charger les utilisateurs.',
    );
    (fixture.nativeElement.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    settle();
    httpController
      .expectOne((request) => request.url === USERS_URL)
      .flush(buildPage([buildUser()]));
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('tbody')?.textContent).toContain('awa@example.com');
  });

  it('cancels a deletion, then, after confirmation, removes the row from the list', async () => {
    openPage();
    await answerInitial([buildUser({ id: 77 })], [{ userId: 77, balance: 1_000 }]);

    const deleteButton = () =>
      fixture.nativeElement.querySelector(
        'button[aria-label="Supprimer Koné Awa"]',
      ) as HTMLButtonElement;
    deleteButton().click();
    settle();

    let dialog = fixture.nativeElement.querySelector(
      'app-confirm-dialog dialog',
    ) as HTMLDialogElement;
    expect(dialog.open).toBe(true);
    expect(dialog.textContent).toContain('Supprimer Koné Awa ?');
    (
      Array.from(dialog.querySelectorAll('button')).find((button) =>
        button.textContent?.includes('Annuler'),
      ) as HTMLButtonElement
    ).click();
    settle();
    expect(deleteUser).not.toHaveBeenCalled();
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
      expect(deleteUser).toHaveBeenCalledWith(77);
      expect(
        (fixture.nativeElement.querySelector('app-confirm-dialog dialog') as HTMLDialogElement)
          .open,
      ).toBe(false);
    });

    httpController.expectOne((request) => request.url === USERS_URL).flush(buildPage([]));
    await render();
    expect(fixture.nativeElement.querySelector('tbody tr')).toBeNull();
  });

  it('keeps the user visible and announces the deletion failure', async () => {
    deleteUser.mockReturnValue(throwError(() => new Error('Backend down')));
    openPage();
    await answerInitial([buildUser({ id: 77 })], []);

    fixture.nativeElement.querySelector('button[aria-label="Supprimer Koné Awa"]').click();
    settle();
    const dialog = fixture.nativeElement.querySelector(
      'app-confirm-dialog dialog',
    ) as HTMLDialogElement;
    (
      Array.from(dialog.querySelectorAll('button')).find((button) =>
        button.textContent?.includes('Supprimer'),
      ) as HTMLButtonElement
    ).click();
    await render();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
      "La suppression de l'utilisateur a échoué.",
    );
    expect(fixture.nativeElement.querySelector('tbody tr')?.textContent).toContain(
      'awa@example.com',
    );
    httpController.expectNone((request) => request.url === USERS_URL);
  });
});
