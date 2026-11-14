import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { form, FormField, required, submit } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '@/core/auth/auth.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import { toInternationalPhone } from '@/core/utils/phone.util';
import { AuthBrandPanel } from '@/shared/ui/auth-brand-panel/auth-brand-panel';
import { FieldError } from '@/shared/ui/field-error/field-error';
import { showsError } from '@/shared/ui/field-error/field-state';
import { Icon } from '@/shared/ui/icon/icon';
import { PasswordField } from '@/shared/ui/password-field/password-field';
import { Loader } from '@/shared/ui/loader/loader';

interface LoginFormModel {
  identifier: string;
  password: string;
  rememberMe: boolean;
}

@Component({
  selector: 'app-login',
  imports: [FormField, RouterLink, AuthBrandPanel, FieldError, PasswordField, Icon, Loader],
  templateUrl: './login.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
})
export class Login {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  private readonly loginModel = signal<LoginFormModel>({
    identifier: '',
    password: '',
    rememberMe: false,
  });

  protected readonly loginForm = form(this.loginModel, (path) => {
    required(path.identifier, { message: 'Saisissez votre téléphone ou votre e-mail.' });
    required(path.password, { message: 'Saisissez votre mot de passe.' });
  });

  protected readonly submissionError = signal<string | null>(null);
  protected readonly isSubmitting = signal(false);
  protected readonly showsError = showsError;

  protected onSubmit(event: Event): void {
    event.preventDefault();
    void submit(this.loginForm, async () => {
      this.submissionError.set(null);
      this.isSubmitting.set(true);
      const { identifier, password, rememberMe } = this.loginModel();
      try {
        await firstValueFrom(
          this.authService.login(
            { identifier: this.normalizeIdentifier(identifier), password },
            rememberMe,
          ),
        );
        await this.router.navigateByUrl(this.authService.homeRoute());
      } catch (error) {
        this.submissionError.set(
          extractErrorMessage(error, 'Identifiant ou mot de passe incorrect.'),
        );
      } finally {
        this.isSubmitting.set(false);
      }
    });
  }

  /** E-mail addresses are lower-cased, anything else is treated as an Ivorian phone number. */
  private normalizeIdentifier(rawIdentifier: string): string {
    const trimmedIdentifier = rawIdentifier.trim();
    return trimmedIdentifier.includes('@')
      ? trimmedIdentifier.toLowerCase()
      : toInternationalPhone(trimmedIdentifier);
  }
}
