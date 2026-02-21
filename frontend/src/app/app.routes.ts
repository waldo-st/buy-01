import { Routes } from '@angular/router';

// Guards
import { authGuard } from './guards/auth.guard';
import { roleGuard } from './guards/role.guard';
import { redirectGuard } from './guards/redirect.guard';


export const appRoutes: Routes = [
  // Public routes
  {
    path: '',
    loadComponent: () => import('./components/pages/home/home.component')
      .then(m => m.HomeComponent),
    title: 'Accueil'
  },
  {
    path: 'register',
    loadComponent: () => import('./components/pages/auth/register/register.component')
      .then(m => m.RegisterComponent),
    canActivate: [redirectGuard],
    title: 'Inscription'
  },
  {
    path: 'login',
    loadComponent: () => import('./components/pages/auth/login/login.component')
      .then(m => m.LoginComponent),
    canActivate: [redirectGuard],
    title: 'Connexion'
  },
  {
    path: 'products',
    loadComponent: () => import('./components/pages/client/product-list/product-list.component')
      .then(m => m.ProductListComponent),
    title: 'Boutique'
  },
  {
    path: 'products/:id',
    loadComponent: () => import('./components/pages/client/product-detail/product-detail.component')
      .then(m => m.ProductDetailComponent),
    title: 'Detail product'
  },

  // Authenticated user routes
  {
    path: 'profile',
    loadComponent: () => import('./components/pages/profile/profile.component')
      .then(m => m.ProfileComponent),
    canActivate: [authGuard],
    title: 'Mon profil'
  },

  // Seller routes
  {
    path: 'seller',
    canActivate: [authGuard, roleGuard],
    children: [
      {
        path: 'dashboard',
        loadComponent: () => import('./components/pages/seller/dashboard/dashboard.component')
          .then(m => m.DashboardComponent),
        title: 'Tableau de bord'
      },
      {
        path: 'products',
        loadComponent: () => import('./components/pages/seller/products/product-list/product-list.component')
          .then(m => m.SellerProductListComponent),
        title: 'Mes produits'
      },
      {
        path: 'products/create',
        loadComponent: () => import('./components/pages/seller/products/product-create/product-create.component')
          .then(m => m.ProductCreateComponent),
        title: 'Nouveau produit'
      },
      {
        path: 'products/edit/:id',
        loadComponent: () => import('./components/pages/seller/products/product-edit/product-edit.component')
          .then(m => m.ProductEditComponent),
        title: 'Modifier produit'
      },
      {
        path: 'products/detail/:id',
        loadComponent: () => import('./components/pages/seller/products/product-detail/product-detail.component')
          .then(m => m.ProductDetailComponent),
        title: 'Détails produit'
      },
      {
        path: 'media',
        loadComponent: () => import('./components/pages/seller/media/media.component')
          .then(m => m.MediaComponent),
        title: 'Médias'
      }
    ]
  },

  // Error routes
  {
    path: 'error',
    loadComponent: () => import('./components/pages/error-page/error-page.component')
      .then(m => m.ErrorPageComponent),
    title: 'Erreur'
  },

  // Redirects
  { path: '**', redirectTo: 'error' }
];