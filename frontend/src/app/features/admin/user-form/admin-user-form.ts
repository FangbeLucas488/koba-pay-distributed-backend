import { httpResource } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { email, form, FormField, required, submit, validate } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { PageResponse } from '@/core/models/page.model';
import { Transaction } from '@/core/models/transaction.model';
import { CreateUserPayload, UpdateUserPayload, User, UserRole } from '@/core/models/user.model';
import { Wallet } from '@/core/models/wallet.model';
import { UserService } from '@/core/services/user.service';
import { extractErrorMessage } from '@/core/utils/http-error.util';
import {
  formatLocalPhone,
  IVORIAN_PHONE_PATTERN,
  toInternationalPhone,
  toLocalPhoneDigits,
} from '@/core/utils/phone.util';
import { readResourceValue } from '@/core/utils/resource.util';
import {
  TRANSACTION_TYPE_LABELS,
  TRANSACTION_TYPE_TONES,
} from '@/shared/display/transaction-display';
import { FcfaPipe } from '@/shared/pipes/fcfa.pipe';
import { SignedAmountPipe } from '@/shared/pipes/signed-amount.pipe';
import { TransactionReferencePipe } from '@/shared/pipes/transaction-reference.pipe';
import { Avatar } from '@/shared/ui/avatar/avatar';
import { Badge } from '@/shared/ui/badge/badge';
import { ConfirmDialog } from '@/shared/ui/confirm-dialog/confirm-dialog';
import { FieldError } from '@/shared/ui/field-error/field-error';
import { showsError } from '@/shared/ui/field-error/field-state';
import { Icon } from '@/shared/ui/icon/icon';
import { StatusMessage } from '@/shared/ui/status-message/status-message';
import { WalletNumberPipe } from '@/shared/pipes/wallet-number.pipe';
import { ToastService } from '@/core/services/toast.service';

interface UserFormModel {
  lastName: string;
  firstName: string;
  email: string;
  phoneNumber: string;
  role: UserRole;
  password: string;
}

const ROLE_OPTIONS: readonly { value: UserRole; label: string }[] = [
  { value: 'USER', label: 'Client' },
  { value: 'ADMIN', label: 'Administrateur' },
];

const USER_TRANSACTIONS_COUNT = 5;

/** Creation (`/admin/users/new`) and edition (`/admin/users/:id`) of a user. */
@Component({
  selector: 'app-admin-user-form',
  imports: [
    DatePipe,
    FormField,
    RouterLink,
    Avatar,
    Badge,
    ConfirmDialog,
    FieldError,
    Icon,
    StatusMessage,
    FcfaPipe,
    SignedAmountPipe,
    TransactionReferencePipe,
    WalletNumberPipe,
  ],
  templateUrl: './admin-user-form.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'flex flex-col gap-7' },
})
export class AdminUserForm {
  private readonly router = inject(Router);
  private readonly userService = inject(UserService);
  private readonly toast = inject(ToastService);

  /** Route parameter `:id`. Absent on the creation route. */
  readonly id = input<string | undefined>();

  protected readonly isCreation = computed(() => this.id() === undefined);
  private readonly userId = computed(() => (this.id() === undefined ? null : Number(this.id())));

  protected readonly userResource = httpResource<User>(() => {
    const userId = this.userId();
    return userId === null ? undefined : { url: API_ENDPOINTS.users.byId(userId) };
  });
  protected readonly user = computed(() => readResourceValue(this.userResource));

  protected readonly walletResource = httpResource<Wallet>(() => {
    const userId = this.userId();
    return userId === null ? undefined : { url: API_ENDPOINTS.wallets.byOwner(userId) };
  });
  protected readonly wallet = computed(() => readResourceValue(this.walletResource));

  private readonly transactionsResource = httpResource<PageResponse<Transaction>>(() => {
    const wallet = this.wallet();
    return wallet
      ? {
          url: API_ENDPOINTS.wallets.transactions(wallet.id),
          params: { page: 0, size: USER_TRANSACTIONS_COUNT, sort: 'createdAt,desc' },
        }
      : undefined;
  });
  protected readonly transactions = computed(
    () => readResourceValue(this.transactionsResource)?.content ?? [],
  );

