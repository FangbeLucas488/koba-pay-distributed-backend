import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';

/** Row of preset amount chips displayed under an amount field. */
@Component({
  selector: 'app-quick-amounts',
  imports: [FcfaPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-wrap gap-2' },
  template: `
    @for (amount of amounts(); track amount) {
      <button
        type="button"
        class="h-11 cursor-pointer rounded-full border px-[18px] text-[15px] font-medium disabled:cursor-not-allowed"
        [class]="
          amount === selectedAmount()
            ? 'border-green-700 bg-green-50 text-green-800'
            : 'border-line-strong bg-surface text-ink'
        "
        [attr.aria-pressed]="amount === selectedAmount()"
        [disabled]="disabled()"
        (click)="amountSelected.emit(amount)"
      >
        {{ amount | fcfa }}
      </button>
    }
  `,
})
export class QuickAmounts {
  readonly amounts = input.required<readonly number[]>();
  readonly selectedAmount = input<number | null>(null);
  readonly disabled = input(false);
  readonly amountSelected = output<number>();
}
