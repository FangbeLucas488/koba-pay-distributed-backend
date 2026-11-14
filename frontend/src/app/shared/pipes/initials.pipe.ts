import { Pipe, PipeTransform } from '@angular/core';

/** `"Koné Awa" | initials` -> "KA" (two letters at most). */
@Pipe({ name: 'initials' })
export class InitialsPipe implements PipeTransform {
  transform(fullName: string | null | undefined): string {
    return (fullName ?? '')
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((namePart) => namePart[0].toUpperCase())
      .join('');
  }
}
