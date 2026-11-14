import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type BrandMarkVariant = 'auth' | 'client' | 'admin';

const MARK_CLASSES: Record<BrandMarkVariant, string> = {
  auth: 'size-10 rounded-lg bg-amber-400 text-ink text-[22px]',
  client: 'size-9 rounded-md bg-green-700 text-amber-400 text-[20px]',
  admin: 'size-9 rounded-md bg-amber-400 text-ink text-[20px]',
};

const LABEL_CLASSES: Record<BrandMarkVariant, string> = {
  auth: 'text-2xl',
  client: 'text-[21px]',
  admin: 'text-[20px] leading-[1.1]',
};

/** "K" logo square followed by the KobaPay wordmark. */
@Component({
  selector: 'app-brand-mark',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex items-center gap-3', '[class.px-2]': "variant() !== 'auth'" },
  template: `
    <div
      class="flex items-center justify-center font-display font-bold"
      [class]="markClasses()"
      aria-hidden="true"
    >
      K
    </div>
    @if (variant() === 'admin') {
      <div class="flex flex-col">
        <span class="font-display font-bold" [class]="labelClasses()">KobaPay</span>
        <span class="text-[13px] text-on-dark">Administration</span>
      </div>
    } @else {
      <span class="font-display font-bold" [class]="labelClasses()">KobaPay</span>
    }
  `,
})
export class BrandMark {
  readonly variant = input<BrandMarkVariant>('auth');

  protected readonly markClasses = computed(() => MARK_CLASSES[this.variant()]);
  protected readonly labelClasses = computed(() => LABEL_CLASSES[this.variant()]);
}
