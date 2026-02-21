import { Component, OnInit, OnDestroy, HostListener } from '@angular/core';
import { catchError } from 'rxjs/operators';
import { CommonModule } from '@angular/common';
import { RouterModule, Router } from '@angular/router';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { Subject, debounceTime, distinctUntilChanged, of } from 'rxjs';
import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { ProductComponent } from 'src/app/components/shared/product/product.component';
import { LoadingComponent } from 'src/app/components/shared/loading/loading.component';
import { ProductService } from 'src/app/services/product/product.service';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { Product } from 'src/app/models/product.model';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [HeaderComponent, ProductComponent, ReactiveFormsModule, RouterModule, CommonModule, FormsModule, LoadingComponent],
  templateUrl: './product-list.component.html',
  styleUrl: './product-list.component.scss'
})
export class ProductListComponent implements OnInit, OnDestroy {

  // État
  searchTerm: string = '';
  allProducts: Product[] = [];
  filteredProducts: Product[] = [];
  displayedProducts: Product[] = [];
  load: boolean = false;

  // Pagination virtuelle
  private itemsPerPage = 6;
  private currentPage = 1;
  private totalPages = 1;

  // Loading states
  isLoading = false;
  isLoadingMore = false;

  // Scroll state
  showScrollTop = false;

  // Search debounce
  private searchSubject = new Subject<string>();
  private destroy$ = new Subject<void>();

  constructor(
    private productService: ProductService,
    private alertService: AlertesService,
    private router: Router
  ) {
    this.getAllProducts();
  }

  ngOnInit(): void {

    // Setup search avec debounce
    this.searchSubject.pipe(
      debounceTime(300),
      distinctUntilChanged()
    ).subscribe((term: any) => {
      this.performSearch(term);
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  getAllProducts() {
    this.isLoading = true;

    this.productService.getAllProducts().pipe(
      catchError((err: any) => {
        this.isLoadingMore = false;
        this.isLoading = false;
        this.alertService.error('Erreur recuperation des produits');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.allProducts = response.content;
        // Initialisation
        this.filteredProducts = [...this.allProducts];
        this.loadInitialProducts();
      }
    })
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

  // Charge plus de produits (lazy loading)
  private loadMoreProducts(): void {
    if (this.isLoadingMore || this.currentPage >= this.totalPages) {
      return;
    }

    this.isLoadingMore = true;

    // Simule un délai de chargement
    setTimeout(() => {
      this.currentPage++;
      this.updateDisplayedProducts();
      this.isLoadingMore = false;
    }, 300);
  }

  // Recherche
  onSearch(): void {
    this.searchSubject.next(this.searchTerm);
  }

  private performSearch(term: string): void {
    const searchTerm = term.toLowerCase().trim();

    if (!searchTerm) {
      this.filteredProducts = [...this.allProducts];
    } else {
      this.filteredProducts = this.allProducts.filter(p =>
        p.name.toLowerCase().includes(searchTerm)
      );
    }

    // Reset pagination
    this.currentPage = 1;
    this.updateDisplayedProducts();
  }

  @HostListener('window:scroll', ['$event'])
  onScroll(): void {
    // Afficher le bouton "retour en haut"
    this.showScrollTop = window.pageYOffset > 300;

    // Lazy loading au scroll
    const scrollPosition = window.pageYOffset + window.innerHeight;
    const pageHeight = document.documentElement.scrollHeight;

    // Charge plus de produits à 80% du scroll
    if (scrollPosition > pageHeight * 0.8) {
      this.loadMoreProducts();
    }
  }

  // Retour en haut
  scrollToTop(): void {
    window.scrollTo({
      top: 0,
      behavior: 'smooth'
    });
  }

  // Voir détails produit
  onViewDetails(product: Product): void {
    this.router.navigate(['/products', product.id]);
  }

  // Utilitaire pour l'animation en cascade
  getAnimationDelay(index: number): number {
    return (index % this.itemsPerPage) * 0.05;
  }

  // Getter pour savoir s'il y a plus de produits à charger
  get hasMoreProducts(): boolean {
    return this.currentPage < this.totalPages;
  }

  // Getter pour le nombre de résultats
  get resultsCount(): number {
    return this.filteredProducts.length;
  }

}
