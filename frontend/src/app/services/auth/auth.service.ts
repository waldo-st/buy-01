import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, BehaviorSubject } from 'rxjs';
import { tap, catchError } from 'rxjs/operators';
import { Router } from '@angular/router';
import { StorageService } from '../storage/storage.service';
import { User } from 'src/app/models/user.model';
import { environment } from 'src/environments/environment';
import { of } from 'rxjs'

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private apiUrl: string = '';
  private initializedSubject = new BehaviorSubject<boolean>(false);
  public initialized$ = this.initializedSubject.asObservable();
  private avatarSubject = new BehaviorSubject<string | null>(this.getStoredAvatar());
  public avatar$: Observable<string | null> = this.avatarSubject.asObservable();


  constructor(private http: HttpClient, private router: Router, private storage: StorageService) {
    this.apiUrl = environment.apiUrl;
  }

  isInitialized(): boolean {
    return this.initializedSubject.value;
  }

  setInitialized(value: boolean): void {
    this.initializedSubject.next(value);
  }

  login(request: any): Observable<User> {
    return this.http.post<User>(`${this.apiUrl}users/auth/login`, request).pipe(
      tap((user: any) => {
        const token = user.accessToken;
        if (token) {
          this.setCurrentUser(user);
        }
      })
    );
  }

  register(request: any): Observable<User> {
    return this.http.post<User>(`${this.apiUrl}users/auth/register`, request);
  }

  validateToken(request: any): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}users/auth/validate`, { params: request }).pipe(
      tap((data: any) => {
        if (data && !data.valid) {
          this.clearAuth();
          this.router.navigate(['/']);
        }
      }),
      catchError((err: any) => {
        this.clearAuth();
        this.setInitialized(true);
        return of(null);
      })
    );
  }

  logout(): void {
    this.clearAuth();
    this.router.navigate(['/']);
  }

  getCurrentUser(): User | null {
    const currentUserStr = this.storage.getItem('currentUser');
    const userCurrent = currentUserStr ? JSON.parse(currentUserStr) : null;
    return userCurrent;
  }

  private getStoredAvatar(): string | null {
    const currentUserStr = this.storage.getItem('currentUser');
    if (currentUserStr) {
      const user = JSON.parse(currentUserStr);
      return user?.avatar || null;
    }
    return null;
  }

  setCurrentUser(user: any): void {
    this.storage.setItem('currentUser', JSON.stringify(user));

    if (user.avatar && user.avatar !== this.avatarSubject.value) {
      this.avatarSubject.next(user.avatar);
    }
  }

  isConnected(): boolean {
    return this.getCurrentUser() !== null;
  }

  private clearAuth(): void {
    this.storage.removeItem('currentUser');
  }

}
