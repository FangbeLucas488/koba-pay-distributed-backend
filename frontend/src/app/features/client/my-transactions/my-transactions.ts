import { httpResource } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';

import { AuthService } from '@/core/auth/auth.service';
import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { PageResponse } from '@/core/models/page.model';
import { Transaction } from '@/core/models/transaction.model';
import { readResourceValue } from '@/core/utils/resource.util';
import {
  CLIENT_TRANSACTION_LABELS,
  TRANSACTION_TYPE_TONES,
  TRANSFER_LABELS,
  transferLabelOf,
} from '@/shared/display/transaction-display';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { SignedAmountPipe } from '@/shared/pipes/signed-amount.pipe';
import { TransactionReferencePipe } from '@/shared/pipes/transaction-reference.pipe';
import { Badge } from '@/shared/ui/badge/badge';
import { PageHeader } from '@/shared/ui/page-header/page-header';
import { Pagination } from '@/shared/ui/pagination/pagination';
import { StatusMessage } from '@/shared/ui/status-message/status-message';
import { Loader } from '@/shared/ui/loader/loader';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-my-transactions',
  imports: [
    DatePipe,
    Badge,
    PageHeader,
    Pagination,
    StatusMessage,
    FcfaPipe,
    SignedAmountPipe,
    TransactionReferencePipe,
    Loader,
  ],
  templateUrl: './my-transactions.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-7' },
})
export class MyTransactions {
  private readonly authService = inject(AuthService);

  protected readonly pageIndex = signal(0);

  protected readonly transactionsResource = httpResource<PageResponse<Transaction>>(() => {
    return this.authService.currentUser()
      ? {
          url: API_ENDPOINTS.transactions.me,
          params: { page: this.pageIndex(), size: PAGE_SIZE },
        }
      : undefined;
  });
  protected readonly transactionsPage = computed(() =>
    readResourceValue(this.transactionsResource),
  );

  protected typeLabelOf(transaction: Transaction): string {
    return transaction.counterparty
      ? transferLabelOf(transaction)
      : this.typeLabels[transaction.type];
  }
  protected readonly typeLabels = CLIENT_TRANSACTION_LABELS;
  protected readonly typeTones = TRANSACTION_TYPE_TONES;
}
