import { TestBed, ComponentFixture } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { AuthService } from '@/core/auth/auth.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import { toInternationalPhone } from '@/core/utils/phone.util';
import { Login } from './login';

// ---------------------------------------------------------------------------
// Test data
// ---------------------------------------------------------------------------

const DEFAULT_ERROR_MESSAGE = 'Identifiant ou mot de passe incorrect.';
const HOME_ROUTE = '/client/wallet';

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('Login (login page)', () => {
  let fixture: ComponentFixture<Login>;
  let component: Login;

  // Fakes of the collaborators, controllable from each test.
  let login: ReturnType<typeof vi.fn>;
  let homeRoute: ReturnType<typeof vi.fn>;
  let navigateByUrl: ReturnType<typeof vi.fn>;

  /** Runs change detection twice so chained signals / effects are processed. */
  function settle(): void {
    for (let round = 0; round < 2; round++) {
      fixture.detectChanges();
      TestBed.tick();
    }
  }

  /** Fills the form the way a user would. */
  function fillForm(values: {
    identifier?: string;
    password?: string;
    rememberMe?: boolean;
  }): void {
    component['loginModel'].update((current) => ({ ...current, ...values }));
    settle();
  }

  /** Submits the form and returns the submit event, so tests can inspect it. */
  function submitForm(): Event {
    const event = new Event('submit', { cancelable: true });
    component['onSubmit'](event);
    return event;
  }

  /** Lets the pending promises run, for the cases where "nothing should happen". */
  async function flushPromises(): Promise<void> {
    await new Promise((resolve) => setTimeout(resolve, 0));
    settle();
  }

  beforeEach(() => {
    login = vi.fn().mockReturnValue(of(undefined)); // By default the backend accepts every login.
    homeRoute = vi.fn().mockReturnValue(HOME_ROUTE);
    navigateByUrl = vi.fn().mockResolvedValue(true);

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: { login, homeRoute } },
        { provide: Router, useValue: { navigateByUrl } },
      ],
    });

    // The view is not under test here: we test the component logic only (validation, submission, errors).
    // Must run BEFORE any `TestBed.inject(...)`, otherwise the test module is already instantiated.
    TestBed.overrideComponent(Login, { set: { template: '', imports: [] } });

    fixture = TestBed.createComponent(Login);
    component = fixture.componentInstance;
    settle();
  });

  // -------------------------------------------------------------------------
  describe('initial state', () => {
    it('starts with an empty form, "remember me" unchecked', () => {
      expect(component['loginModel']()).toEqual({
        identifier: '',
        password: '',
        rememberMe: false,
      });
    });

    it('starts with no error and not submitting', () => {
      expect(component['submissionError']()).toBeNull();
      expect(component['isSubmitting']()).toBe(false);
    });
  });

  // -------------------------------------------------------------------------
  describe('validation', () => {
    it('is invalid while the identifier and the password are empty', () => {
      expect(component['loginForm']().valid()).toBe(false);
    });

    it('is invalid when only the identifier is filled', () => {
      fillForm({ identifier: 'awa@example.com' });

      expect(component['loginForm']().valid()).toBe(false);
    });

    it('is invalid when only the password is filled', () => {
      fillForm({ password: 'secret123' });

      expect(component['loginForm']().valid()).toBe(false);
    });

    it('is valid when the identifier and the password are filled', () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });

      expect(component['loginForm']().valid()).toBe(true);
    });

    it('does not call the backend when the form is invalid', async () => {
      submitForm();
      await flushPromises();

      expect(login).not.toHaveBeenCalled();
      expect(navigateByUrl).not.toHaveBeenCalled();
    });
  });

  // -------------------------------------------------------------------------
  describe('submission', () => {
    it('prevents the default submission of the browser form', () => {
      const event = submitForm();

      expect(event.defaultPrevented).toBe(true);
    });

    it('logs in with the identifier and the password', async () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });

      submitForm();

      await vi.waitFor(() => expect(login).toHaveBeenCalledTimes(1));
      expect(login).toHaveBeenCalledWith(
        { identifier: 'awa@example.com', password: 'secret123' },
        false,
      );
    });

    it('passes the "remember me" choice to the authentication service', async () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123', rememberMe: true });

      submitForm();

      await vi.waitFor(() => expect(login).toHaveBeenCalledTimes(1));
      expect(login.mock.calls[0][1]).toBe(true);
    });

    it('trims and lower-cases an e-mail address', async () => {
      fillForm({ identifier: '  Awa.KONE@Example.COM  ', password: 'secret123' });

      submitForm();

      await vi.waitFor(() => expect(login).toHaveBeenCalledTimes(1));
      expect(login.mock.calls[0][0].identifier).toBe('awa.kone@example.com');
    });

    it('converts a phone number to the international format', async () => {
      const rawPhone = '07 12 34 56 78';
      fillForm({ identifier: rawPhone, password: 'secret123' });

      submitForm();

      await vi.waitFor(() => expect(login).toHaveBeenCalledTimes(1));
      expect(login.mock.calls[0][0].identifier).toBe(toInternationalPhone(rawPhone));
    });

    it('does not touch the password', async () => {
      fillForm({ identifier: 'awa@example.com', password: '  Pa$$ Word  ' });

      submitForm();

      await vi.waitFor(() => expect(login).toHaveBeenCalledTimes(1));
      expect(login.mock.calls[0][0].password).toBe('  Pa$$ Word  ');
    });
  });

  // -------------------------------------------------------------------------
  describe('successful login', () => {
    it('navigates to the home route of the logged-in user', async () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });

      submitForm();

      await vi.waitFor(() => expect(navigateByUrl).toHaveBeenCalledTimes(1));
      expect(navigateByUrl).toHaveBeenCalledWith(HOME_ROUTE);
    });

    it('shows no error and stops submitting', async () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });

      submitForm();

      await vi.waitFor(() => expect(navigateByUrl).toHaveBeenCalled());
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(false));
      expect(component['submissionError']()).toBeNull();
    });

    it('clears the error of a previous failed attempt', async () => {
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });
      component['submissionError'].set('Ancienne erreur');

      submitForm();

      await vi.waitFor(() => expect(navigateByUrl).toHaveBeenCalled());
      expect(component['submissionError']()).toBeNull();
    });
  });

  // -------------------------------------------------------------------------
  describe('while the backend has not answered', () => {
    it('is "submitting", then stops once the backend has answered', async () => {
      // Arrange: the backend answer is held back until we decide to release it.
      const backendAnswer = new Subject<void>();
      login.mockReturnValue(backendAnswer.asObservable());
      fillForm({ identifier: 'awa@example.com', password: 'secret123' });

      // Act 1: the user submits, the request is "in flight".
      submitForm();
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(true));
      expect(navigateByUrl).not.toHaveBeenCalled();

      // Act 2: the backend finally answers.
      backendAnswer.next();
      backendAnswer.complete();

      // Assert
      await vi.waitFor(() => expect(navigateByUrl).toHaveBeenCalledTimes(1));
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(false));
    });
  });

  // -------------------------------------------------------------------------
  describe('failed login', () => {
    it('shows the error message extracted from the backend error', async () => {
      const backendError = new Error('Bad credentials');
      login.mockReturnValue(throwError(() => backendError));
      fillForm({ identifier: 'awa@example.com', password: 'wrong' });

      submitForm();

      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());
      expect(component['submissionError']()).toBe(
        extractErrorMessage(backendError, DEFAULT_ERROR_MESSAGE),
      );
    });

    it('does not navigate and stops submitting', async () => {
      login.mockReturnValue(throwError(() => new Error('Bad credentials')));
      fillForm({ identifier: 'awa@example.com', password: 'wrong' });

      submitForm();

      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(false));
      expect(navigateByUrl).not.toHaveBeenCalled();
    });

    it('allows a new attempt after a failure', async () => {
      // Arrange: first attempt fails.
      login.mockReturnValueOnce(throwError(() => new Error('Bad credentials')));
      fillForm({ identifier: 'awa@example.com', password: 'wrong' });
      submitForm();
      await vi.waitFor(() => expect(component['submissionError']()).not.toBeNull());
      await vi.waitFor(() => expect(component['isSubmitting']()).toBe(false));

      // Act: second attempt succeeds.
      fillForm({ password: 'secret123' });
      submitForm();

      // Assert
      await vi.waitFor(() => expect(navigateByUrl).toHaveBeenCalledWith(HOME_ROUTE));
      expect(component['submissionError']()).toBeNull();
      expect(login).toHaveBeenCalledTimes(2);
    });
  });
});
