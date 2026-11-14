import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type BadgeTone = 'success' | 'warning' | 'danger' | 'neutral';

const BADGE_TONE_CLASSES: Record<BadgeTone, string> = {
  success: 'badge badge-deposit',
  warning: 'badge badge-withdrawal',
  danger: 'badge badge-alert',
  neutral: 'badge badge-neutral',
};

/** Rounded status pill (design-system `.badge`). */
@Component({
  selector: 'app-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span [class]="toneClasses()"><ng-content /></span>`,
})
export class Badge {
  readonly tone = input<BadgeTone>('neutral');

  protected readonly toneClasses = computed(() => BADGE_TONE_CLASSES[this.tone()]);
}
