export interface MobileMoneyOperator {
  readonly code: string;
  readonly label: string;
}

/** Mobile Money operators available for deposits and withdrawals. */
export const MOBILE_MONEY_OPERATORS: readonly MobileMoneyOperator[] = [
  { code: 'ORANGE_MONEY', label: 'Orange Money' },
  { code: 'MTN_MOMO', label: 'MTN MoMo' },
  { code: 'MOOV_MONEY', label: 'Moov Money' },
  { code: 'WAVE', label: 'Wave' },
];
