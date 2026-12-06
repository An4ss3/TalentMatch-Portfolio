import { HttpErrorResponse, HttpInterceptorFn, HttpParams } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';
import { Problem, Role } from './models';

/** Adds the bearer token to API calls and handles 401 (expired/revoked session) globally. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const isApi = req.url.startsWith(environment.apiUrl);
  const token = auth.token;
  const request = isApi && token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  const isLogin = req.url.endsWith('/auth/login') || req.url.endsWith('/auth/register');
  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (isApi && error.status === 401 && !isLogin) {
        auth.sessionExpired();
      }
      return throwError(() => error);
    }),
  );
};

/** Requires an authenticated user. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  return auth.isLoggedIn()
    ? true
    : inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

/** Requires one of route.data.roles. The backend enforces the same rules. */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const roles = (route.data['roles'] ?? []) as Role[];
  return auth.hasRole(...roles) ? true : inject(Router).createUrlTree(['/dashboard'], { queryParams: { denied: 1 } });
};

/** Login and register pages are only for anonymous visitors. */
export const guestGuard: CanActivateFn = () =>
  inject(AuthService).isLoggedIn() ? inject(Router).createUrlTree(['/dashboard']) : true;

/** Readable message from a backend ProblemDetail or a network error. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Cannot reach the server. Check that the backend is running.';
    }
    const problem = error.error as Problem | null;
    if (problem?.fieldErrors && Object.keys(problem.fieldErrors).length) {
      return Object.values(problem.fieldErrors)[0];
    }
    if (problem?.detail) {
      return problem.detail;
    }
    if (error.status === 403) {
      return 'You are not allowed to perform this operation.';
    }
    if (error.status === 404) {
      return 'The requested item was not found.';
    }
  }
  return 'An unexpected error occurred.';
}

/** Field errors of a 400 response, keyed by field name. */
export function fieldErrors(error: unknown): Record<string, string> {
  return error instanceof HttpErrorResponse ? ((error.error as Problem | null)?.fieldErrors ?? {}) : {};
}

/** Builds query parameters, skipping empty values. */
export function toParams(values: Record<string, unknown>): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== null && value !== undefined && value !== '') {
      params = params.set(key, String(value));
    }
  }
  return params;
}
