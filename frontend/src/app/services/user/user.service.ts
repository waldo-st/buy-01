import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { environment } from 'src/environments/environment';
import { tap } from 'rxjs/operators';
import { AuthService } from '../auth/auth.service';
import { User } from 'src/app/models/user.model';

@Injectable({
  providedIn: 'root'
})
export class UserService {

  private apiUrl: string = '';

  constructor(private http: HttpClient, private router: Router, private authService: AuthService) {
    this.apiUrl = environment.apiUrl;
  }

  roles(): any[] {
    return [
      { value: 'CLIENT', label: 'Client' },
      { value: 'SELLER', label: 'Vendeur' }
    ];
  }

  getProfile() {
    return this.http.get(`${this.apiUrl}users/me`);
  }

  updateProfile(data: any) {
    return this.http.put(`${this.apiUrl}users/me`, data ).pipe(
      tap((response: any) => {
        const tokenUpdated = response.tokenUpdated;
        if (tokenUpdated) {
          this.authService.setCurrentUser(response.auth);
        } else {
          let userCurrent = this.authService.getCurrentUser();
          if (userCurrent) {
            Object.assign(userCurrent, response.user);
            this.authService.setCurrentUser(userCurrent);
          }
        }
      })
    );
  }
}
