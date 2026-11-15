import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  ElementRef,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Transaction } from '@/core/models/transaction.model';
import { ToastService } from '@/core/services/toast.service';
import { TransferReversalService } from '@/core/services/transfer-reversal.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { Icon } from '@/shared/ui/icon/icon';

const GENERIC_ERROR = 'L’annulation a échoué. Réessayez.';

/**
 * Confirmation dialog used by the back-office to reverse a transfer.
 * Open it by passing the SENDER-side transaction (the withdrawal that carries a
 * `transferReference`); pass `null` to keep it closed.
 */
@Component({
  selector: 'app-reverse-transfer-dialog',
  imports: [DatePipe, FcfaPipe, Icon],
  templateUrl: './reverse-transfer-dialog.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReverseTransferDialog {
  private readonly transferReversalService = inject(TransferReversalService);
  private readonly toast = inject(ToastService);

  /** Sender-side transaction to reverse. `null` keeps the dialog closed. */
  readonly transaction = input<Transaction | null>(null);
  /** Emitted when the admin dismisses the dialog or after a successful reversal. */
  readonly closed = output<void>();
  /** Emitted after a successful reversal so the parent can reload its list. */
  readonly reversed = output<void>();

  private readonly dialogElement = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly isSubmitting = signal(false);
  protected readonly submissionError = signal<string | null>(null);

  constructor() {
    // Keeps the native <dialog> in sync with the `transaction` input.
    effect(() => {
      const dialog = this.dialogElement().nativeElement;
      const hasTransaction = this.transaction() !== null;
      if (hasTransaction && !dialog.open) {
        dialog.showModal();
      } else if (!hasTransaction && dialog.open) {
        dialog.close();
      }
    });
  }

  protected close(): void {
    if (this.isSubmitting()) return; // The request cannot be interrupted once it has been sent.
    this.submissionError.set(null);
    this.closed.emit();
  }

  /** Escape key: ignored while the request is in flight. */
  protected onCancel(event: Event): void {
    if (this.isSubmitting()) event.preventDefault();
  }

  /** The native dialog was closed (Escape): tell the parent, unless it already did it itself. */
  protected onNativeClose(): void {
    if (this.transaction() !== null) this.close();
  }

  protected async confirm(): Promise<void> {
    const transaction = this.transaction();
    if (!transaction?.transferReference || this.isSubmitting()) return;
    this.submissionError.set(null);
    this.isSubmitting.set(true);
    try {
      await firstValueFrom(this.transferReversalService.reverse(transaction.transferReference));
      const formattedAmount = new Intl.NumberFormat('fr-FR').format(transaction.amount);
      this.toast.success(
        'Transfert annulé',
        `${formattedAmount} FCFA ont été restitués à l’expéditeur.`,
      );
      this.reversed.emit();
      this.closed.emit();
    } catch (error) {
      this.submissionError.set(this.toErrorMessage(error));
    } finally {
      this.isSubmitting.set(false);
    }
  }

  /** Maps the status codes documented on `POST /transfers/{reference}/reversal`. */
  private toErrorMessage(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 0:
          return 'Impossible de joindre le serveur. Vérifiez votre connexion.';
        case 404:
          return 'Ce transfert est introuvable.';
        case 422:
          return 'Le destinataire a déjà dépensé cet argent : l’annulation est impossible.';
        case 409:
          // Already reversed, not the sender's last transaction, or concurrent update:
          // the backend message is explicit and in French.
          return extractErrorMessage(error, GENERIC_ERROR);
      }
    }
    return extractErrorMessage(error, GENERIC_ERROR);
  }
}
