import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

import { ToastKind, ToastService } from '@/core/services/toast.service';

interface ToastAppearance {
  iconWrapper: string;
  progressBar: string;
  role: 'status' | 'alert';
}

const TOAST_APPEARANCE: Readonly<Record<ToastKind, ToastAppearance>> = {
  success: {
    iconWrapper: 'bg-green-50 text-green-700',
    progressBar: 'bg-green-700',
    role: 'status',
  },
  error: { iconWrapper: 'bg-danger-bg text-danger', progressBar: 'bg-danger', role: 'alert' },
  info: { iconWrapper: 'bg-sand-100 text-ink-2', progressBar: 'bg-ink-muted', role: 'status' },
};

/** Mount once in the root component. Renders every toast pushed through `ToastService`. */
@Component({
  selector: 'app-toast-container',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      aria-label="Notifications"
      class="pointer-events-none fixed top-4 right-4 z-50 flex w-[min(400px,calc(100vw-2rem))] flex-col gap-3"
    >
      @for (toast of toastService.toasts(); track toast.id) {
        <div
          class="toast group pointer-events-auto relative overflow-hidden rounded-xl border border-line bg-surface shadow-lg"
          animate.leave="toast-leave"
          [attr.role]="appearance[toast.kind].role"
        >
          <div class="flex items-start gap-3.5 p-4 pr-3">
            <span
              class="grid size-9 shrink-0 place-items-center rounded-full"
              [class]="appearance[toast.kind].iconWrapper"
            >
              @switch (toast.kind) {
                @case ('success') {
                  <svg
                    viewBox="0 0 24 24"
                    class="size-5"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.4"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    aria-hidden="true"
                  >
                    <path d="M5 12.5l4.5 4.5L19 7.5" />
                  </svg>
                }
                @case ('error') {
                  <svg
                    viewBox="0 0 24 24"
                    class="size-5"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    aria-hidden="true"
                  >
                    <circle cx="12" cy="12" r="9" />
                    <path d="M12 8v5M12 16.5v.01" />
                  </svg>
                }
                @default {
                  <svg
                    viewBox="0 0 24 24"
                    class="size-5"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    aria-hidden="true"
                  >
                    <circle cx="12" cy="12" r="9" />
                    <path d="M12 11v5M12 7.5v.01" />
                  </svg>
                }
              }
            </span>

            <div class="flex min-w-0 flex-1 flex-col gap-0.5 pt-0.5">
              <p class="text-[15px] font-semibold">{{ toast.title }}</p>
              @if (toast.message; as text) {
                <p class="text-[14px]/normal text-ink-2">{{ text }}</p>
              }
            </div>

            <button
              type="button"
              class="grid size-8 shrink-0 cursor-pointer place-items-center rounded-lg text-ink-muted hover:bg-sand-100"
              aria-label="Fermer la notification"
              (click)="toastService.dismiss(toast.id)"
            >
              <svg
                viewBox="0 0 24 24"
                class="size-4"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                aria-hidden="true"
              >
                <path d="M6 6l12 12M18 6L6 18" />
              </svg>
            </button>
          </div>

          <!-- The progress bar is also the timer: the toast is removed when it ends. -->
          <div class="h-[3px] w-full bg-sand-100">
            <div
              class="toast-progress h-full origin-left group-focus-within:[animation-play-state:paused] group-hover:[animation-play-state:paused]"
              [class]="appearance[toast.kind].progressBar"
              [style.--toast-duration]="toast.durationMs + 'ms'"
              (animationend)="toastService.dismiss(toast.id)"
            ></div>
          </div>
        </div>
      }
    </section>
  `,
  styles: `
    .toast {
      animation: toast-in 320ms cubic-bezier(0.16, 1, 0.3, 1) both;
    }
    .toast-leave {
      animation: toast-out 200ms ease-in forwards;
    }
    .toast-progress {
      animation: toast-progress var(--toast-duration) linear forwards;
    }
    @keyframes toast-in {
      from {
        opacity: 0;
        transform: translateX(32px) scale(0.96);
      }
      to {
        opacity: 1;
        transform: none;
      }
    }
    @keyframes toast-out {
      to {
        opacity: 0;
        transform: translateX(32px) scale(0.96);
      }
    }
    @keyframes toast-progress {
      from {
        transform: scaleX(1);
      }
      to {
        transform: scaleX(0);
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .toast,
      .toast-leave {
        animation-duration: 1ms;
      }
    }
  `,
})
export class ToastContainer {
  protected readonly toastService = inject(ToastService);
  protected readonly appearance = TOAST_APPEARANCE;
}
