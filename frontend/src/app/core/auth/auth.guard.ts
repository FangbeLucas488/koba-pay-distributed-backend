import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '@/core/auth/auth.service';

/** Only signed-in users can enter. Others are sent to the login page. */
export const authGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  return authService.isAuthenticated() ? true : inject(Router).createUrlTree(['/login']);
};

/** Only administrators can enter. Signed-in clients are sent back to their wallet. */
export const adminGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);
  if (!authService.isAuthenticated()) return router.createUrlTree(['/login']);
  return authService.isAdmin() ? true : router.createUrlTree(['/wallet']);
};

/** Login/register are for visitors only. Signed-in users go to their home route. */
export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  return authService.isAuthenticated()
    ? inject(Router).createUrlTree([authService.homeRoute()])
    : true;
};

/** Root path: redirects to the right place depending on the session. */
export const homeRedirectGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);
  return router.createUrlTree([authService.isAuthenticated() ? authService.homeRoute() : '/login']);
};
