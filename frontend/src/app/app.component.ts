import { Component, OnInit } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AlerteComponent } from './components/shared/alerte/alerte.component';
import { AuthService } from './services/auth/auth.service';
import { LoadingComponent } from './components/shared/loading/loading.component';
import { CommonModule } from '@angular/common';
import { HeaderComponent } from './components/shared/header/header.component';


@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, AlerteComponent, LoadingComponent, CommonModule, HeaderComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent implements OnInit {
  title = 'frontend';
  isInitialized: boolean = false;
  load!: boolean;

  constructor(private authService: AuthService) { }

  ngOnInit(): void {
    this.load = true
    this.authService.initialized$.subscribe((initialized: any) => {
      setTimeout(() => {
        this.isInitialized = initialized;
      }, 500)
    })
  }
}
