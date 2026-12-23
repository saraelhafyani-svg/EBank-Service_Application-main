import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Auth } from './auth';

export const loggedIn: CanActivateFn = () => {
  const auth = inject(Auth);
  return auth.loggedIn() ? true : inject(Router).createUrlTree(['/login']);
};

export const withRole = (role: string): CanActivateFn => () => {
  const auth = inject(Auth);
  if (!auth.loggedIn()) return inject(Router).createUrlTree(['/login']);
  return auth.hasRole(role) ? true : inject(Router).createUrlTree(['/accounts']);
};
