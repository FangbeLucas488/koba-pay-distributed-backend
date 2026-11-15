import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import { Icon } from '@/shared/ui/icon/icon';

export type StatusMessageKind = 'loading' | 'error' | 'empty';

/** Loading, error and empty states shared by every data-driven page. */
@Component({
  selector: 'app-status-message',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @switch (kind()) {
      @case ('error') {
        <div class="alert-danger" role="alert">
          <app-icon name="alert-triangle" />
          <span class="flex flex-wrap items-center gap-x-3 gap-y-1">
            {{ message() }}
            <button
              type="button"
              class="cursor-pointer font-semibold underline"
              (click)="retry.emit()"
            >
              Réessayer
            </button>
          </span>
        </div>
      }
      @case ('loading') {
        <p class="py-6 text-center text-[15px] text-ink-muted" role="status">{{ message() }}</p>
      }
      @default {
        <p class="py-6 text-center text-[15px] text-ink-muted">{{ message() }}</p>
      }
    }
  `,
})
export class StatusMessage {
  readonly kind = input.required<StatusMessageKind>();
  readonly message = input.required<string>();
  readonly retry = output<void>();
}
