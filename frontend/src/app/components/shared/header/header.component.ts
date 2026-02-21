import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { Subscription } from 'rxjs';
import { AuthService } from 'src/app/services/auth/auth.service';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './header.component.html',
  styleUrl: './header.component.scss'
})
export class HeaderComponent implements OnInit, OnDestroy {

  avatar!: string
  private avatarSubscription?: Subscription;

  constructor(private authService: AuthService) { }

  ngOnInit(): void {
    this.avatarSubscription = this.authService.avatar$.subscribe((avatar: any) => {
      this.avatar = avatar;
    })
  }

  isConnected(): boolean {
    return this.authService.isConnected();
  }

  logout(): void {
    this.authService.logout();
  }

  userRole(): String | null {
    return this.authService.getCurrentUser()?.role || null;
  }

  ngOnDestroy() {
    this.avatarSubscription?.unsubscribe();
  }
}
