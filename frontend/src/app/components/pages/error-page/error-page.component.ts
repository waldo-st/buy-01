import { Component } from '@angular/core';
import { ActivatedRoute, RouterModule } from '@angular/router';

@Component({
  selector: 'app-error-page',
  standalone: true,
  imports: [RouterModule],
  templateUrl: './error-page.component.html',
  styleUrl: './error-page.component.scss'
})
export class ErrorPageComponent {
  code: number | null = null;
  message: string = 'Une erreur est survenue';

  constructor(private route: ActivatedRoute) {
    this.route.queryParams.subscribe((params: any) => {
      this.code = params['code'] ? +params['code'] : null;
      this.message = params['message'] || this.message;
    });
  }
}
