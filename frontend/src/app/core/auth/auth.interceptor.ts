import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { API_ENDPOINTS } from '@/core/config/api-endpoints';
import { AuthService } from '@/core/auth/auth.service';

const PUBLIC_ENDPOINTS: readonly string[] = [API_ENDPOINTS.auth.login, API_ENDPOINTS.auth.register];

/** Attaches the bearer token and ends the session when the API answers 401. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const authService = inject(AuthService);
  const isPublicEndpoint = PUBLIC_ENDPOINTS.some((endpoint) => request.url.endsWith(endpoint));
  const accessToken = authService.accessToken();

  const authorizedRequest =
    accessToken && !isPublicEndpoint
      ? request.clone({ setHeaders: { Authorization: `Bearer ${accessToken}` } })
      : request;

  return next(authorizedRequest).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && !isPublicEndpoint) {
        authService.logout();
      }
      return throwError(() => error);
    }),
  );
};
