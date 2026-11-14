import { Pipe, PipeTransform } from '@angular/core';

import { groupThousands } from '@/core/utils/number-format';

/** `245000 | fcfa` -> "245 000" (the unit is rendered by the template). */
@Pipe({ name: 'fcfa' })
export class FcfaPipe implements PipeTransform {
  transform(amount: number | null | undefined): string {
    return groupThousands(amount ?? 0);
  }
}
