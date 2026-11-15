import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';

import { Icon } from '@/shared/ui/icon/icon';

/** Search input with a leading magnifier icon and a visually hidden label. */
@Component({
  selector: 'app-search-field',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'relative block min-w-0 flex-[1_1_280px]' },
  template: `
    <label class="sr-only" [for]="inputId()">{{ label() }}</label>
    <app-icon name="search" class="absolute top-[15px] left-3.5 text-ink-muted" [size]="18" />
    <input
      class="field pl-[42px]"
      type="search"
      [id]="inputId()"
      [placeholder]="placeholder()"
      [value]="value()"
      (input)="value.set($any($event.target).value)"
    />
  `,
})
export class SearchField {
  readonly inputId = input.required<string>();
  readonly label = input.required<string>();
  readonly placeholder = input('');
  readonly value = model('');
}
