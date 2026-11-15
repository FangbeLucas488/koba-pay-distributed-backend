import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Placeholder block with a soft shimmer. Compose several to mimic the final layout. */
@Component({
  selector: 'app-skeleton',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'skeleton relative block overflow-hidden bg-sand-100',
    'aria-hidden': 'true',
    '[style.width]': 'width()',
    '[style.height]': 'height()',
    '[style.border-radius]': 'radius()',
  },
  template: '',
  styles: `
    .skeleton::after {
      content: '';
      position: absolute;
      inset: 0;
      transform: translateX(-100%);
      background: linear-gradient(90deg, transparent, rgb(255 255 255 / 0.65), transparent);
      animation: skeleton-shimmer 1.6s ease-in-out infinite;
    }
    @keyframes skeleton-shimmer {
      to {
        transform: translateX(100%);
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .skeleton::after {
        animation: none;
      }
    }
  `,
})
export class Skeleton {
  readonly width = input('100%');
  readonly height = input('1rem');
  readonly radius = input('10px');
}
