import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Auth } from './auth';
import { API } from './config';

// Adds the Keycloak token to every call that goes through the gateway
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = inject(Auth).accessToken;
  return token && req.url.startsWith(API)
    ? next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))
    : next(req);
};
