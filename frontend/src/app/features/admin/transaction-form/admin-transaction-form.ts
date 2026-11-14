import { httpResource } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { disabled, form, FormField, required, submit, validate } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { User } from '@/core/models/user.model';
import { walletNumber } from '@/core/utils/wallet.util';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { ADMIN_QUICK_AMOUNTS } from '@/core/constants/transaction-fees';
import { PageResponse } from '@/core/models/page.model';
import { Transaction, TransactionType } from '@/core/models/transaction.model';
import { Wallet } from '@/core/models/wallet.model';
import { TransactionService } from '@/core/services/transaction.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import { groupThousands } from '@/core/utils/number-format';
import { readResourceValue } from '@/core/utils/resource.util';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { TransactionReferencePipe } from '@/shared/pipes/transaction-reference.pipe';
import { AmountField } from '@/shared/ui/amount-field/amount-field';
import { FieldError } from '@/shared/ui/field-error/field-error';
import { Icon } from '@/shared/ui/icon/icon';
import { QuickAmounts } from '@/shared/ui/quick-amounts/quick-amounts';
import { SegmentedControl, SegmentedOption } from '@/shared/ui/segmented-control/segmented-control';
import { StatusMessage } from '@/shared/ui/status-message/status-message';

interface TransactionFormModel {
  walletId: string;
  amount: string;
}

interface WalletOption {
  id: number;
  label: string;
}

/** Number of wallets proposed in the selector. */
const WALLET_OPTIONS_COUNT = 200;

const TYPE_OPTIONS: readonly SegmentedOption<TransactionType>[] = [
  { value: 'DEPOSIT', label: 'Dépôt' },
  { value: 'WITHDRAWAL', label: 'Retrait' },
];

/**
 * Back-office transaction screen.
 * - `/admin/transactions/new`: records a deposit or a withdrawal on a wallet.
 * - `/admin/transactions/:id`: read-only consultation of an existing transaction.
 */
@Component({
  selector: 'app-admin-transaction-form',
  imports: [
    FormField,
    RouterLink,
    AmountField,
    FieldError,
    Icon,
    QuickAmounts,
    SegmentedControl,
    StatusMessage,
    FcfaPipe,
    TransactionReferencePipe,
  ],
  templateUrl: './admin-transaction-form.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-7' },
})
export class AdminTransactionForm {
  private readonly router = inject(Router);
  private readonly transactionService = inject(TransactionService);

  /** Route parameter `:id`. Absent on the creation route. */
  readonly id = input<string | undefined>();

  protected readonly isConsultation = computed(() => this.id() !== undefined);

  protected readonly transactionResource = httpResource<Transaction>(() => {
    const transactionId = this.id();
    return transactionId === undefined
      ? undefined
      : { url: API_ENDPOINTS.transactions.byId(Number(transactionId)) };
  });
  protected readonly viewedTransaction = computed(() =>
    readResourceValue(this.transactionResource),
  );

  protected readonly walletsResource = httpResource<PageResponse<Wallet>>(() => ({
    url: API_ENDPOINTS.wallets.collection,
    params: { page: 0, size: WALLET_OPTIONS_COUNT, sort: 'id' },
  }));
  private readonly wallets = computed(() => readResourceValue(this.walletsResource)?.content ?? []);

  private readonly usersResource = httpResource<PageResponse<User>>(() => ({
    url: API_ENDPOINTS.users.collection,
    params: { page: 0, size: WALLET_OPTIONS_COUNT },
  }));

  private readonly ownerNames = computed(
    () =>
      new Map(
        (readResourceValue(this.usersResource)?.content ?? []).map((user) => [
          user.id,
          `${user.firstName} ${user.lastName}`.trim(),
        ]),
      ),
  );

  private ownerNameOf(userId: number): string {
    return this.ownerNames().get(userId) ?? `Utilisateur #${userId}`;
  }
  protected readonly transactionType = signal<TransactionType>('DEPOSIT');

  private readonly transactionModel = signal<TransactionFormModel>({ walletId: '', amount: '' });

