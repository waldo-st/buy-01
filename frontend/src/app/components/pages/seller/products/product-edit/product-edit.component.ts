import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router, RouterModule, ActivatedRoute } from '@angular/router';
import { catchError } from 'rxjs/operators';
import { of } from 'rxjs';
import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { SellerService } from 'src/app/services/seller/seller.service';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { ProductService } from 'src/app/services/product/product.service';
import { ImagePreview } from 'src/app/models/media.model';



@Component({
  selector: 'app-product-edit',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    RouterModule,
    HeaderComponent
  ],
  templateUrl: './product-edit.component.html',
  styleUrls: ['./product-edit.component.scss']
})
export class ProductEditComponent implements OnInit, OnDestroy {

  productForm!: FormGroup;
  imagePreviews: ImagePreview[] = [];
  filenames: string[] = [];
  idMediaProducts: string[] = [];
  isSubmitting = false;
  isDragOver = false;
  productId: string = '';
  private initialProduct!: any;

  // Limites
  readonly MAX_IMAGES = 5;
  readonly MAX_FILE_SIZE = 2 * 1024 * 1024;
  readonly ACCEPTED_FORMATS = ['image/jpeg', 'image/png', 'image/webp', 'image/jpg'];

  constructor(
    private fb: FormBuilder,
    private router: Router,
    private sellerService: SellerService,
    private alertService: AlertesService,
    private productService: ProductService,
    private route: ActivatedRoute,
  ) { }

  ngOnInit(): void {
    this.initForm()
    this.route.params.subscribe((params: any) => {
      this.productId = params['id'];
      this.loadDetailProduct(this.productId);
    })
  }

  // Initialisation du formulaire
  private initForm(): void {
    this.productForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(3)]],
      description: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(500)]],
      price: [null, [Validators.required, Validators.min(0.01)]],
      quantity: [null, [Validators.required, Validators.min(0)]],
    });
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
          isExisting: false,
          url: e.target?.result as string
        });
      };
      reader.readAsDataURL(file);
    });
  }
  private loadDetailProduct(id: string): void {
    this.productService.getProductById(id).pipe(
      catchError((err: any) => {
        this.alertService.error('Erreur recupération détail produit');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        if (response.imageUrls && response.imageUrls.length > 0) {
          this.filenames = response.imageUrls.map((url: string) => url.split('/').pop());
          this.imagePreviews = response.imageUrls.map((url: string) => ({
            url: url,
            isExisting: true,
            file: null
          }));
        }
        const product = {
          name: response.name,
          description: response.description,
          price: response.price,
          quantity: response.quantity
        }

        this.initialProduct = { ...product };

        this.productForm.patchValue({
          name: response.name,
          description: response.description,
          price: response.price,
          quantity: response.quantity
        });

        this.filenames.forEach((name: string) => {
          this.getProductImage(name);
        });
      }
    })
  }

  private getProductImage(filename: any): void {
    this.productService.getProductImage(filename).pipe(
      catchError((err: any) => {
        this.alertService.error('Erreur recupération image produit');
        return of(null);
      })
    ).subscribe((response: any) => {
      const file = new File([response], filename, { type: response.type });
      this.imagePreviews.forEach((img) => {
        if (filename == img.url.split('/').pop()) {
          img.file = file
        }
      })
    })
  }
  // Supprime une image
  removeImage(index: number): void {
    if (confirm('Êtes-vous sûr de vouloir supprimer cette image ?')) {
      this.imagePreviews.splice(index, 1);
    }
  }

  getModifiedFields(): Partial<any> {
    const current = this.productForm.value;
    const modified: Partial<any> = {};

    Object.keys(current).forEach((key) => {
      const currentValue = current[key];
      const initialValue = this.initialProduct[key];

      if (typeof currentValue === 'string' && typeof initialValue === 'string') {
        const curr = currentValue.trim();
        const init = initialValue.trim();

        if (curr !== '' && curr.toLowerCase() !== init.toLowerCase()) {
          modified[key] = curr;
        }
      } else if (typeof currentValue === 'number' && currentValue !== initialValue) {
        modified[key] = currentValue;
      } else if (currentValue !== initialValue && currentValue != null) {
        modified[key] = currentValue;
      }
    });

    return modified;
  }

  // Soumet le formulaire
  onSubmit(): void {
    if (this.productForm.invalid) {
      this.markFormGroupTouched(this.productForm);
      this.alertService.warning('Veuillez remplir tous les champs obligatoires.');
      return;
    }

    if (this.imagePreviews.length === 0) {
      this.alertService.warning('Veuillez ajouter au moins une image.');
      return;
    }
    const modifiedFields = this.getModifiedFields();
    const hasModifications = Object.keys(modifiedFields).length > 0 || this.imagePreviews.some((img => !img.isExisting));
    console.log(this.imagePreviews)
    this.isSubmitting = true;
    if (hasModifications) {


      // Prépare les données
      const formData = new FormData();
      Object.keys(this.productForm.value).forEach(key => {
        formData.append(key, this.productForm.value[key]);
      });

      // Ajoute les fichiers dans le même champ 'images'
      this.imagePreviews.forEach(preview => {
        formData.append('newImages', preview.file);
      });
      this.sellerService.updateProduct(formData, this.productId).pipe(
        catchError((err: any) => {
          this.alertService.error('Erreur update de produit');
          return of(null);
        })
      ).subscribe((response: any) => {
        if (response) {
          this.alertService.info('Product update with success');
          this.isSubmitting = false;
          this.router.navigate(['/seller/products']);
        }
      })
    } else {
      this.isSubmitting = false;
      this.alertService.info('Aucun changement détecté.');
    }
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

}