import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, of, delay } from 'rxjs';
import { environment } from 'src/environments/environment';

@Injectable({
  providedIn: 'root'
})
export class ProductService {

  private apiUrl: string = '';
  constructor(private http: HttpClient, private router: Router) {
    this.apiUrl = environment.apiUrl;
  }

  getAllProducts(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}products`);
  }

  getProductById(id: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}products/${id}`);
  }

  getProductsBySeller(sellerId: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}products/seller/${sellerId}`);
  }
  getProductImage(filename: string): Observable<Blob> {
    return this.http.get(`${this.apiUrl}media/produits/${filename}`, {
      responseType: 'blob' // ← Important !
    });
  }
}
