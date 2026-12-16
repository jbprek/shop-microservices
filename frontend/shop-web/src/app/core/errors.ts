import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';

import { ProblemDetail } from './models';

/** Set on a request whose errors the caller shows itself. */
export const QUIET = new HttpContextToken<boolean>(() => false);

/** A readable message for a failed API call, from its problem detail (RFC 9457) where there is one. */
export function messageOf(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Something went wrong';
  }
  if (error.status === 0) {
    return 'The shop is not reachable. Please try again shortly.';
  }
  const problem = (error.error ?? {}) as ProblemDetail;
  if (error.status === 401) {
    return 'Please sign in again.';
  }
  if (error.status === 403) {
    return 'You are not allowed to do this.';
  }
  return problem.detail || problem.title || `Request failed (HTTP ${error.status})`;
}

/** Shows API errors in a snackbar, unless the request is {@link QUIET}. */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const snackBar = inject(MatSnackBar);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (!request.context.get(QUIET)) {
        snackBar.open(messageOf(error), 'Close', { duration: 6000 });
      }
      return throwError(() => error);
    }),
  );
};
