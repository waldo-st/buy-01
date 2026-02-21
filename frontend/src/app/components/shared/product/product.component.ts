import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Product } from 'src/app/models/product.model';
import { CurrencyPipe } from 'src/app/pipes/currency/currency.pipe';

@Component({
  selector: 'app-product',
  standalone: true,
  imports: [CommonModule, CurrencyPipe],
  templateUrl: './product.component.html',
  styleUrl: './product.component.scss'
})
export class ProductComponent {
  @Input() product!: Product;
  @Input() animationDelay: number = 0;
  @Output() viewDetails = new EventEmitter<void>();

  isImageLoaded = false;

  onImageLoad() {
    this.isImageLoaded = true;
  }

  getStockClass(): string {
    if (this.product.quantity > 10) return 'stock-ok';
    if (this.product.quantity > 0) return 'stock-low';
    return 'stock-out';
  }

  getStockStatus(): string {
    if (this.product.quantity > 10) return 'En stock';
    if (this.product.quantity > 0) return 'Stock limité';
    return 'Rupture';
  }
}
