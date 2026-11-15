import { FieldTree } from '@angular/forms/signals';

/** True when the field is invalid AND the user already interacted with it. */
export function showsError(field: FieldTree<unknown>): boolean {
  const fieldState = field();
  return fieldState.touched() && fieldState.invalid();
}
