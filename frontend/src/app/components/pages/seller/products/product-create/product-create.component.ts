import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { catchError } from 'rxjs/operators';
import { of } from 'rxjs';
import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { SellerService } from 'src/app/services/seller/seller.service';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
interface ImagePreview {
  file: File;
  url: string;
}

@Component({
  selector: 'app-product-create',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    RouterModule,
    HeaderComponent
  ],
  templateUrl: './product-create.component.html',
  styleUrls: ['./product-create.component.scss']
})
export class ProductCreateComponent implements OnInit, OnDestroy {

  productForm!: FormGroup;
  imagePreviews: ImagePreview[] = [];
  isSubmitting = false;
  isDragOver = false;

  // Limites
  readonly MAX_IMAGES = 5;
  readonly MAX_FILE_SIZE = 2 * 1024 * 1024;
  readonly ACCEPTED_FORMATS = ['image/jpeg', 'image/png', 'image/webp', 'image/jpg'];

  constructor(
    private fb: FormBuilder,
    private router: Router,
    private sellerService: SellerService,
    private alertService: AlertesService
  ) { }

  ngOnInit(): void {
    this.initForm();
  }

  // Initialisation du formulaire
  private initForm(): void {
    this.productForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(3)]],
      description: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(500)]],
      price: [null, [Validators.required, Validators.min(0.01)]],
      quantity: [0, [Validators.required, Validators.min(0)]],
    });
  }

  // Calcule le pourcentage de complétion du formulaire
  getFormCompletionPercentage(): number {
    const controls = this.productForm.controls;
    const totalFields = Object.keys(controls).length;
    let filledFields = 0;

    Object.keys(controls).forEach(key => {
      const control = controls[key];
      if (control.value && control.value !== '' && control.value !== null) {
        filledFields++;
      }
    });

    // Ajoute les images dans le calcul
    const imageProgress = this.imagePreviews.length > 0 ? 1 : 0;
    const totalWithImages = totalFields + 1;
    const filledWithImages = filledFields + imageProgress;

    return Math.round((filledWithImages / totalWithImages) * 100);
  }

  // Compte les caractères d'un champ
  getCharCount(fieldName: string): number {
    const value = this.productForm.get(fieldName)?.value;
    return value ? value.length : 0;
  }

  // Gestion de la sélection de fichiers
  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files) {
      this.handleFiles(Array.from(input.files));
      input.value = ''; // Reset input
    }
  }

  // Gestion du drag over
  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = true;
  }

  // Gestion du drag leave
  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = false;
  }

  // Gestion du drop de fichiers
  onFileDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = false;

    if (event.dataTransfer?.files) {
      this.handleFiles(Array.from(event.dataTransfer.files));
    }
  }

  // Traite les fichiers sélectionnés
  private handleFiles(files: File[]): void {
    // Vérifie le nombre total d'images
    if (this.imagePreviews.length + files.length > this.MAX_IMAGES) {
      alert(`Vous ne pouvez ajouter que ${this.MAX_IMAGES} images maximum. Actuellement: ${this.imagePreviews.length}`);
      return;
    }

    files.forEach(file => {
      // Vérifie le format
      if (!this.ACCEPTED_FORMATS.includes(file.type)) {
        alert(`Format non supporté: ${file.name}. Utilisez JPG, PNG ou WebP.`);
        return;
      }

      // Vérifie la taille
      if (file.size > this.MAX_FILE_SIZE) {
        alert(`Le fichier ${file.name} est trop volumineux (max 3 MB).`);
        return;
      }

      // Crée l'aperçu
      const reader = new FileReader();
      reader.onload = (e) => {
        this.imagePreviews.push({
          file: file,
          url: e.target?.result as string
        });
      };
      reader.readAsDataURL(file);
    });
  }

  // Supprime une image
  removeImage(index: number): void {
    if (confirm('Êtes-vous sûr de vouloir supprimer cette image ?')) {
      this.imagePreviews.splice(index, 1);
    }
  }

  // Soumet le formulaire
  onSubmit(): void {
    if (this.productForm.invalid) {
      this.markFormGroupTouched(this.productForm);
      alert('Veuillez remplir tous les champs obligatoires.');
      return;
    }

    if (this.imagePreviews.length === 0) {
      alert('Veuillez ajouter au moins une image.');
      return;
    }

    this.isSubmitting = true;

    // Prépare les données
    const formData = new FormData();
    Object.keys(this.productForm.value).forEach(key => {
      formData.append(key, this.productForm.value[key]);
    });

    // Ajoute les fichiers dans le même champ 'images'
    this.imagePreviews.forEach(preview => {
      formData.append('images', preview.file);
    });
    this.sellerService.createProduct(formData).pipe(
      catchError((err: any) => {
        this.alertService.error('Erreur creation de produit');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.isSubmitting = false;
        this.router.navigate(['/seller/dashboard']);
      }
    })
  }

  // Marque tous les champs comme touchés (pour afficher les erreurs)
  private markFormGroupTouched(formGroup: FormGroup): void {
    Object.keys(formGroup.controls).forEach(key => {
      const control = formGroup.get(key);
      control?.markAsTouched();

      if (control instanceof FormGroup) {
        this.markFormGroupTouched(control);
      }
    });
  }

  // Nettoie le composant
  ngOnDestroy(): void {
    // Libère la mémoire des URLs
    this.imagePreviews.forEach(preview => {
      URL.revokeObjectURL(preview.url);
    });
  }

  // productForm: FormGroup;
  // isSubmitting = false;
  // imagePreviews: {url: string, file: File}[] = [];

  // constructor(private fb: FormBuilder) {
  //   this.productForm = this.fb.group({
  //     name: ['', Validators.required],
  //     description: ['', Validators.required],
  //     price: ['', [Validators.required, Validators.min(0)]],
  //     stock: ['', [Validators.required, Validators.min(0)]]
  //   });
  // }

  // onSubmit() {
  //   if (this.productForm.invalid) return;
  //   this.isSubmitting = true;
  //   // Implémentez la logique d'envoi ici
  // }

  // onFileDrop(event: DragEvent) {
  //   event.preventDefault();
  //   const files = event.dataTransfer?.files;
  //   if (files) this.handleFiles(files);
  // }

  // onDragOver(event: DragEvent) {
  //   event.preventDefault();
  // }

  // onFileSelected(event: Event) {
  //   const input = event.target as HTMLInputElement;
  //   if (input.files) this.handleFiles(input.files);
  // }

  // private handleFiles(files: FileList) {
  //   for (let i = 0; i < files.length; i++) {
  //     const file = files[i];
  //     const reader = new FileReader();
  //     reader.onload = () => {
  //       this.imagePreviews.push({
  //         url: reader.result as string,
  //         file: file
  //       });
  //     };
  //     reader.readAsDataURL(file);
  //   }
  // }

  // removeImage(index: number) {
  //   this.imagePreviews.splice(index, 1);
  // }
}