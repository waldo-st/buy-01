import { Component, OnInit, ElementRef, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { catchError } from 'rxjs/operators';
import { of } from 'rxjs';

import { HeaderComponent } from 'src/app/components/shared/header/header.component';
import { ProductComponent } from 'src/app/components/shared/product/product.component';
import { ProductService } from 'src/app/services/product/product.service';
import { AlertesService } from 'src/app/services/alertes/alertes.service';
import { LoadingComponent } from 'src/app/components/shared/loading/loading.component';
import { CurrencyPipe } from 'src/app/pipes/currency/currency.pipe';

@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [
    CommonModule,
    HeaderComponent,
    ProductComponent,
    LoadingComponent,
    CurrencyPipe
  ],
  templateUrl: './product-detail.component.html',
  styleUrl: './product-detail.component.scss'
})
export class ProductDetailComponent implements OnInit {

  isLoading: boolean = false;
  product: any;
  currentImageIndex: number = 0
  sellerInfo: any;
  currentImageUrl: string = ''
  sellerProducts: any;
  btnDisabled: boolean = false;

  @ViewChild('sellerProductsSection') sellerProductsSection!: ElementRef;

  constructor(
    private route: ActivatedRoute,
    private productService: ProductService,
    private alertService: AlertesService,
    private router: Router
  ) { }

  ngOnInit(): void {
    this.route.params.subscribe((params: any) => {
      const productId: string = params['id'];
      this.loadDetailProduct(productId);
    })
  }

  selectImage(i: number) {
    this.currentImageIndex = i
    this.currentImageUrl = this.product.imageUrls[this.currentImageIndex]
  }

  getStockStatus(): string {
    if (this.product.inStock) {
      if (this.product.quantity > 10) return 'in-stock';
      return 'low-stock';
    }
    return 'out-of-stock';
  }

  viewSellerProducts() {
    this.productService.getProductsBySeller(this.product.userId).pipe(
      catchError((err: any) => {
        this.isLoading = false;
        this.alertService.error('Erreur recuperation produits d\'un vendeur');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.btnDisabled = true;
        this.sellerProducts = response.products;
        this.sellerInfo = response.seller;

        this.scrollToSellerProducts();
      }
    })
  }

  onViewProduct(product: any) {
    this.router.navigate(['/products', product.id]);
  }

  loadDetailProduct(id: string) {
    this.isLoading = true;
    this.productService.getProductById(id).pipe(
      catchError((err: any) => {
        this.isLoading = false;
        this.alertService.error('Erreur recuperation detail produit');
        return of(null);
      })
    ).subscribe((response: any) => {
      if (response) {
        this.isLoading = false;
        this.product = response;
        this.currentImageUrl = this.product.primaryImageUrl
        this.scrollToTop();
      }
    })
  }

  // Retour en haut
  scrollToTop(): void {
    window.scrollTo({
      top: 0,
      behavior: 'smooth'
    });
  }

  scrollToSellerProducts() {
    setTimeout(() => {
      if (this.sellerProductsSection) {
        this.sellerProductsSection.nativeElement.scrollIntoView({
          behavior: 'smooth',
          block: 'start'
        });
      }
    }, 0)
  }
}
