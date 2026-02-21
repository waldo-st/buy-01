import { Component, ViewChild, ElementRef } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { CommonModule } from '@angular/common';
import { OnInit } from '@angular/core';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { faCamera, faTimes } from '@fortawesome/free-solid-svg-icons';
import { catchError } from 'rxjs/operators';
import { AuthService } from 'src/app/services/auth/auth.service';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule, FontAwesomeModule],
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.scss']
})
export class RegisterComponent implements OnInit {

  registerForm!: FormGroup;
  errorMessage: string | null = null;

  selectedAvatarFile: File | null = null;
  avatarError: string | null = null;
  faTimes = faTimes;
  faCamera = faCamera;
  @ViewChild('avatarRegister') avatarInput!: ElementRef<HTMLInputElement>;

  readonly MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB en bytes
  readonly ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router
  ) {
  }

  ngOnInit(): void {
    this.registerForm = this.fb.group({
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(6)]],
      name: ['', Validators.required],
      role: ['CLIENT', Validators.required],
    });
    this.registerForm.get('role')?.valueChanges.subscribe((role: any) => {
      if (role !== 'SELLER') {
        this.removeAvatarPreview();
      }
    });
  }


  onSubmit(): void {
    if (this.registerForm.valid) {
      const formData = new FormData();

      // Ajouter les champs texte
      formData.append('email', this.registerForm.get('email')?.value);
      formData.append('password', this.registerForm.get('password')?.value);
      formData.append('name', this.registerForm.get('name')?.value);
      formData.append('role', this.registerForm.get('role')?.value);

      // Ajouter l'image si elle existe
      if (this.selectedAvatarFile) {
        formData.append('avatar', this.selectedAvatarFile);
      }

      this.authService.register(formData).pipe(
        catchError((err: any) => {
          this.errorMessage = err.error?.message || err.error?.error || 'Registration failed';
          return [];
        })
      ).subscribe((user: any) => {
        if (user) {
          this.removeAvatarPreview();
          this.router.navigate(['/login']);
        }
      });
    }
  }

  triggerFileInput() {
    this.avatarInput.nativeElement.click();
  }

  onAvatarChange(event: Event) {
    const input = event.target as HTMLInputElement;
    this.avatarError = null;

    if (input.files && input.files[0]) {
      const file = input.files[0];

      if (!this.ALLOWED_TYPES.includes(file.type)) {
        this.avatarError = 'Format non supporté. Utilisez JPEG, PNG, GIF ou WEBP.';
        this.selectedAvatarFile = null;
        input.value = '';
        return;
      }

      if (file.size > this.MAX_FILE_SIZE) {
        this.avatarError = `L'image est trop volumineuse (${(file.size / 1024 / 1024).toFixed(2)}MB). Maximum 2MB.`;
        this.selectedAvatarFile = null;
        input.value = '';
        return;
      }

      // Tout est valide, on peut continuer
      this.selectedAvatarFile = file;
    }
  }

  removeAvatarPreview() {
    this.selectedAvatarFile = null;
    this.avatarError = null;

    if (this.avatarInput) {
      this.avatarInput.nativeElement.value = '';
    }
  }
}
