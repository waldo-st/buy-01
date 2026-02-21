import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth/auth.service';
import { User } from '../models/user.model';

export const authInterceptor: HttpInterceptorFn = (req: any, next: any) => {
  const authService = inject(AuthService);

  const currentUser: User | null = authService.getCurrentUser();

  // URLs à exclure
  const excludedRoutes = ['/login', '/register'];

  // Vérifier si l'URL correspond à une route exclue
  const isExcluded = excludedRoutes.some(url => req.url.includes(url));

  if (currentUser && currentUser.accessToken && !isExcluded) {
    req = req.clone({
      setHeaders: {
        Authorization: `Bearer ${currentUser.accessToken}`
      }
    });
  }

  return next(req);
};
