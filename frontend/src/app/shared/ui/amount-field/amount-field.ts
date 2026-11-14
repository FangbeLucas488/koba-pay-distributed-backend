import { ChangeDetectionStrategy, Component, computed, input, model, output } from '@angular/core';
import { FormValueControl } from '@angular/forms/signals';

import { groupThousands } from '@/core/utils/number-format';

/**
 * Large amount input in FCFA. The bound value is the raw digits string ("50000"),
 * the displayed text is grouped by thousands ("50 000"). Usable with `[formField]`.
 */
@Component({
  selector: 'app-amount-field',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class:
      'flex h-16 items-center gap-3 rounded-[14px] border border-input-border bg-surface px-5 focus-within:outline-3 focus-within:outline-offset-2 focus-within:outline-amber-400',
    '[class.border-2]': 'hasError()',
    '[class.border-danger]': 'hasError()',
  },
  template: `
    <input
      class="min-w-0 flex-1 border-0 bg-transparent font-display text-[30px] font-bold text-ink outline-0 placeholder:text-ink-disabled"
      type="text"
      inputmode="numeric"
      autocomplete="off"
      [id]="inputId()"
      [value]="displayedAmount()"
      [placeholder]="placeholder()"
      [disabled]="disabled()"
      [attr.aria-invalid]="hasError() || null"
      (input)="onInput($event)"
      (blur)="touch.emit()"
    />
    <span class="text-base font-semibold text-ink-muted" aria-hidden="true">FCFA</span>
  `,
})
export class AmountField implements FormValueControl<string> {
  readonly value = model('');
  readonly invalid = input(false);
  readonly touched = input(false);
  readonly disabled = input(false);
  /** Forces the error style (e.g. business rule violated while the field is still untouched). */
  readonly highlightError = input(false);
  readonly touch = output<void>();

  readonly inputId = input.required<string>();
  readonly placeholder = input('50 000');

  protected readonly hasError = computed(
    () => (this.invalid() && this.touched()) || this.highlightError(),
  );
  protected readonly displayedAmount = computed(() =>
    this.value() ? groupThousands(this.value()) : '',
  );

  protected onInput(event: Event): void {
    const inputElement = event.target as HTMLInputElement;
    const digitsOnly = inputElement.value.replace(/\D/g, '').replace(/^0+(?=\d)/, '');
    this.value.set(digitsOnly);
    // Re-render the grouped text even when the digits did not change (e.g. a letter was typed).
    inputElement.value = digitsOnly ? groupThousands(digitsOnly) : '';
  }
}
