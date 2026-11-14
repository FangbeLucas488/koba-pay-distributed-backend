import { TransactionType } from '@/core/models/transaction.model';

/**
 * Fees (in FCFA) displayed in the operation recap, as shown in the mockup.
 * Display only: the backend remains the source of truth for the real amounts.
 */
export const TRANSACTION_FEES: Readonly<Record<TransactionType, number>> = {
  DEPOSIT: 0,
  WITHDRAWAL: 0,
};

/** Quick-pick amounts proposed under the amount field. */
export const CLIENT_QUICK_AMOUNTS: readonly number[] = [10_000, 25_000, 50_000, 100_000];
export const ADMIN_QUICK_AMOUNTS: readonly number[] = [10_000, 50_000, 300_000];
