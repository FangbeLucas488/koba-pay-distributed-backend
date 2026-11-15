import { describe, expect, it } from 'vitest';

import { FcfaPipe } from './fcfa.pipe';
import { InitialsPipe } from './initials.pipe';
import { SignedAmountPipe } from './signed-amount.pipe';
import { TransactionReferencePipe } from './transaction-reference.pipe';

describe('display pipes', () => {
  it('groups FCFA amounts by thousands with a non-breaking space', () => {
    const pipe = new FcfaPipe();
    expect(pipe.transform(245000)).toBe('245\u00A0000');
    expect(pipe.transform(1120500)).toBe('1\u00A0120\u00A0500');
    expect(pipe.transform(0)).toBe('0');
    expect(pipe.transform(null)).toBe('0');
  });

  it('signs amounts according to the transaction type', () => {
    const pipe = new SignedAmountPipe();
    expect(pipe.transform(50000, 'DEPOSIT')).toBe('+ 50\u00A0000 FCFA');
    expect(pipe.transform(25000, 'WITHDRAWAL')).toBe('\u2212 25\u00A0000 FCFA');
  });

  it('builds initials from a full name', () => {
    const pipe = new InitialsPipe();
    expect(pipe.transform('Koné Awa')).toBe('KA');
    expect(pipe.transform('Administrateur KobaPay')).toBe('AK');
    expect(pipe.transform('')).toBe('');
  });

  it('shortens UUID references but keeps business references', () => {
    const pipe = new TransactionReferencePipe();
    expect(pipe.transform('3f2a91bc-1111-4222-8333-444455556666')).toBe('TX-3F2A91BC');
    expect(pipe.transform('TX-90412')).toBe('TX-90412');
  });
});
