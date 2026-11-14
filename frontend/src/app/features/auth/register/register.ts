import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import {
  email,
  form,
  FormField,
  minLength,
  pattern,
  required,
  submit,
  validate,
} from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '@/core/auth/auth.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import {
  IVORIAN_PHONE_PATTERN,
  toInternationalPhone,
  toLocalPhoneDigits,
} from '@/core/utils/phone.util';
import { AuthBrandPanel } from '@/shared/ui/auth-brand-panel/auth-brand-panel';
import { FieldError } from '@/shared/ui/field-error/field-error';
import { showsError } from '@/shared/ui/field-error/field-state';
import { Icon } from '@/shared/ui/icon/icon';
import { Loader } from '@/shared/ui/loader/loader';

interface RegisterFormModel {
  lastName: string;
  firstName: string;
  phone: string;
  email: string;
  password: string;
  confirmPassword: string;
  hasAcceptedTerms: boolean;
}

/** Steps displayed in the brand panel. Only the first one is "current" at this stage. */
const ONBOARDING_STEPS: readonly string[] = [
  'Créez votre compte en 1 minute',
  'Envoyez de l’argent partout, sans frais',
  'Retirez votre argent, sans frais',
];

@Component({
  selector: 'app-register',
  imports: [FormField, RouterLink, AuthBrandPanel, FieldError, Icon, Loader],
  templateUrl: './register.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
})
export class Register {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  private readonly registerModel = signal<RegisterFormModel>({
    lastName: '',
    firstName: '',
    phone: '',
    email: '',
    password: '',
    confirmPassword: '',
    hasAcceptedTerms: false,
  });

  protected readonly registerForm = form(this.registerModel, (path) => {
    required(path.lastName, { message: 'Saisissez votre nom.' });
    required(path.firstName, { message: 'Saisissez vos prénoms.' });

    required(path.phone, { message: 'Saisissez votre numéro de téléphone.' });
    validate(path.phone, ({ value }) =>
      IVORIAN_PHONE_PATTERN.test(toLocalPhoneDigits(value()))
        ? null
        : { kind: 'phone', message: 'Numéro invalide : 10 chiffres commençant par 01, 05 ou 07.' },
    );

    required(path.email, { message: 'Saisissez votre adresse e-mail.' });
    email(path.email, { message: 'Saisissez une adresse e-mail valide.' });

    required(path.password, { message: 'Saisissez un mot de passe.' });
    minLength(path.password, 8, {
      message: 'Le mot de passe doit contenir au moins 8 caractères.',
    });
    pattern(path.password, /\d/, { message: 'Le mot de passe doit contenir au moins un chiffre.' });

    required(path.confirmPassword, { message: 'Confirmez votre mot de passe.' });
    validate(path.confirmPassword, ({ value, valueOf }) =>
      value() === valueOf(path.password)
        ? null
        : { kind: 'passwordMismatch', message: 'Les mots de passe ne correspondent pas.' },
    );

    validate(path.hasAcceptedTerms, ({ value }) =>
      value()
        ? null
        : {
            kind: 'termsNotAccepted',
            message: "Vous devez accepter les conditions d'utilisation.",
          },
    );
  });

  protected readonly onboardingSteps = ONBOARDING_STEPS;
  protected readonly submissionError = signal<string | null>(null);
  protected readonly isSubmitting = signal(false);
  protected readonly showsError = showsError;

  protected onSubmit(event: Event): void {
    event.preventDefault();
    void submit(this.registerForm, async () => {
      this.submissionError.set(null);
      this.isSubmitting.set(true);
      const formValue = this.registerModel();
      try {
        await firstValueFrom(
          this.authService.register({
            lastName: formValue.lastName.trim(),
            firstName: formValue.firstName.trim(),
            phoneNumber: toInternationalPhone(formValue.phone),
            email: formValue.email.trim().toLowerCase(),
            password: formValue.password,
          }),
        );
        await this.router.navigateByUrl(this.authService.homeRoute());
      } catch (error) {
        this.submissionError.set(
          extractErrorMessage(error, 'La création du compte a échoué. Réessayez.'),
        );
      } finally {
        this.isSubmitting.set(false);
      }
    });
  }
}
