import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export type AlertType = 'success' | 'warning' | 'error' | 'info';

export interface Alert {
  id: number;
  message: string;
  type: AlertType;
}

@Injectable({
  providedIn: 'root'
})
export class AlertesService {

  private alertsSubject = new BehaviorSubject<Alert[]>([]);
  alerts$ = this.alertsSubject.asObservable();

  private counter = 0;

  show(message: string, type: AlertType = 'info', duration: number = 3000) {
    const id = ++this.counter;
    const newAlert: Alert = { id, message, type };

    this.alertsSubject.next([...this.alertsSubject.value, newAlert]);

    if (duration > 0) {
      setTimeout(() => this.close(id), duration);
    }
  }
  success(message: string) {
    this.show(message, 'success', 3000);
  }
  warning(message: string) {
    this.show(message, 'warning', 3000);
  }
  error(message: string) {
    this.show(message, 'error', 3000);
  }
  info(message: string) {
    this.show(message, 'info', 3000);
  }
  close(id: number) {
    this.alertsSubject.next(this.alertsSubject.value.filter((alert: Alert) => alert.id !== id));
  }
}
