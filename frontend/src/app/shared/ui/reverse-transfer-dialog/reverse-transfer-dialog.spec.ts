import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';

import { Transaction } from '@/core/models/transaction.model';
import { ToastService } from '@/core/services/toast.service';
import { TransferReversalService } from '@/core/services/transfer-reversal.service';
import { ReverseTransferDialog } from './reverse-transfer-dialog';

// ---------------------------------------------------------------------------
// Test data
// ---------------------------------------------------------------------------

const TRANSFER_REFERENCE = '3f0e7a52-5b1c-4f6e-9a3d-2f0c7e1b9d10';

/** Builds the sender-side transaction of a transfer. */
function buildSenderTransaction(overrides: Partial<Transaction> = {}): Transaction {
  return {
    id: 1,
    reference: 'reference-1',
    type: 'WITHDRAWAL',
    status: 'SUCCESS',
    amount: 5_000,
    balanceAfter: 45_000,
    walletId: 42,
    description: null,
    createdAt: new Date(2026, 9, 19, 10, 0, 0).toISOString(),
    transferReference: TRANSFER_REFERENCE,
    counterparty: {
      userId: 2,
      firstName: 'Moussa',
      lastName: 'Traoré',
      phoneNumber: '+2250712345678',
    },
    reversedAt: null,
    reversalOfTransferReference: null,
    ownerName: 'Awa Koné',
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('ReverseTransferDialog', () => {
  let fixture: ComponentFixture<ReverseTransferDialog>;
  let component: ReverseTransferDialog;

  let reverseTransfer: ReturnType<typeof vi.fn>;
  let showSuccessToast: ReturnType<typeof vi.fn>;
  let closedSpy: () => void;
  let reversedSpy: () => void;

  // jsdom does not implement the <dialog> methods: emulate them with the `open` attribute.
  beforeAll(() => {
    HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };
  });

  /** Creates the dialog, optionally opened on a transaction. */
  function openDialog(transaction: Transaction | null = buildSenderTransaction()): void {
    fixture = TestBed.createComponent(ReverseTransferDialog);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('transaction', transaction);
    component.closed.subscribe(closedSpy);
    component.reversed.subscribe(reversedSpy);
    fixture.detectChanges();
  }

  function dialogElement(): HTMLDialogElement {
    return fixture.nativeElement.querySelector('dialog');
  }

  beforeEach(() => {
    reverseTransfer = vi.fn().mockReturnValue(of({}));
    showSuccessToast = vi.fn();
    closedSpy = vi.fn();
    reversedSpy = vi.fn();

    TestBed.configureTestingModule({
      providers: [
        { provide: TransferReversalService, useValue: { reverse: reverseTransfer } },
        { provide: ToastService, useValue: { success: showSuccessToast } },
      ],
    });
  });

  // -------------------------------------------------------------------------
  describe('opening and closing', () => {
    it('stays closed while no transaction is given', () => {
      openDialog(null);

      expect(dialogElement().open).toBe(false);
    });

    it('opens when a transaction is given and shows who sent what to whom', () => {
      openDialog();

      expect(dialogElement().open).toBe(true);
      const displayedText = fixture.nativeElement.textContent as string;
      expect(displayedText).toContain('Awa Koné');
      expect(displayedText).toContain('Moussa Traoré');
      expect(displayedText).toContain('+2250712345678');
    });

    it('closes again when the parent clears the transaction', () => {
      openDialog();

      fixture.componentRef.setInput('transaction', null);
      fixture.detectChanges();

      expect(dialogElement().open).toBe(false);
    });

    it('tells the parent when the admin clicks "Retour"', () => {
      openDialog();

      component['close']();

      expect(closedSpy).toHaveBeenCalledTimes(1);
      expect(reverseTransfer).not.toHaveBeenCalled();
    });
  });

  // -------------------------------------------------------------------------
  describe('confirming the reversal', () => {
    it('sends the transfer reference to the backend', async () => {
      openDialog();

      await component['confirm']();

      expect(reverseTransfer).toHaveBeenCalledWith(TRANSFER_REFERENCE);
    });

    it('on success: shows a toast, tells the parent to reload and closes', async () => {
      openDialog();

      await component['confirm']();

      expect(showSuccessToast).toHaveBeenCalledWith(
        'Transfert annulé',
        expect.stringContaining('FCFA'),
      );
      expect(reversedSpy).toHaveBeenCalledTimes(1);
      expect(closedSpy).toHaveBeenCalledTimes(1);
      expect(component['submissionError']()).toBeNull();
      expect(component['isSubmitting']()).toBe(false);
    });

    it('does nothing when the transaction is not part of a transfer', async () => {
      openDialog(buildSenderTransaction({ transferReference: null }));

      await component['confirm']();

      expect(reverseTransfer).not.toHaveBeenCalled();
    });

    it('is "submitting" while the backend has not answered and ignores a second click', async () => {
      const backendAnswer = new Subject<object>();
      reverseTransfer.mockReturnValue(backendAnswer.asObservable());
      openDialog();

      const pendingConfirmation = component['confirm']();
      expect(component['isSubmitting']()).toBe(true);

      await component['confirm'](); // Second click while the request is in flight.
      expect(reverseTransfer).toHaveBeenCalledTimes(1);

      backendAnswer.next({});
      backendAnswer.complete();
      await pendingConfirmation;
      expect(component['isSubmitting']()).toBe(false);
    });

    it('cannot be dismissed while the request is in flight', () => {
      reverseTransfer.mockReturnValue(new Subject<object>().asObservable());
      openDialog();

      void component['confirm']();
      component['close']();

      expect(closedSpy).not.toHaveBeenCalled();
    });
  });

  // -------------------------------------------------------------------------
  describe('errors', () => {
    it.each([
      [422, 'déjà dépensé'],
      [404, 'introuvable'],
      [0, 'joindre le serveur'],
    ])('shows a clear message for HTTP status %i', async (status, expectedFragment) => {
      reverseTransfer.mockReturnValue(throwError(() => new HttpErrorResponse({ status })));
      openDialog();

      await component['confirm']();
      fixture.detectChanges();

      expect(component['submissionError']()).toContain(expectedFragment);
      expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain(
        expectedFragment,
      );
    });

    it('stays open and changes nothing when the backend refuses', async () => {
      reverseTransfer.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 422 })));
      openDialog();

      await component['confirm']();

      expect(component['isSubmitting']()).toBe(false);
      expect(showSuccessToast).not.toHaveBeenCalled();
      expect(reversedSpy).not.toHaveBeenCalled();
      expect(closedSpy).not.toHaveBeenCalled();
    });

    it('clears the previous error when the admin tries again successfully', async () => {
      reverseTransfer
        .mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })))
        .mockReturnValueOnce(of({}));
      openDialog();

      await component['confirm']();
      expect(component['submissionError']()).not.toBeNull();

      await component['confirm']();

      expect(component['submissionError']()).toBeNull();
      expect(reversedSpy).toHaveBeenCalledTimes(1);
    });

    it('forgets the error when the dialog is dismissed', async () => {
      reverseTransfer.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));
      openDialog();
      await component['confirm']();

      component['close']();

      expect(component['submissionError']()).toBeNull();
    });
  });
});
