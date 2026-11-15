import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { InitialsPipe } from '@/shared/pipes/initials.pipe';

export type AvatarTone = 'amber' | 'soft' | 'dark';

const AVATAR_TONE_CLASSES: Record<AvatarTone, string> = {
  amber: 'bg-amber-400 text-ink',
  soft: 'bg-green-100 text-green-800',
  dark: 'bg-green-700 text-white',
};

/** Round avatar showing the initials of a person. */
@Component({
  selector: 'app-avatar',
  imports: [InitialsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'flex flex-none items-center justify-center rounded-full font-semibold',
    '[class]': 'toneClasses()',
    '[style.width.px]': 'size()',
    '[style.height.px]': 'size()',
    '[class.text-[14px]]': 'size() <= 40',
    '[class.text-[20px]]': 'size() >= 56',
    'aria-hidden': 'true',
  },
  template: `{{ fullName() | initials }}`,
})
export class Avatar {
  readonly fullName = input.required<string>();
  readonly size = input(44);
  readonly tone = input<AvatarTone>('amber');

  protected readonly toneClasses = computed(() => AVATAR_TONE_CLASSES[this.tone()]);
}
