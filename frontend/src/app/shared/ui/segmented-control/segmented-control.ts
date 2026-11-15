import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';

export interface SegmentedOption<TValue extends string> {
  value: TValue;
  label: string;
}

const SIZE_CLASSES = {
  md: 'h-11 px-7',
  sm: 'h-10 px-4',
} as const;

/** Pill-shaped single-choice toggle (e.g. "Dépôt" / "Retrait"). */
@Component({
  selector: 'app-segmented-control',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'flex max-w-full gap-1 rounded-[14px] bg-sand-100 p-1',
    role: 'group',
    '[attr.aria-label]': 'groupLabel()',
  },
  template: `
    @for (option of options(); track option.value) {
      <button
        type="button"
        class="cursor-pointer rounded-md text-[15px] font-semibold disabled:cursor-not-allowed"
        [class]="buttonSizeClasses()"
        [class.bg-surface]="option.value === value()"
        [class.text-green-800]="option.value === value()"
        [class.text-ink-2]="option.value !== value()"
        [attr.aria-pressed]="option.value === value()"
        [disabled]="disabled()"
        (click)="value.set(option.value)"
      >
        {{ option.label }}
      </button>
    }
  `,
})
export class SegmentedControl<TValue extends string = string> {
  readonly options = input.required<readonly SegmentedOption<TValue>[]>();
  readonly groupLabel = input.required<string>();
  readonly size = input<keyof typeof SIZE_CLASSES>('md');
  readonly disabled = input(false);
  readonly value = model.required<TValue>();

  protected readonly buttonSizeClasses = computed(() => SIZE_CLASSES[this.size()]);
}
