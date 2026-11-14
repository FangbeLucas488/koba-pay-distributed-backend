import { ChangeDetectionStrategy, Component, input, model, output, signal } from '@angular/core';
import { FormValueControl } from '@angular/forms/signals';

import { Icon } from '@/shared/ui/icon/icon';

/** Password input with a show/hide toggle. Usable with `[formField]`. */
@Component({
  selector: 'app-password-field',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'relative block' },
  template: `
    <input
      class="field pr-13"
      [class.field-error]="invalid() && touched()"
      [id]="inputId()"
      [type]="isVisible() ? 'text' : 'password'"
      [value]="value()"
      [placeholder]="placeholder()"
      [attr.autocomplete]="autocomplete()"
      [attr.aria-invalid]="(invalid() && touched()) || null"
      (input)="onInput($event)"
      (blur)="touch.emit()"
    />
    <button
      type="button"
      class="absolute top-0.5 right-0.5 flex size-touch cursor-pointer items-center justify-center rounded-md text-ink-muted"
      [attr.aria-label]="isVisible() ? 'Masquer le mot de passe' : 'Afficher le mot de passe'"
      [attr.aria-pressed]="isVisible()"
      (click)="isVisible.set(!isVisible())"
    >
      <app-icon [name]="isVisible() ? 'eye-off' : 'eye'" />
    </button>
  `,
})
export class PasswordField implements FormValueControl<string> {
  readonly value = model('');
  readonly invalid = input(false);
  readonly touched = input(false);
  readonly touch = output<void>();

  readonly inputId = input.required<string>();
  readonly placeholder = input('••••••••');
  readonly autocomplete = input('current-password');

  protected readonly isVisible = signal(false);

  protected onInput(event: Event): void {
    this.value.set((event.target as HTMLInputElement).value);
  }
}
