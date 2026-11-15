import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';

/** "Page 1 sur 12" with previous / next buttons. `pageIndex` is zero-based. */
@Component({
  selector: 'app-pagination',
  imports: [FcfaPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'flex flex-wrap items-center justify-between gap-3 border-t border-sand-100 px-6 py-4',
  },
  template: `
    <span class="text-[15px] text-ink-muted"
      >Page {{ pageIndex() + 1 | fcfa }} sur {{ totalPages() | fcfa }}</span
    >
    <div class="flex gap-2">
      <button
        type="button"
        class="h-11 rounded-md border px-[18px] font-semibold"
        [class]="
          hasPrevious()
            ? 'cursor-pointer border-line-strong bg-surface'
            : 'cursor-not-allowed border-line bg-ground text-ink-disabled'
        "
        [disabled]="!hasPrevious()"
        (click)="pageChange.emit(pageIndex() - 1)"
      >
        Précédent
      </button>
      <button
        type="button"
        class="h-11 rounded-md border px-[18px] font-semibold"
        [class]="
          hasNext()
            ? 'cursor-pointer border-line-strong bg-surface'
            : 'cursor-not-allowed border-line bg-ground text-ink-disabled'
        "
        [disabled]="!hasNext()"
        (click)="pageChange.emit(pageIndex() + 1)"
      >
        Suivant
      </button>
    </div>
  `,
})
export class Pagination {
  readonly pageIndex = input.required<number>();
  readonly totalPages = input.required<number>();
  readonly pageChange = output<number>();

  protected readonly hasPrevious = computed(() => this.pageIndex() > 0);
  protected readonly hasNext = computed(() => this.pageIndex() + 1 < this.totalPages());
}
