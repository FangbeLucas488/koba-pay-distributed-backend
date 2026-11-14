import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type LoaderSize = 'sm' | 'md' | 'lg';
export type LoaderLayout = 'block' | 'inline';

const RING_CLASSES: Readonly<Record<LoaderSize, string>> = {
  sm: 'size-5 border-2',
  md: 'size-10 border-[3px]',
  lg: 'size-14 border-4',
};

const DOT_CLASSES: Readonly<Record<LoaderSize, string>> = {
  sm: 'hidden',
  md: 'size-2',
  lg: 'size-2.5',
};

/** Generic loading indicator. `block` fills a section, `inline` fits next to text or in a button. */
@Component({
  selector: 'app-loader',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <div
      role="status"
      aria-live="polite"
      class="flex items-center justify-center gap-4"
      [class]="layout() === 'block' ? 'flex-col py-16 text-center' : 'flex-row'"
    >
      <span class="relative grid shrink-0 place-items-center">
        <span
          class="loader-ring rounded-full border-green-50 border-t-green-700"
          [class]="ringClasses()"
        ></span>
        <span class="loader-dot absolute rounded-full bg-amber-400" [class]="dotClasses()"></span>
      </span>
      @if (message(); as text) {
        <p class="text-[15px] text-ink-muted">{{ text }}</p>
      } @else {
        <span class="sr-only">Chargement en cours</span>
      }
    </div>
  `,
  styles: `
    .loader-ring {
      animation: loader-spin 0.85s cubic-bezier(0.5, 0.15, 0.5, 0.85) infinite;
    }
    .loader-dot {
      animation: loader-pulse 1.4s ease-in-out infinite;
    }
    @keyframes loader-spin {
      to {
        transform: rotate(360deg);
      }
    }
    @keyframes loader-pulse {
      0%,
      100% {
        opacity: 0.35;
        transform: scale(0.7);
      }
      50% {
        opacity: 1;
        transform: scale(1);
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .loader-ring {
        animation-duration: 2.4s;
      }
      .loader-dot {
        animation: none;
      }
    }
  `,
})
export class Loader {
  /** Text shown under (block) or next to (inline) the spinner. Omit for a spinner only. */
  readonly message = input<string | undefined>();
  readonly size = input<LoaderSize>('md');
  readonly layout = input<LoaderLayout>('block');

  protected readonly ringClasses = computed(() => RING_CLASSES[this.size()]);
  protected readonly dotClasses = computed(() => DOT_CLASSES[this.size()]);
}
