export const walletNumber = (walletId: number): string => `WL-${String(walletId).padStart(4, '0')}`;
