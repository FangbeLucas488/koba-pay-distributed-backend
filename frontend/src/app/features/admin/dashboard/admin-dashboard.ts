import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { PageResponse } from '@/core/models/page.model';
import { Transaction } from '@/core/models/transaction.model';
import { User } from '@/core/models/user.model';
import { Wallet } from '@/core/models/wallet.model';
import { groupThousands } from '@/core/utils/number-format';
import { readResourceValue } from '@/core/utils/resource.util';
import {
  TRANSACTION_TYPE_LABELS,
  TRANSACTION_TYPE_TONES,
} from '@/shared/display/transaction-display';
import { SignedAmountPipe } from '@/shared/pipes/signed-amount.pipe';
import { TransactionReferencePipe } from '@/shared/pipes/transaction-reference.pipe';
import { WalletNumberPipe } from '@/shared/pipes/wallet-number.pipe';
import { Avatar } from '@/shared/ui/avatar/avatar';
import { Badge } from '@/shared/ui/badge/badge';
import { Loader } from '@/shared/ui/loader/loader';
import { PageHeader } from '@/shared/ui/page-header/page-header';
import { StatusMessage } from '@/shared/ui/status-message/status-message';

interface KpiCard {
  label: string;
  value: string;
  unit: string;
  route: string;
}

interface ChartDay {
  label: string;
  depositHeight: number;
  withdrawalHeight: number;
}

const WEEKDAY_LABELS = ['Dim', 'Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam'] as const;
const CHART_MAX_BAR_HEIGHT = 180;
const ONE_MILLION = 1_000_000;
const CHART_DAYS = 7;
const SAMPLE_SIZE = 100;

const dayKey = (date: Date): string => `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`;
@Component({
  selector: 'app-admin-dashboard',
  imports: [
    DatePipe,
    RouterLink,
    Avatar,
    Badge,
    PageHeader,
    StatusMessage,
    SignedAmountPipe,
    TransactionReferencePipe,
    WalletNumberPipe,
    Loader,
  ],
  templateUrl: './admin-dashboard.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-8' },
})
export class AdminDashboard {
  private readonly authService = inject(AuthService);

  private readonly usersResource = httpResource<PageResponse<User>>(() => ({
    url: API_ENDPOINTS.users.collection,
    params: { page: 0, size: 5, sort: 'createdAt,desc' },
  }));
  private readonly walletsResource = httpResource<PageResponse<Wallet>>(() => ({
    url: API_ENDPOINTS.wallets.collection,
    params: { page: 0, size: 200, sort: 'id' },
  }));
  private readonly transactionsResource = httpResource<PageResponse<Transaction>>(() => ({
    url: API_ENDPOINTS.transactions.collection,
    params: { page: 0, size: SAMPLE_SIZE, sort: 'createdAt,desc' },
  }));

  private readonly users = computed(() => readResourceValue(this.usersResource));
  private readonly wallets = computed(() => readResourceValue(this.walletsResource));
  private readonly transactions = computed(() => readResourceValue(this.transactionsResource));

  protected readonly hasError = computed(
    () =>
      !!this.usersResource.error() ||
      !!this.walletsResource.error() ||
      !!this.transactionsResource.error(),
  );

  protected reload(): void {
    this.usersResource.reload();
    this.walletsResource.reload();
    this.transactionsResource.reload();
  }

  /** Même forme que l'ancien payload du dashboard, reconstruit côté front. */
  protected readonly overview = computed(() => {
    const users = this.users();
    const wallets = this.wallets();
    const transactions = this.transactions();
    if (!users || !wallets || !transactions) return undefined;
    return {
      totalUsers: users.totalElements,
      totalWallets: wallets.totalElements,
      totalBalance: wallets.content.reduce((sum, wallet) => sum + wallet.balance, 0),
      totalTransactions: transactions.totalElements,
      recentUsers: users.content,
      recentTransactions: transactions.content.slice(0, 5),
      sample: transactions.content,
    };
  });

  protected readonly adminFullName = computed(() => {
    const user = this.authService.currentUser();
    return user ? `${user.firstName} ${user.lastName}` : 'Admin';
  });

  protected readonly kpiCards = computed<KpiCard[]>(() => {
    const overview = this.overview();
    if (!overview) return [];
    const balanceInMillions = (overview.totalBalance / ONE_MILLION).toLocaleString('fr-FR', {
      minimumFractionDigits: 1,
      maximumFractionDigits: 1,
    });
    return [
      {
        label: 'Utilisateurs',
        value: groupThousands(overview.totalUsers),
        unit: '',
        route: '/admin/users',
      },
      {
        label: 'Portefeuilles',
        value: groupThousands(overview.totalWallets),
        unit: '',
        route: '/admin/wallets',
      },
      { label: 'Solde cumulé', value: balanceInMillions, unit: 'M FCFA', route: '/admin/wallets' },
      {
        label: 'Transactions',
        value: groupThousands(overview.totalTransactions),
        unit: '',
        route: '/admin/transactions',
      },
    ];
  });

  protected readonly chartDays = computed<ChartDay[]>(() => {
    const sample = this.overview()?.sample ?? [];
    const today = new Date();
    const days = Array.from({ length: CHART_DAYS }, (_, index) => {
      const date = new Date(today);
      date.setDate(today.getDate() - (CHART_DAYS - 1 - index));
      return { date, deposit: 0, withdrawal: 0 };
    });
    const byKey = new Map(days.map((day) => [dayKey(day.date), day]));
    for (const transaction of sample) {
      const day = byKey.get(dayKey(new Date(transaction.createdAt)));
      if (!day) continue;
      if (transaction.type === 'DEPOSIT') day.deposit += transaction.amount;
      else day.withdrawal += transaction.amount;
    }
    const highest = Math.max(1, ...days.flatMap((day) => [day.deposit, day.withdrawal]));
    const toHeight = (value: number) => Math.round((value / highest) * CHART_MAX_BAR_HEIGHT);
    return days.map((day) => ({
      label: WEEKDAY_LABELS[day.date.getDay()],
      depositHeight: toHeight(day.deposit),
      withdrawalHeight: toHeight(day.withdrawal),
    }));
  });

  protected readonly typeLabels = TRANSACTION_TYPE_LABELS;
  protected readonly typeTones = TRANSACTION_TYPE_TONES;
}
