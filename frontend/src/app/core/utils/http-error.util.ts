import { HttpErrorResponse } from '@angular/common/http';

import { ApiErrorResponse } from '@/core/models/api-error.model';

/** Extracts a user-facing message from an API error, falling back to the given default. */
export function extractErrorMessage(error: unknown, fallbackMessage: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'Impossible de joindre le serveur. Vérifiez votre connexion.';
    const body: unknown = error.error;
    if (isApiErrorResponse(body)) {
      const fieldMessages = Object.values(body.fieldErrors ?? {}).filter(
        (message) => typeof message === 'string' && message.trim().length > 0,
      );
      if (fieldMessages.length > 0) return fieldMessages.join(' ');
    }
    if (isRecord(body)) {
      const apiMessage = body['message'];
      if (typeof apiMessage === 'string' && apiMessage.trim().length > 0) return apiMessage;
    }
  }
  return fallbackMessage;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isApiErrorResponse(value: unknown): value is ApiErrorResponse {
  if (!isRecord(value)) return false;
  const body = value;
  return (
    typeof body['timestamp'] === 'string' &&
    typeof body['status'] === 'number' &&
    typeof body['error'] === 'string' &&
    typeof body['message'] === 'string' &&
    typeof body['path'] === 'string' &&
    (body['fieldErrors'] === undefined || isStringRecord(body['fieldErrors']))
  );
}

function isStringRecord(value: unknown): value is Record<string, string> {
  return (
    typeof value === 'object' &&
    value !== null &&
    !Array.isArray(value) &&
    Object.values(value).every((message) => typeof message === 'string')
  );
}