  protected readonly userFullName = computed(() => {
    const user = this.user();
    return user ? `${user.lastName} ${user.firstName}` : '';
  });

  private readonly userModel = signal<UserFormModel>({
    lastName: '',
    firstName: '',
    email: '',
    phoneNumber: '',
    role: 'USER',
    password: '',
  });

  protected readonly userForm = form(this.userModel, (path) => {
    required(path.lastName, { message: 'Saisissez le nom.' });
    required(path.firstName, { message: 'Saisissez les prénoms.' });
    required(path.email, { message: "Saisissez l'adresse e-mail." });
    email(path.email, { message: 'Saisissez une adresse e-mail valide.' });
    required(path.phoneNumber, { message: 'Saisissez le numéro de téléphone.' });
    validate(path.phoneNumber, ({ value }) =>
      !value() || IVORIAN_PHONE_PATTERN.test(toLocalPhoneDigits(value()))
        ? null
        : { kind: 'phone', message: 'Numéro invalide : 10 chiffres commençant par 01, 05 ou 07.' },
    );
    validate(path.password, ({ value }) =>
      this.isCreation() && value().length < 8
        ? { kind: 'minLength', message: 'Le mot de passe doit contenir au moins 8 caractères.' }
        : null,
    );
  });

  protected readonly roleOptions = ROLE_OPTIONS;
  protected readonly typeLabels = TRANSACTION_TYPE_LABELS;
  protected readonly typeTones = TRANSACTION_TYPE_TONES;
  protected readonly submissionError = signal<string | null>(null);
  protected readonly isSubmitting = signal(false);
  protected readonly isDeletionDialogOpen = signal(false);
  protected readonly isDeleting = signal(false);
  protected readonly showsError = showsError;

  constructor() {
    // Fill the form once the user to edit has been loaded.
    effect(() => {
      const user = this.user();
      if (!user) return;
      untracked(() =>
        this.userModel.set({
          lastName: user.lastName,
          firstName: user.firstName,
          email: user.email,
          phoneNumber: formatLocalPhone(user.phoneNumber),
          role: user.role,
          password: '',
        }),
      );
    });
  }

  protected onSubmit(event: Event): void {
    event.preventDefault();
    void submit(this.userForm, async () => {
      this.submissionError.set(null);
      this.isSubmitting.set(true);
      const {
        lastName,
        firstName,
        email: emailAddress,
        phoneNumber,
        role,
        password,
      } = this.userModel();
      const profilePayload: UpdateUserPayload = {
        lastName: lastName.trim(),
        firstName: firstName.trim(),
        email: emailAddress.trim().toLowerCase(),
        phoneNumber: toInternationalPhone(phoneNumber),
        role,
      };
      try {
        const userId = this.userId();
        await firstValueFrom(
          userId === null
            ? this.userService.create({ ...profilePayload, password } satisfies CreateUserPayload)
            : this.userService.update(userId, profilePayload),
        );
        const fullName = `${profilePayload.lastName} ${profilePayload.firstName}`;
        if (userId === null) {
          this.toast.success('Utilisateur créé', `${fullName} a été ajouté.`);
        } else {
          this.toast.success(
            'Modifications enregistrées',
            `Le profil de ${fullName} a été mis à jour.`,
          );
        }
        await this.router.navigate(['/admin/users']);
      } catch (error) {
        this.submissionError.set(
          extractErrorMessage(error, "L'enregistrement de l'utilisateur a échoué."),
        );
      } finally {
        this.isSubmitting.set(false);
      }
    });
  }

  protected async confirmDeletion(): Promise<void> {
    const userId = this.userId();
    if (userId === null) return;
    this.isDeleting.set(true);
    try {
      await firstValueFrom(this.userService.delete(userId));
      this.isDeletionDialogOpen.set(false);
      this.toast.success('Utilisateur supprimé', `${this.userFullName()} a été supprimé.`);
      await this.router.navigate(['/admin/users']);
    } catch (error) {
      this.isDeletionDialogOpen.set(false);
      this.toast.error(
        'Suppression impossible',
        extractErrorMessage(error, "La suppression de l'utilisateur a échoué."),
      );
    } finally {
      this.isDeleting.set(false);
    }
  }
}
