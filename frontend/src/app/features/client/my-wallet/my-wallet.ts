import { httpResource } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { ClientWalletStore } from '@/core/services/client-wallet.store';
import { readResourceValue } from '@/core/utils/resource.util';
import { PageResponse } from '@/core/models/page.model';
import { Transaction } from '@/core/models/transaction.model';
import {
  CLIENT_TRANSACTION_LABELS,
  TRANSACTION_STATUS_LABELS,
  TRANSACTION_STATUS_TONES,
} from '@/shared/display/transaction-display';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { SignedAmountPipe } from '@/shared/pipes/signed-amount.pipe';
import { TransactionReferencePipe } from '@/shared/pipes/transaction-reference.pipe';
import { Avatar } from '@/shared/ui/avatar/avatar';
import { Badge } from '@/shared/ui/badge/badge';
import { Icon } from '@/shared/ui/icon/icon';
import { PageHeader } from '@/shared/ui/page-header/page-header';
import { StatusMessage } from '@/shared/ui/status-message/status-message';
import { WalletNumberPipe } from '@/shared/pipes/wallet-number.pipe';
import { Loader } from '@/shared/ui/loader/loader';

/** Number of operations listed in "Transactions récentes". */
const RECENT_TRANSACTIONS_COUNT = 6;
/** Operations fetched at once; the monthly totals are computed from them. */
const TRANSACTIONS_FETCH_SIZE = 100;

@Component({
  selector: 'app-my-wallet',
  imports: [
    DatePipe,
    RouterLink,
    Avatar,
    Badge,
    Icon,
    PageHeader,
    StatusMessage,
    FcfaPipe,
    SignedAmountPipe,
    TransactionReferencePipe,
    WalletNumberPipe,
    Loader,
  ],
  templateUrl: './my-wallet.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-8' },
})
export class MyWallet {
  private readonly authService = inject(AuthService);
  protected readonly walletStore = inject(ClientWalletStore);

  protected readonly currentUser = this.authService.currentUser;
  protected readonly firstName = computed(() => this.currentUser()?.firstName.split(' ')[0] ?? '');
  protected readonly fullName = computed(() => {
    const user = this.currentUser();
    return user ? `${user.firstName} ${user.lastName}` : '';
  });

  protected readonly transactionsResource = httpResource<PageResponse<Transaction>>(() => {
    return this.currentUser()
      ? {
          url: API_ENDPOINTS.transactions.me,
          params: { page: 0, size: TRANSACTIONS_FETCH_SIZE, sort: 'createdAt,desc' },
        }
      : undefined;
  });

  private readonly transactions = computed(
    () => readResourceValue(this.transactionsResource)?.content ?? [],
  );

  protected readonly recentTransactions = computed(() =>
    this.transactions().slice(0, RECENT_TRANSACTIONS_COUNT),
  );

  /** Successful deposits of the current calendar month. */
  protected readonly monthlyDepositTotal = computed(() => this.sumCurrentMonth('DEPOSIT'));
  /** Successful withdrawals of the current calendar month. */
  protected readonly monthlyWithdrawalTotal = computed(() => this.sumCurrentMonth('WITHDRAWAL'));

  protected readonly statusLabels = TRANSACTION_STATUS_LABELS;
  protected readonly statusTones = TRANSACTION_STATUS_TONES;
  protected readonly typeLabels = CLIENT_TRANSACTION_LABELS;

  protected reload(): void {
    this.walletStore.reload();
    this.transactionsResource.reload();
  }

  private sumCurrentMonth(type: Transaction['type']): number {
    const now = new Date();
    return this.transactions()
      .filter((transaction) => {
        const date = new Date(transaction.createdAt);
        return (
          transaction.type === type &&
          transaction.status === 'SUCCESS' &&
          date.getFullYear() === now.getFullYear() &&
          date.getMonth() === now.getMonth()
        );
      })
      .reduce((total, transaction) => total + transaction.amount, 0);
  }
}