  protected readonly transactionForm = form(this.transactionModel, (path) => {
    disabled(path.walletId, () => this.isConsultation());
    disabled(path.amount, () => this.isConsultation());

    required(path.walletId, { message: 'Choisissez un portefeuille.' });
    validate(path.amount, ({ value }) => {
      if (!value()) return { kind: 'required', message: 'Saisissez un montant.' };
      return Number(value()) > 0
        ? null
        : { kind: 'min', message: 'Le montant doit être supérieur à 0.' };
    });
  });

  protected readonly walletOptions = computed<WalletOption[]>(() => {
    const options = this.wallets().map((wallet) => ({
      id: wallet.id,
      label: `${walletNumber(wallet.id)} · ${this.ownerNameOf(wallet.userId)}`,
    }));
    const transaction = this.viewedTransaction();
    const isMissing = transaction && !options.some((option) => option.id === transaction.walletId);
    return isMissing
      ? [...options, { id: transaction.walletId, label: walletNumber(transaction.walletId) }]
      : options;
  });

  protected readonly selectedWallet = computed(() =>
    this.wallets().find((wallet) => String(wallet.id) === this.transactionModel().walletId),
  );

  protected readonly amountValue = computed(() => Number(this.transactionModel().amount) || 0);
  protected readonly isWithdrawal = computed(() => this.transactionType() === 'WITHDRAWAL');
  protected readonly hasInsufficientFunds = computed(
    () =>
      !this.isConsultation() &&
      this.isWithdrawal() &&
      this.amountValue() > (this.selectedWallet()?.balance ?? 0),
  );
  protected readonly balanceAfter = computed(() => {
    if (this.isConsultation()) return this.viewedTransaction()?.balanceAfter ?? null;
    const currentBalance = this.selectedWallet()?.balance ?? 0;
    return this.isWithdrawal()
      ? currentBalance - this.amountValue()
      : currentBalance + this.amountValue();
  });
  protected readonly signedAmountLabel = computed(
    () => `${this.isWithdrawal() ? '\u2212' : '+'} ${groupThousands(this.amountValue())} FCFA`,
  );

  protected readonly typeOptions = TYPE_OPTIONS;
  protected readonly quickAmounts = ADMIN_QUICK_AMOUNTS;
  protected readonly submissionError = signal<string | null>(null);
  protected readonly isSubmitting = signal(false);

  constructor() {
    // Creation: select the first wallet once the list is loaded.
    effect(() => {
      const firstWallet = this.wallets()[0];
      if (this.isConsultation() || !firstWallet) return;
      untracked(() => {
        if (!this.transactionModel().walletId) {
          this.transactionModel.update((model) => ({ ...model, walletId: String(firstWallet.id) }));
        }
      });
    });

    // Consultation: fill the form with the loaded transaction.
    effect(() => {
      const transaction = this.viewedTransaction();
      if (!transaction) return;
      untracked(() => {
        this.transactionType.set(transaction.type);
        this.transactionModel.set({
          walletId: String(transaction.walletId),
          amount: String(transaction.amount),
        });
      });
    });
  }

  protected selectQuickAmount(amount: number): void {
    this.transactionForm.amount().value.set(String(amount));
  }

  protected onSubmit(event: Event): void {
    event.preventDefault();
    if (this.isConsultation() || this.hasInsufficientFunds()) return;
    void submit(this.transactionForm, async () => {
      this.submissionError.set(null);
      this.isSubmitting.set(true);
      try {
        await firstValueFrom(
          this.transactionService.create({
            walletId: Number(this.transactionModel().walletId),
            type: this.transactionType(),
            amount: this.amountValue(),
          }),
        );
        await this.router.navigate(['/admin/transactions']);
      } catch (error) {
        this.submissionError.set(
          extractErrorMessage(error, "L'enregistrement de la transaction a échoué."),
        );
      } finally {
        this.isSubmitting.set(false);
      }
    });
  }

  protected readonly recapWalletNumber = computed(() => {
    const id = this.selectedWallet()?.id ?? this.viewedTransaction()?.walletId;
    return id === undefined ? '' : walletNumber(id);
  });
  protected readonly recapOwnerName = computed(() => {
    const wallet = this.selectedWallet();
    return wallet ? this.ownerNameOf(wallet.userId) : '';
  });
}
