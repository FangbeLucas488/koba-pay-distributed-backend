import { httpResource } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged, firstValueFrom } from 'rxjs';

import { PageResponse } from '@/core/models/page.model';
import { Wallet } from '@/core/models/wallet.model';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { UserListItem, UserRole } from '@/core/models/user.model';
import { UserService } from '@/core/services/user.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import { formatInternationalPhone } from '@/core/utils/phone.util';
import { readResourceValue } from '@/core/utils/resource.util';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { Avatar } from '@/shared/ui/avatar/avatar';
import { Badge } from '@/shared/ui/badge/badge';
import { ConfirmDialog } from '@/shared/ui/confirm-dialog/confirm-dialog';
import { Icon } from '@/shared/ui/icon/icon';
import { PageHeader } from '@/shared/ui/page-header/page-header';
import { Pagination } from '@/shared/ui/pagination/pagination';
import { SearchField } from '@/shared/ui/search-field/search-field';
import { SegmentedControl, SegmentedOption } from '@/shared/ui/segmented-control/segmented-control';
import { StatusMessage } from '@/shared/ui/status-message/status-message';
import { Loader } from '@/shared/ui/loader/loader';

type RoleFilter = 'ALL' | UserRole;

const PAGE_SIZE = 8;
const SEARCH_DEBOUNCE_MS = 300;

const ROLE_FILTER_OPTIONS: readonly SegmentedOption<RoleFilter>[] = [
  { value: 'ALL', label: 'Tous' },
  { value: 'USER', label: 'Clients' },
  { value: 'ADMIN', label: 'Administrateurs' },
];

@Component({
  selector: 'app-admin-users',
  imports: [
    DatePipe,
    RouterLink,
    Avatar,
    Badge,
    ConfirmDialog,
    Icon,
    PageHeader,
    Pagination,
    SearchField,
    SegmentedControl,
    StatusMessage,
    FcfaPipe,
    Loader,
  ],
  templateUrl: './admin-users.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-7' },
})
export class AdminUsers {
  private readonly userService = inject(UserService);

  protected readonly searchText = signal('');
  protected readonly roleFilter = signal<RoleFilter>('ALL');
  protected readonly pageIndex = signal(0);

  private readonly debouncedSearchText = toSignal(
    toObservable(this.searchText).pipe(debounceTime(SEARCH_DEBOUNCE_MS), distinctUntilChanged()),
    { initialValue: '' },
  );

  protected readonly usersResource = httpResource<PageResponse<UserListItem>>(() => {
    const params: Record<string, string | number> = {
      page: this.pageIndex(),
      size: PAGE_SIZE,
      sort: 'createdAt,desc',
    };
    const searchTerm = this.debouncedSearchText().trim();
    if (searchTerm) params['search'] = searchTerm;
    if (this.roleFilter() !== 'ALL') params['role'] = this.roleFilter();
    return { url: API_ENDPOINTS.users.collection, params };
  });

  private readonly walletsResource = httpResource<PageResponse<Wallet>>(() => ({
    url: API_ENDPOINTS.wallets.collection,
    params: { page: 0, size: 200, sort: 'id' },
  }));

  private readonly balanceByUserId = computed(
    () =>
      new Map(
        (readResourceValue(this.walletsResource)?.content ?? []).map((wallet) => [
          wallet.userId,
          wallet.balance,
        ]),
      ),
  );

  protected balanceOf(userId: number): number | null {
    return this.balanceByUserId().get(userId) ?? null;
  }

  protected readonly usersPage = computed(() => readResourceValue(this.usersResource));

  protected readonly userPendingDeletion = signal<UserListItem | null>(null);
  protected readonly deletionTitle = computed(() => {
    const user = this.userPendingDeletion();
    return user ? `Supprimer ${user.lastName} ${user.firstName} ?` : '';
  });
  protected readonly isDeleting = signal(false);
  protected readonly deletionError = signal<string | null>(null);

  protected readonly roleFilterOptions = ROLE_FILTER_OPTIONS;
  protected readonly formatPhone = formatInternationalPhone;

  constructor() {
    // A new search always restarts from the first page.
    effect(() => {
      this.debouncedSearchText();
      untracked(() => this.pageIndex.set(0));
    });
  }

  protected changeRoleFilter(newFilter: RoleFilter): void {
    this.roleFilter.set(newFilter);
    this.pageIndex.set(0);
  }

  protected askDeletion(user: UserListItem): void {
    this.deletionError.set(null);
    this.userPendingDeletion.set(user);
  }

  protected async confirmDeletion(): Promise<void> {
    const user = this.userPendingDeletion();
    if (!user) return;
    this.isDeleting.set(true);
    try {
      await firstValueFrom(this.userService.delete(user.id));
      this.usersResource.reload();
    } catch (error) {
      this.deletionError.set(
        extractErrorMessage(error, "La suppression de l'utilisateur a échoué."),
      );
    } finally {
      this.isDeleting.set(false);
      this.userPendingDeletion.set(null);
    }
  }
}
