import { signal, WritableSignal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { MOBILE_MONEY_OPERATORS } from '@/core/constants/mobile-money-operators';
import { CLIENT_QUICK_AMOUNTS, TRANSACTION_FEES } from '@/core/constants/transaction-fees';
import { ClientWalletStore } from '@/core/services/client-wallet.store';
import { ToastService } from '@/core/services/toast.service';
import { WalletService } from '@/core/services/wallet.service';
import { Operation } from './operation';

// ---------------------------------------------------------------------------
// Test data
// ---------------------------------------------------------------------------

const WALLET_ID = 42;
const WALLET_BALANCE = 50_000;

const FIRST_OPERATOR = MOBILE_MONEY_OPERATORS[0];
const DEPOSIT_FEE = TRANSACTION_FEES['DEPOSIT'];
const WITHDRAWAL_FEE = TRANSACTION_FEES['WITHDRAWAL'];

interface FakeWallet {
  id: number;
  balance: number;
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('Operation (deposit / withdrawal page)', () => {
  let fixture: ComponentFixture<Operation>;
  let component: Operation;

  // Fakes of the collaborators, controllable from each test.
  let currentWallet: WritableSignal<FakeWallet | null>;
  let reloadWalletStore: ReturnType<typeof vi.fn>;
  let operateOnWallet: ReturnType<typeof vi.fn>;
  let showSuccessToast: ReturnType<typeof vi.fn>;
  let navigateTo: ReturnType<typeof vi.spyOn>;

  /** Creates the page, optionally opened with `?mode=deposit` or `?mode=withdrawal`. */
  function openPage(mode?: string): void {
    fixture = TestBed.createComponent(Operation);
    component = fixture.componentInstance;
    if (mode !== undefined) {
      fixture.componentRef.setInput('mode', mode);
    }
    fixture.detectChanges();
  }

  /** Types an amount in the amount field (the form stores it as a string). */
  function typeAmount(amount: string): void {
    component['operationForm'].amount().value.set(amount);
  }

  /** Simulates the user submitting the form (click on the confirm button). */
  function submitForm(): void {
    component['onSubmit'](new Event('submit'));
  }

  /** Lets pending promises run, so we can assert that "nothing happened". */
  function flushPendingPromises(): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, 0));
  }

  /** Reads the validation error kinds (e.g. 'required', 'min') of the amount field. */
  function amountErrorKinds(): string[] {
    return component['operationForm']
      .amount()
      .errors()
      .map((error) => error.kind);
  }

  beforeEach(() => {
    currentWallet = signal<FakeWallet | null>({ id: WALLET_ID, balance: WALLET_BALANCE });
    reloadWalletStore = vi.fn();
    operateOnWallet = vi.fn().mockReturnValue(of({})); // By default the backend accepts everything.
    showSuccessToast = vi.fn();

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: WalletService, useValue: { operate: operateOnWallet } },
        {
          provide: ClientWalletStore,
          useValue: { wallet: currentWallet, reload: reloadWalletStore },
        },
        { provide: ToastService, useValue: { success: showSuccessToast } },
      ],
    });

    // The view is not under test here: we test the component logic only (form, totals, submission).
    // Must run BEFORE any `TestBed.inject(...)`, otherwise the test module is already instantiated.
    TestBed.overrideComponent(Operation, { set: { template: '', imports: [] } });

    // Prevent real navigation; we only check WHERE the page tries to go.
    navigateTo = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });

  // -------------------------------------------------------------------------
  describe('operation mode (?mode= query parameter)', () => {
    it('is a DEPOSIT when no mode is given', () => {
      openPage();

      expect(component['operationMode']()).toBe('deposit');
      expect(component['transactionType']()).toBe('DEPOSIT');
    });

    it('is a DEPOSIT when the mode is "deposit"', () => {
      openPage('deposit');

      expect(component['operationMode']()).toBe('deposit');
      expect(component['transactionType']()).toBe('DEPOSIT');
    });

    it('is a WITHDRAWAL when the mode is "withdrawal"', () => {
      openPage('withdrawal');

      expect(component['operationMode']()).toBe('withdrawal');
      expect(component['transactionType']()).toBe('WITHDRAWAL');
    });

    it('falls back to DEPOSIT when the mode is unknown (e.g. a hand-edited URL)', () => {
      openPage('transfer');

      expect(component['operationMode']()).toBe('deposit');
    });

    it('shows different texts for a deposit and for a withdrawal', () => {
      // Act: read the texts of both modes.
      openPage('deposit');
      const depositCopy = component['copy']();
      fixture.componentRef.setInput('mode', 'withdrawal');
      fixture.detectChanges();
      const withdrawalCopy = component['copy']();

      // Assert: the title, the submit label and the total label all change.
      expect(withdrawalCopy.title).not.toBe(depositCopy.title);
      expect(withdrawalCopy.submitLabel).not.toBe(depositCopy.submitLabel);
      expect(withdrawalCopy.totalLabel).not.toBe(depositCopy.totalLabel);
    });

    it('updates the URL query parameter when the user switches mode, without adding a history entry', () => {
      openPage('deposit');

      // Act: the user clicks "Retrait" in the segmented control.
      component['changeMode']('withdrawal');

      // Assert
      expect(navigateTo).toHaveBeenCalledWith([], {
        queryParams: { mode: 'withdrawal' },
        queryParamsHandling: 'merge',
        replaceUrl: true,
      });
    });
  });

  // -------------------------------------------------------------------------
  describe('form defaults and shortcuts', () => {
    it('starts with an empty amount and the first mobile money operator selected', () => {
      openPage();

      expect(component['operationForm'].amount().value()).toBe('');
      expect(component['operationForm'].operatorCode().value()).toBe(FIRST_OPERATOR.code);
    });

    it('fills the amount field when the user clicks a quick amount', () => {
      openPage();
      const quickAmount = CLIENT_QUICK_AMOUNTS[0];

      component['selectQuickAmount'](quickAmount);

      expect(component['operationForm'].amount().value()).toBe(String(quickAmount));
    });

    it('exposes the shared operator and quick amount lists to the view', () => {
      openPage();

      expect(component['operators']).toBe(MOBILE_MONEY_OPERATORS);
      expect(component['quickAmounts']).toBe(CLIENT_QUICK_AMOUNTS);
    });
  });

  // -------------------------------------------------------------------------
  describe('amount validation', () => {
    it('rejects an empty amount with a "required" error', () => {
      openPage();

      typeAmount('');

      expect(amountErrorKinds()).toEqual(['required']);
    });

    it('rejects an amount equal to zero with a "min" error', () => {
      openPage();

      typeAmount('0');

      expect(amountErrorKinds()).toEqual(['min']);
    });

    it('rejects a negative amount with a "min" error', () => {
      openPage();

      typeAmount('-500');

      expect(amountErrorKinds()).toEqual(['min']);
    });

    it('accepts a positive deposit', () => {
      openPage('deposit');

      typeAmount('5000');

      expect(amountErrorKinds()).toEqual([]);
    });

    it('accepts a deposit bigger than the current balance (deposits are never limited by the balance)', () => {
      openPage('deposit');

      typeAmount(String(WALLET_BALANCE * 10));

      expect(amountErrorKinds()).toEqual([]);
    });

    it('rejects a withdrawal bigger than the balance with an "insufficientFunds" error', () => {
      openPage('withdrawal');

      typeAmount(String(WALLET_BALANCE + 1));

      expect(amountErrorKinds()).toEqual(['insufficientFunds']);
    });

    it('rejects a withdrawal whose amount PLUS FEES is 1 FCFA above the balance', () => {
      openPage('withdrawal');

      // Amount + fees = balance + 1: the amount alone fits, but the fees make it too expensive.
      typeAmount(String(WALLET_BALANCE - WITHDRAWAL_FEE + 1));

      expect(amountErrorKinds()).toEqual(['insufficientFunds']);
    });

    it('accepts a withdrawal that uses exactly the whole balance once fees are included', () => {
      openPage('withdrawal');

      // Amount + fees = balance, so the wallet ends at exactly 0.
      typeAmount(String(WALLET_BALANCE - WITHDRAWAL_FEE));

      expect(amountErrorKinds()).toEqual([]);
    });

    it('rejects a form without any mobile money operator', () => {
      openPage();

      component['operationForm'].operatorCode().value.set('');

      const operatorErrorKinds = component['operationForm']
        .operatorCode()
        .errors()
        .map((error) => error.kind);
      expect(operatorErrorKinds).toEqual(['required']);
    });
  });

  // -------------------------------------------------------------------------
  describe('amount summary (fees, total, balance after operation)', () => {
    it('treats an empty or non-numeric amount as 0', () => {
      openPage();

      typeAmount('');
      expect(component['amountValue']()).toBe(0);

      typeAmount('abc');
      expect(component['amountValue']()).toBe(0);
    });

    it('uses the deposit fee for a deposit and the withdrawal fee for a withdrawal', () => {
      openPage('deposit');
      expect(component['feeAmount']()).toBe(DEPOSIT_FEE);

      fixture.componentRef.setInput('mode', 'withdrawal');
      fixture.detectChanges();
      expect(component['feeAmount']()).toBe(WITHDRAWAL_FEE);
    });

    it('credits only the typed amount for a deposit ("Montant crédité")', () => {
      openPage('deposit');

      typeAmount('10000');

      expect(component['debitedTotal']()).toBe(10_000);
    });

    it('debits the typed amount PLUS fees for a withdrawal ("Total débité")', () => {
      openPage('withdrawal');

      typeAmount('10000');

      expect(component['debitedTotal']()).toBe(10_000 + WITHDRAWAL_FEE);
    });

    it('computes the balance after a deposit as: balance + amount - fee', () => {
      openPage('deposit');

      typeAmount('10000');

      expect(component['balanceAfterOperation']()).toBe(WALLET_BALANCE + 10_000 - DEPOSIT_FEE);
    });

    it('computes the balance after a withdrawal as: balance - (amount + fee)', () => {
      openPage('withdrawal');

      typeAmount('10000');

      expect(component['balanceAfterOperation']()).toBe(WALLET_BALANCE - (10_000 + WITHDRAWAL_FEE));
    });

    it('treats a missing wallet as an empty balance (0 FCFA)', () => {
      // Arrange: the wallet is not loaded yet.
      currentWallet.set(null);
      openPage('deposit');

      typeAmount('10000');

      expect(component['balanceAfterOperation']()).toBe(10_000 - DEPOSIT_FEE);
    });
  });

  // -------------------------------------------------------------------------
  describe('submitting a deposit', () => {
    it('sends the deposit to the backend with the amount and a description naming the operator', async () => {
      // Arrange
      openPage('deposit');
      typeAmount('5000');

      // Act
      submitForm();
      await vi.waitFor(() => expect(operateOnWallet).toHaveBeenCalledTimes(1));

      // Assert: wallet id, operation type, and payload.
      expect(operateOnWallet).toHaveBeenCalledWith({
        type: 'DEPOSIT',
        amount: 5_000,
        description: `Dépôt ${FIRST_OPERATOR.label}`.trim(),
      });
    });

    it('on success: refreshes the wallet, shows a success toast and goes back to the wallet page', async () => {
      openPage('deposit');
      typeAmount('5000');

      submitForm();
      await vi.waitFor(() => expect(navigateTo).toHaveBeenCalledWith(['/wallet']));

      expect(reloadWalletStore).toHaveBeenCalledTimes(1);
      expect(showSuccessToast).toHaveBeenCalledWith(
        'Dépôt effectué',
        expect.stringContaining('FCFA'),
      );
      expect(component['submissionError']()).toBeNull();
      expect(component['isSubmitting']()).toBe(false);
    });

    it('uses the operator chosen by the user in the description', async () => {
      // Arrange: pick the LAST operator of the list instead of the default one.
      const lastOperator = MOBILE_MONEY_OPERATORS[MOBILE_MONEY_OPERATORS.length - 1];
      openPage('deposit');
      typeAmount('5000');
      component['operationForm'].operatorCode().value.set(lastOperator.code);

      submitForm();
      await vi.waitFor(() => expect(operateOnWallet).toHaveBeenCalledTimes(1));

      const sentPayload = operateOnWallet.mock.calls[0][0];
      expect(sentPayload.description).toBe(`Dépôt ${lastOperator.label}`.trim());
    });
  });

  // -------------------------------------------------------------------------
  describe('submitting a withdrawal', () => {
    it('sends the withdrawal to the backend with a "Retrait" description', async () => {
      openPage('withdrawal');
      typeAmount('2000');

      submitForm();
      await vi.waitFor(() => expect(operateOnWallet).toHaveBeenCalledTimes(1));

      expect(operateOnWallet).toHaveBeenCalledWith({
        type: 'WITHDRAWAL',
        amount: 2_000,
        description: `Retrait ${FIRST_OPERATOR.label}`.trim(),
      });
    });

    it('on success: shows the "Retrait effectué" toast and goes back to the wallet page', async () => {
      openPage('withdrawal');
      typeAmount('2000');

      submitForm();
      await vi.waitFor(() => expect(navigateTo).toHaveBeenCalledWith(['/wallet']));

      expect(showSuccessToast).toHaveBeenCalledWith(
        'Retrait effectué',
        expect.stringContaining('retirés de'),
      );
    });
  });

  // -------------------------------------------------------------------------
  describe('submission is blocked', () => {
    it('does nothing when the amount is invalid', async () => {
      openPage('deposit');
      typeAmount('0');

      submitForm();
      await flushPendingPromises();

      expect(operateOnWallet).not.toHaveBeenCalled();
      expect(navigateTo).not.toHaveBeenCalled();
      expect(showSuccessToast).not.toHaveBeenCalled();
    });

    it('does nothing when a withdrawal exceeds the balance', async () => {
      openPage('withdrawal');
      typeAmount(String(WALLET_BALANCE + 1));

      submitForm();
      await flushPendingPromises();

      expect(operateOnWallet).not.toHaveBeenCalled();
    });

    it('does nothing when the wallet is not loaded', async () => {
      // Arrange: valid form, but the store has no wallet.
      currentWallet.set(null);
      openPage('deposit');
      typeAmount('5000');

      submitForm();
      await flushPendingPromises();

      expect(operateOnWallet).not.toHaveBeenCalled();
      expect(navigateTo).not.toHaveBeenCalled();
    });
  });

  // -------------------------------------------------------------------------
  describe('submission progress and errors', () => {
    it('is "submitting" while the backend has not answered, then stops', async () => {
      // Arrange: the backend answer is held back until we decide to release it.
      const backendAnswer = new Subject<object>();
      operateOnWallet.mockReturnValue(backendAnswer.asObservable());
      openPage('deposit');
      typeAmount('5000');

      // Act 1: submit, the request is "in flight".
      submitForm();
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(true));

      // Act 2: the backend finally answers.
      backendAnswer.next({});
      backendAnswer.complete();
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(false));

      // Assert
      expect(navigateTo).toHaveBeenCalledWith(['/wallet']);
    });

    it('shows an error and stays on the page when the backend fails', async () => {
      // Arrange: the backend request fails.
      operateOnWallet.mockReturnValue(throwError(() => new Error('Backend is down')));
      openPage('deposit');
      typeAmount('5000');

      // Act
      submitForm();
      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());

      // Assert: an error message is displayed, and nothing else happened.
      expect(component['submissionError']()).toEqual(expect.any(String));
      expect(component['isSubmitting']()).toBe(false);
      expect(reloadWalletStore).not.toHaveBeenCalled();
      expect(showSuccessToast).not.toHaveBeenCalled();
      expect(navigateTo).not.toHaveBeenCalled();
    });

    it('clears the previous error when the user submits again successfully', async () => {
      // Arrange: first attempt fails, second attempt succeeds.
      operateOnWallet
        .mockReturnValueOnce(throwError(() => new Error('Temporary failure')))
        .mockReturnValueOnce(of({}));
      openPage('deposit');
      typeAmount('5000');

      // Act 1: first attempt fails.
      submitForm();
      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());

      // Act 2: the user retries.
      submitForm();
      await vi.waitFor(() => expect(navigateTo).toHaveBeenCalledWith(['/wallet']));

      // Assert
      expect(component['submissionError']()).toBeNull();
    });
  });
});
