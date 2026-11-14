import {
  ChangeDetectionStrategy,
  Component,
  effect,
  ElementRef,
  input,
  output,
  viewChild,
} from '@angular/core';

import { Icon } from '@/shared/ui/icon/icon';

/**
 * Destructive confirmation modal built on the native `<dialog>` element
 * (focus trap, Escape key and top-layer rendering come for free).
 */
@Component({
  selector: 'app-confirm-dialog',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog
      #dialogElement
      class="m-auto w-[min(440px,calc(100%-48px))] flex-col gap-5 rounded-2xl bg-surface p-8 text-ink open:flex"
      aria-labelledby="confirm-dialog-title"
      (close)="onNativeClose()"
    >
      <div
        class="flex size-12 items-center justify-center rounded-[14px] bg-danger-bg text-danger-text"
      >
        <app-icon name="trash" [size]="24" />
      </div>
      <div class="flex flex-col gap-2">
        <h2 id="confirm-dialog-title" class="font-display text-2xl font-bold">{{ title() }}</h2>
        <p class="text-base/normal text-ink-2">{{ message() }}</p>
      </div>
      <div class="flex flex-wrap justify-end gap-3">
        <button
          type="button"
          class="btn btn-secondary px-[22px]"
          [disabled]="isBusy()"
          (click)="cancelled.emit()"
        >
          Annuler
        </button>
        <button
          type="button"
          class="btn btn-danger px-[22px]"
          [disabled]="isBusy()"
          (click)="confirmed.emit()"
        >
          {{ isBusy() ? 'Suppression…' : confirmLabel() }}
        </button>
      </div>
    </dialog>
  `,
})
export class ConfirmDialog {
  readonly isOpen = input.required<boolean>();
  readonly title = input.required<string>();
  readonly message = input('Cette action est définitive.');
  readonly confirmLabel = input('Supprimer');
  readonly isBusy = input(false);

  readonly confirmed = output<void>();
  readonly cancelled = output<void>();

  private readonly dialogElement =
    viewChild.required<ElementRef<HTMLDialogElement>>('dialogElement');

  constructor() {
    // Keep the native dialog in sync with the `isOpen` input.
    effect(() => {
      const dialog = this.dialogElement().nativeElement;
      if (this.isOpen() && !dialog.open) dialog.showModal();
      else if (!this.isOpen() && dialog.open) dialog.close();
    });
  }

  /** Fired when the user dismisses the dialog with Escape while it is still supposed to be open. */
  protected onNativeClose(): void {
    if (this.isOpen()) this.cancelled.emit();
  }
}
