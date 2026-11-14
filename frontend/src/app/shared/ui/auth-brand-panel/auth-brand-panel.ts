import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { BrandMark } from '@/shared/ui/brand-mark/brand-mark';

/**
 * Dark green brand panel shared by the login and register pages.
 * Projected content: default slot = headline block, `[panelFooter]` = bottom block.
 * Both projected blocks must carry the `relative` class to stack above the decorative circles.
 */
@Component({
  selector: 'app-auth-brand-panel',
  imports: [BrandMark],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class:
      'relative flex min-w-0 flex-col justify-between gap-12 overflow-hidden bg-green-950 px-14 py-12 text-white',
    '[style.flex]': "'1 1 ' + basis() + 'px'",
  },
  template: `
    <svg
      aria-hidden="true"
      width="520"
      height="520"
      viewBox="0 0 520 520"
      fill="none"
      class="absolute top-[-160px] right-[-180px]"
    >
      <circle cx="260" cy="260" r="120" stroke="#F2A33A" stroke-opacity="0.35" stroke-width="2" />
      <circle cx="260" cy="260" r="180" stroke="#F2A33A" stroke-opacity="0.22" stroke-width="2" />
      <circle cx="260" cy="260" r="240" stroke="#F2A33A" stroke-opacity="0.12" stroke-width="2" />
    </svg>
    <app-brand-mark class="relative" variant="auth" />
    <ng-content />
    <ng-content select="[panelFooter]" />
  `,
})
export class AuthBrandPanel {
  /** Flex basis in pixels (520 on login, 440 on register). */
  readonly basis = input(520);
}
