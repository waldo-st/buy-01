import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError } from 'rxjs/operators';
import { throwError } from 'rxjs';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  return next(req).pipe(
    catchError((err: any) => {
      let code = err.status || 0;
      let message = err.error?.message || err.error?.error || 'Une erreur est survenue';
      console.error('HTTP Error:', { code, message, err });
      if (!err.status) {
        console.error('Network error:', err);
        return throwError(() => err);
      }
      handleErrorNavigation(router, code, message);
      return throwError(() => err);
    })
  );
};

function handleErrorNavigation(router: Router, code: number, message: string): void {
  const specialCases: Record<number, (msg: string) => boolean> = {
    400: (msg) => {
      if (msg.includes('email existe déjà')
        || msg === 'Registration failed') {
        router.navigate(['/register']);
        return true;
      }
      return false;
    },
    401: (msg) => {
      if (msg === 'Email ou mot de passe incorrect'
        || msg === 'Login failed') {
        router.navigate(['/login']);
        return true;
      }
      router.navigate(['/']);
      return true;
    }
  };
  if (specialCases[code]?.(message)) {
    return;
  }

  const errorCodes = [400, 403, 404, 500];
  if (errorCodes.includes(code)) {
    router.navigate(['/error'], { queryParams: { code, message } });
  }
}