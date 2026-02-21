import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { SellerService } from 'src/app/services/seller/seller.service';
import { Subject, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { LoadingComponent } from 'src/app/components/shared/loading/loading.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [HeaderComponent, CommonModule, LoadingComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit, OnDestroy {

  isLoading: boolean = false;
  allProducts: any[] = [];
  totalProducts: number = 0;
  totalImages: number = 0;
  productsInStock: number = 0;
  productsOutOfStock: number = 0;

  private destroy$ = new Subject<void>();

  constructor(
    private router: Router,
    private sellerService: SellerService,
    private alertService: AlertesService
  ) { }

  ngOnInit(): void {
    this.loadAllProductsSeller();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    // Réactive le scroll si le modal est ouvert
    document.body.style.overflow = 'auto';
  }
  loadAllProductsSeller() {
    this.isLoading = true;
    this.sellerService.getAllProductsSeller().pipe(
      catchError((err: any) => {
        this.isLoading = false;
        this.alertService.error('Erreur recuperation produits');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.isLoading = false;
        this.allProducts = response.products;
        this.totalProducts = response?.statistics.totalProducts;
        this.totalImages = response?.statistics.totalImages;
        this.productsInStock = response?.statistics.productsInStock;
        this.productsOutOfStock = response?.statistics.productsOutOfStock
        this.sellerService.setAllSelfProducts(this.allProducts);
        console.log(this.allProducts);
      }
    })
  }

  showListsProducts() {
    this.router.navigate(['seller/products']);
  }

  navigateToCreateProduct() {
    this.router.navigate(['seller/products/create']);
  }
  exportData() { }

}
