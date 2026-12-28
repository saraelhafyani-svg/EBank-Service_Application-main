import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { Auth } from './auth';
import { AGENT, API } from './config';

// Adds the Keycloak token to the calls to our own services, never to other sites
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(API + '/') && !req.url.startsWith(AGENT + '/')) return next(req);
  const auth = inject(Auth);
  const router = inject(Router);
  const token = auth.accessToken;
  const secured = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  return next(secured).pipe(tap({
    error: (e: unknown) => {
      if (e instanceof HttpErrorResponse && e.status === 401) {
        auth.logout();
        router.navigate(['/login']);
      }
    }
  }));
};
