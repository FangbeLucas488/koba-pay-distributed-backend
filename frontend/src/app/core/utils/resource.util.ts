import { Resource } from '@angular/core';

/**
 * Reads a resource value without throwing: `Resource.value()` throws while the resource is in error state,
 * so templates and computed signals use this helper instead.
 */
export function readResourceValue<T>(resource: Resource<T | undefined>): T | undefined {
  return resource.error() ? undefined : resource.value();
}
