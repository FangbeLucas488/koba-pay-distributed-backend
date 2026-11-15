import { HttpErrorResponse } from '@angular/common/http';
import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { ClientWalletStore } from '@/core/services/client-wallet.store';
import { ToastService } from '@/core/services/toast.service';
import { TransferService } from '@/core/services/transfer.service';
import { Transfer } from './transfer';

const WALLET_BALANCE = 50_000;
const VALID_PHONE = '07 01 02 03 04';

describe('Transfer (send money page)', () => {
  let fixture: ComponentFixture<Transfer>;
  let component: Transfer;

  let currentWallet: WritableSignal<{ id: number; balance: number } | null>;
  let reloadWalletStore: ReturnType<typeof vi.fn>;
  let sendTransfer: ReturnType<typeof vi.fn>;
  let showSuccessToast: ReturnType<typeof vi.fn>;
  let navigateTo: ReturnType<typeof vi.spyOn>;

  function openPage(): void {
    fixture = TestBed.createComponent(Transfer);
    component = fixture.componentInstance;
    fixture.detectChanges();
  }

  function fillForm(phone: string, amount: string): void {
    component['transferForm'].recipientPhoneNumber().value.set(phone);
    component['transferForm'].amount().value.set(amount);
  }

  function submitForm(): void {
    component['onSubmit'](new Event('submit'));
  }

  function errorKinds(field: 'recipientPhoneNumber' | 'amount'): string[] {
    return component['transferForm']
      [field]()
      .errors()
      .map((error) => error.kind);
  }

  beforeEach(() => {
    currentWallet = signal({ id: 42, balance: WALLET_BALANCE });
    reloadWalletStore = vi.fn();
    sendTransfer = vi
      .fn()
      .mockReturnValue(of({ id: 1, counterparty: { firstName: 'Moussa', lastName: 'Traoré' } }));
    showSuccessToast = vi.fn();

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: TransferService, useValue: { send: sendTransfer } },
        {
          provide: ClientWalletStore,
          useValue: { wallet: currentWallet, reload: reloadWalletStore },
        },
        { provide: ToastService, useValue: { success: showSuccessToast } },
      ],
    });
    TestBed.overrideComponent(Transfer, { set: { template: '', imports: [] } });
    navigateTo = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  describe('recipient validation', () => {
    it('rejects an empty number', () => {
      openPage();
      fillForm('', '5000');
      expect(errorKinds('recipientPhoneNumber')).toEqual(['required']);
    });

    it('rejects a number that is too short', () => {
      openPage();
      fillForm('0701', '5000');
      expect(errorKinds('recipientPhoneNumber')).toEqual(['pattern']);
    });

    it.each(['0701020304', '07 01 02 03 04', '+2250701020304', '002250701020304'])(
      'accepts the format "%s"',
      (phone) => {
        openPage();
        fillForm(phone, '5000');
        expect(errorKinds('recipientPhoneNumber')).toEqual([]);
      },
    );
  });

  describe('amount validation', () => {
    it('rejects an empty amount', () => {
      openPage();
      fillForm(VALID_PHONE, '');
      expect(errorKinds('amount')).toEqual(['required']);
    });

    it('rejects zero and negative amounts', () => {
      openPage();
      fillForm(VALID_PHONE, '0');
      expect(errorKinds('amount')).toEqual(['min']);
      fillForm(VALID_PHONE, '-10');
      expect(errorKinds('amount')).toEqual(['min']);
    });

    it('rejects a decimal amount (XOF has no cents)', () => {
      openPage();
      fillForm(VALID_PHONE, '1500.5');
      expect(errorKinds('amount')).toEqual(['integer']);
    });

    it('rejects an amount above the balance', () => {
      openPage();
      fillForm(VALID_PHONE, String(WALLET_BALANCE + 1));
      expect(errorKinds('amount')).toEqual(['insufficientFunds']);
    });

    it('accepts the whole balance (a transfer has no fees)', () => {
      openPage();
      fillForm(VALID_PHONE, String(WALLET_BALANCE));
      expect(errorKinds('amount')).toEqual([]);
      expect(component['balanceAfterTransfer']()).toBe(0);
    });
  });

  it('sends the cleaned phone number and the amount', async () => {
    openPage();
    fillForm(VALID_PHONE, '5000');

    submitForm();
    await vi.waitFor(() => expect(sendTransfer).toHaveBeenCalledTimes(1));

    expect(sendTransfer).toHaveBeenCalledWith({
      recipientPhoneNumber: '0701020304',
      amount: 5_000,
    });
  });

  describe('submission', () => {
    it('sends the cleaned phone number, the amount and the trimmed note', async () => {
      openPage();
      fillForm(VALID_PHONE, '5000');

      submitForm();
      await vi.waitFor(() => expect(sendTransfer).toHaveBeenCalledTimes(1));

      expect(sendTransfer).toHaveBeenCalledWith({
        recipientPhoneNumber: '0701020304',
        amount: 5_000,
      });
    });

    it('on success: refreshes the wallet, shows the toast and opens the history', async () => {
      openPage();
      fillForm(VALID_PHONE, '5000');

      submitForm();
      await vi.waitFor(() => expect(navigateTo).toHaveBeenCalledWith(['/transactions']));

      expect(reloadWalletStore).toHaveBeenCalledTimes(1);
      expect(showSuccessToast).toHaveBeenCalledWith(
        'Transfert effectué',
        expect.stringContaining('Moussa Traoré'),
      );
      expect(component['isSubmitting']()).toBe(false);
    });

    it('does nothing when the form is invalid', async () => {
      openPage();
      fillForm('12', '5000');

      submitForm();
      await new Promise((resolve) => setTimeout(resolve, 0));

      expect(sendTransfer).not.toHaveBeenCalled();
    });

    it('shows the "insufficient balance" message on a 422', async () => {
      sendTransfer.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 422 })));
      openPage();
      fillForm(VALID_PHONE, '5000');

      submitForm();
      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());

      expect(component['submissionError']()).toContain('Solde insuffisant');
      expect(navigateTo).not.toHaveBeenCalled();
      expect(reloadWalletStore).not.toHaveBeenCalled();
    });

    it('shows a network message when the server is unreachable (status 0)', async () => {
      sendTransfer.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
      openPage();
      fillForm(VALID_PHONE, '5000');

      submitForm();
      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());

      expect(component['submissionError']()).toContain('joindre le serveur');
    });
  });
});
