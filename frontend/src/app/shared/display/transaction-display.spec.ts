import { describe, expect, it } from 'vitest';

import { transferLabelOf } from './transaction-display';

describe('transferLabelOf', () => {
  it('labels the sender leg of a regular transfer', () => {
    expect(transferLabelOf({ type: 'WITHDRAWAL' })).toBe('Transfert envoyé');
  });

  it('labels the recipient leg of a regular transfer', () => {
    expect(transferLabelOf({ type: 'DEPOSIT' })).toBe('Transfert reçu');
  });

  it('flags the original legs once the transfer has been reversed', () => {
    const reversedAt = '2026-10-20T10:00:00Z';

    expect(transferLabelOf({ type: 'WITHDRAWAL', reversedAt })).toBe('Transfert envoyé (annulé)');
    expect(transferLabelOf({ type: 'DEPOSIT', reversedAt })).toBe('Transfert reçu (annulé)');
  });

  it('labels the refund received by the sender', () => {
    expect(
      transferLabelOf({ type: 'DEPOSIT', reversalOfTransferReference: 'some-reference' }),
    ).toBe('Transfert remboursé');
  });

  it('labels the money taken back from the recipient', () => {
    expect(
      transferLabelOf({ type: 'WITHDRAWAL', reversalOfTransferReference: 'some-reference' }),
    ).toBe('Transfert annulé');
  });
});
