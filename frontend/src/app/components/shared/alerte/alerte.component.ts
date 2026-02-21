import { Component } from '@angular/core';
import { Alert, AlertesService } from 'src/app/services/alertes/alertes.service';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-alerte',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './alerte.component.html',
  styleUrl: './alerte.component.scss'
})
export class AlerteComponent {
  alerts: Alert[] = [];

  constructor(private alertesService: AlertesService) {
    this.alertesService.alerts$.subscribe((alerts: Alert[]) => this.alerts = alerts);
  }

  close(id: number) {
    this.alertesService.close(id);
  }
}
