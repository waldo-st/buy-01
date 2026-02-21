import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth/auth.service';
import { inject } from '@angular/core';
import { UserRole } from '../models/user.model';

export const roleGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const userRole: typeof UserRole = UserRole;
  const role = authService.getCurrentUser()?.role;
  if (role === userRole.SELLER) {
    return true;
  } else {
    router.navigate(['/error'], {
      queryParams: { code: 403, message: 'Accès interdit' }
    });
    return false;
  }
};
