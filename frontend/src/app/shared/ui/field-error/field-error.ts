import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { FieldTree } from '@angular/forms/signals';

/** Shows the first validation message of a field once the user has interacted with it. */
@Component({
  selector: 'app-field-error',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (message(); as errorMessage) {
      <p class="field-message-error" role="alert">{{ errorMessage }}</p>
    }
  `,
})
export class FieldError {
  readonly field = input.required<FieldTree<unknown>>();

  protected readonly message = computed(() => {
    const fieldState = this.field()();
    if (!fieldState.touched() || !fieldState.invalid()) return null;
    return fieldState.errors()[0]?.message ?? null;
  });
}
