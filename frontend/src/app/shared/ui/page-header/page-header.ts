import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Page title block. Projected content is displayed on the right (actions, avatar...). */
@Component({
  selector: 'app-page-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-wrap items-center justify-between gap-4' },
  template: `
    <div class="flex flex-col gap-1">
      <h1 class="text-page">{{ title() }}</h1>
      @if (subtitle()) {
        <p class="text-base text-ink-muted">{{ subtitle() }}</p>
      }
    </div>
    <ng-content />
  `,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly subtitle = input<string>();
}
