import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';

import { extractErrorMessage } from './http-error.util';

describe('extractErrorMessage', () => {
  it('returns backend validation field messages when available', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        timestamp: '2026-11-14T17:00:00Z',
        status: 400,
        error: 'Bad Request',
        message: 'Données de la requête invalides',
        path: '/api/v1/user-wallet-service/users',
        fieldErrors: {
          phoneNumber: 'Numéro ivoirien invalide',
          amount: 'Le montant minimum est de 1 XOF',
        },
      },
    });

    expect(extractErrorMessage(error, 'Échec')).toBe(
      'Numéro ivoirien invalide Le montant minimum est de 1 XOF',
    );
  });

  it('uses the backend API error message when there are no field errors', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: {
        timestamp: '2026-11-14T17:00:00Z',
        status: 409,
        error: 'Conflict',
        message: 'Solde insuffisant',
        path: '/api/v1/transaction-management-service/transactions/me',
      },
    });

    expect(extractErrorMessage(error, 'Échec')).toBe('Solde insuffisant');
  });

  it('preserves messages from non-standard HTTP error bodies', () => {
    const error = new HttpErrorResponse({ status: 502, error: { message: 'Gateway indisponible' } });

    expect(extractErrorMessage(error, 'Échec')).toBe('Gateway indisponible');
  });
});
