import { Component, OnInit, ViewChild, ElementRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { faCamera, faTimes, faEye, faEyeSlash } from '@fortawesome/free-solid-svg-icons';
import { UserService } from 'src/app/services/user/user.service';
import { catchError } from 'rxjs/operators';
import { of } from 'rxjs';
import { User, UserRole } from 'src/app/models/user.model';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { HeaderComponent } from '../../shared/header/header.component';
import { LoadingComponent } from '../../shared/loading/loading.component';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    FontAwesomeModule,
    HeaderComponent,
    LoadingComponent
  ],
  templateUrl: './profile.component.html',
  styleUrls: ['./profile.component.scss']
})
export class ProfileComponent implements OnInit {
  profileForm!: FormGroup;
  user!: User;
  private initialUser!: User;
  roles!: any[];
  showPasswordFields: boolean = false;
  showCurrentPassword: boolean = false;
  showNewPassword: boolean = false;
  UserRole: typeof UserRole = UserRole;
  isLoading!: boolean;

  faTimes = faTimes;
  faCamera = faCamera;
  faEye = faEye;
  faEyeSlash = faEyeSlash;
  selectedAvatarFile: File | null = null;
  avatarPreview: string | null = null;
  avatarError: string | null = null;
  readonly MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB en bytes
  readonly ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];

  @ViewChild('avatarInput') avatarInput!: ElementRef<HTMLInputElement>;

  constructor(
    private fb: FormBuilder,
    private userService: UserService,
    private alertService: AlertesService
  ) { }

  ngOnInit(): void {
    this.profileForm = this.fb.group({
      name: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      role: ['', Validators.required],
      currentPassword: [''],
      newPassword: [''],
    });
    this.roles = this.userService.roles();

    this.getProfile();
  }

  getProfile(): void {
    this.isLoading = true;
    this.userService.getProfile().pipe(
      catchError((err: any) => {
        this.isLoading = false;
        console.error('Erreur lors de la récupération du profil', err);
        return of(null);
      })
    ).subscribe((data: any) => {
      if (data) {
        this.isLoading = false;

        this.user = data;
        this.initialUser = {
          ...data,
          name: data.name.trim()
        }; // Sauvegarde de l'état initial

        this.profileForm = this.fb.group({
          name: [this.user.name.trim(), Validators.required],
          email: [this.user.email.trim(), [Validators.required, Validators.email]],
          role: [this.user.role, Validators.required],
          currentPassword: [''],
          newPassword: [''],
        });
      }
    });
  }

  getModifiedFields(): Partial<User> {
    const current = this.profileForm.value;
    const modified: Partial<User> = {};

    Object.keys(current).forEach((key) => {

      const field = key as keyof User;

      if (current[field] && current[field].toLowerCase().trim() !== this.initialUser[field]?.toLowerCase() && current[field].trim() !== '') {
        modified[field] = current[field].trim();
      }
    });

    return modified;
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
        this.avatarPreview = null;
        input.value = '';
        return;
      }

      if (file.size > this.MAX_FILE_SIZE) {
        this.avatarError = `L'image est trop volumineuse (${(file.size / 1024 / 1024).toFixed(2)}MB). Maximum 2MB.`;
        this.selectedAvatarFile = null;
        this.avatarPreview = null;
        input.value = '';
        return;
      }

      // Tout est valide, on peut continuer
      this.selectedAvatarFile = file;

      const reader = new FileReader();
      reader.onload = (e: any) => {
        this.avatarPreview = e.target.result;
        // Marquer le formulaire comme modifié
        this.profileForm.markAsDirty();
      };
      reader.readAsDataURL(file);
    }
  }

  removeAvatarPreview() {
    this.selectedAvatarFile = null;
    this.avatarPreview = null;
    this.avatarError = null;
    if (this.avatarInput) {
      this.avatarInput.nativeElement.value = '';
    }
  }

  onSubmit() {
    if (this.profileForm.valid) {
      const modifiedFields = this.getModifiedFields();
      const hasModifications = Object.keys(modifiedFields).length > 0 || this.selectedAvatarFile;

      if (hasModifications) {

        const formData = new FormData();

        Object.keys(modifiedFields).forEach((key: any) => {
          formData.append(key, (modifiedFields as any)[key]);
        });

        if (this.selectedAvatarFile) {
          formData.append('avatar', this.selectedAvatarFile);
        }

        this.userService.updateProfile(formData).pipe(
          catchError((err: any) => {
            console.error('Erreur lors de la mise à jour du profil', err);
            this.alertService.error('Erreur lors de la mise à jour du profil');
            return of(null);
          })
        ).subscribe((response: any) => {
          let userUpdated: any;
          const message = response.message;
          this.alertService.success(message + ' 🎉');
          const tokenUpdated = response.tokenUpdated;
          if (tokenUpdated) {
            userUpdated = response.auth;
          } else {
            userUpdated = response.user;
          }

          this.user = userUpdated;
          this.initialUser = {
            ...userUpdated,
            name: userUpdated.name.trim()
          };
          this.removeAvatarPreview();
          this.profileForm.markAsPristine();
        });
      } else {
        this.alertService.info('Aucun changement détecté.');
        this.resetForm();
      }
    }
  }
  resetForm() {
    this.profileForm.reset({
      name: this.user.name.trim(),
      email: this.user.email.trim(),
      role: this.user.role.trim(),
      currentPassword: '',
      newPassword: ''
    });

    this.removeAvatarPreview();
  }
  togglePasswordFields(): void {
    this.showPasswordFields = !this.showPasswordFields;

    const currentPassword = this.profileForm.get('currentPassword');
    const newPassword = this.profileForm.get('newPassword');

    if (this.showPasswordFields) {
      currentPassword?.setValidators([Validators.required]);
      newPassword?.setValidators([Validators.required, Validators.minLength(6)]);
    } else {
      currentPassword?.clearValidators();
      newPassword?.clearValidators();
      currentPassword?.reset();
      newPassword?.reset();
    }

    currentPassword?.updateValueAndValidity();
    newPassword?.updateValueAndValidity();
  }

}
