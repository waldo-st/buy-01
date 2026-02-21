import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, of, delay } from 'rxjs';
import { environment } from 'src/environments/environment';

@Injectable({
  providedIn: 'root'
})
export class SellerService {

  private apiUrl: string = '';
  private allSelfProducts: any[] = [];

  getAllSelfProducts(): any[] {
    return this.allSelfProducts;
  }

  setAllSelfProducts(products: any[]) {
    this.allSelfProducts = products;
  }

  constructor(private http: HttpClient, private router: Router) {
    this.apiUrl = environment.apiUrl;
  }


  getAllProductsSeller(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}products/seller`);
  }

  createProduct(param: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}products`, param);
  }

  updateProduct(param: any, id: string): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}products/${id}`, param);
  }

  deleteProduct(id: string): Observable<any> {
    return this.http.delete<any>(`${this.apiUrl}products/${id}`);
  }

}
