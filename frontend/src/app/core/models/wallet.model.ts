import { PageResponse } from '@/core/models/page.model';

export interface Wallet {
  id: number;
  userId: number;
  balance: number;
  currency: string;
  /** ISO-8601 date string. */
  createdAt: string;
  ownerFirstName: string;
  ownerLastName: string;
  ownerPhoneNumber: string;
}

export interface WalletBalanceResponse {
  walletId: number;
  balance: number;
  currency: string;
}

export type WalletPage = PageResponse<Wallet>;
