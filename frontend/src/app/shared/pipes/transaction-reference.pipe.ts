import { Pipe, PipeTransform } from '@angular/core';

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-/i;

/** Shortens UUID references for tables: "3f2a91bc-…" -> "TX-3F2A91BC". Other references are kept. */
@Pipe({ name: 'transactionReference' })
export class TransactionReferencePipe implements PipeTransform {
  transform(reference: string): string {
    return UUID_PATTERN.test(reference) ? `TX-${reference.slice(0, 8).toUpperCase()}` : reference;
  }
}
