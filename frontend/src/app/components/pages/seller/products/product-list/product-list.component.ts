import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { TitleCasePipe } from '@angular/common';
import { catchError } from 'rxjs/operators';
import { of, Subject } from 'rxjs';
import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { SellerService } from 'src/app/services/seller/seller.service';
import { faEdit, faTrash, faEye, faPlus, faChevronLeft, faChevronRight } from '@fortawesome/free-solid-svg-icons';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { LoadingComponent } from 'src/app/components/shared/loading/loading.component';
import { Product } from 'src/app/models/product.model';
import { CurrencyPipe } from 'src/app/pipes/currency/currency.pipe';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    FontAwesomeModule,
    TitleCasePipe,
    CurrencyPipe,
    HeaderComponent,
    LoadingComponent
  ],
  templateUrl: './product-list.component.html',
  styleUrls: ['./product-list.component.scss']
})
export class SellerProductListComponent implements OnInit, OnDestroy {

  faEdit = faEdit;
  faTrash = faTrash;
  faEye = faEye;
  faPlus = faPlus;
  faChevronLeft = faChevronLeft;
  faChevronRight = faChevronRight
  isLoading: boolean = false;

  // Propriétés pour la pagination
  currentPage = 1;
  totalPages = 1;
  private itemsPerPage = 5;

  // Propriétés pour le filtrage
  searchQuery = '';
  statusFilter = 'all';

  // Données mockées (à remplacer par un appel API)
  products: Product[] = [];
  filteredProducts: Product[] = [];
  displayedProducts: Product[] = [];
  totalImages: any;
  // Search debounce
  private searchSubject = new Subject<string>();
  private destroy$ = new Subject<void>();

  constructor(
    private sellerService: SellerService,
    private alertService: AlertesService
  ) { }

  ngOnInit(): void {
    this.searchSubject.subscribe((term: any) => {
      this.performSearch(term);
    });
    this.loadAllProductsSeller()
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  loadAllProductsSeller() {
    this.isLoading = true;
    this.sellerService.getAllProductsSeller().pipe(
      catchError((err: any) => {
        this.alertService.error('Erreur recupération produits');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.isLoading = false;
        this.products = response.products;
        console.log(response.products)
        this.filteredProducts = [...this.products];
        this.loadInitialProducts();
      }
    })
  }

  stockStatus(product: any): string {
    if (product.inStock) {
      if (product.quantity > 10) return 'in-stock';
      return 'low-stock';
    }
    return 'out-of-stock';
  }


  // Recherche
  onSearch(): void {
    this.searchSubject.next(this.searchQuery);
  }

  private performSearch(term: string): void {
    const searchTerm = term.toLowerCase().trim();

    if (!searchTerm) {
      this.filteredProducts = [...this.products];
    } else {
      this.filteredProducts = this.products.filter(p =>
        p.name.toLowerCase().includes(searchTerm)
      );
    }

    // Reset pagination
    this.currentPage = 1;
    this.updateDisplayedProducts();
  }

  // Charge les premiers produits
  private loadInitialProducts(): void {
    this.currentPage = 1;
    this.updateDisplayedProducts();
    this.isLoading = false;
  }

  // Met à jour les produits affichés
  private updateDisplayedProducts(): void {
    const startIndex = 0;
    const endIndex = this.currentPage * this.itemsPerPage;
    this.displayedProducts = this.filteredProducts.slice(startIndex, endIndex);
    this.totalPages = Math.ceil(this.filteredProducts.length / this.itemsPerPage);
  }

  // Méthodes de pagination
  prevPage() {
    if (this.currentPage > 1) {
      this.currentPage--;
      this.updateDisplayedProducts();
    }
  }

  nextPage() {
    if (this.currentPage < this.totalPages) {
      this.currentPage++;
      this.updateDisplayedProducts();
    }
  }

  // Méthode pour supprimer un produit
  deleteProduct(productId: any) {
    this.sellerService.deleteProduct(productId).pipe(
      catchError((err: any) => {
        this.alertService.error('Erreur recupération produits');
        return of(null);
      })
    ).subscribe((response: any) => {
      this.alertService.info(response.message);
      this.displayedProducts = this.displayedProducts.filter((product: any) => product.id !== productId);
    })
  }
}