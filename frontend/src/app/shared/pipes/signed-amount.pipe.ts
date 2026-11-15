import { Pipe, PipeTransform } from '@angular/core';

import { TransactionType } from '@/core/models/transaction.model';
import { groupThousands } from '@/core/utils/number-format';

/** `50000 | signedAmount: 'DEPOSIT'` -> "+ 50 000 FCFA", withdrawals use a real minus sign. */
@Pipe({ name: 'signedAmount' })
export class SignedAmountPipe implements PipeTransform {
  transform(amount: number, type: TransactionType): string {
    const sign = type === 'DEPOSIT' ? '+' : '\u2212';
    return `${sign} ${groupThousands(amount)} FCFA`;
  }
}
