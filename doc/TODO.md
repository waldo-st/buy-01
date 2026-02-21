# Plan de Projet E-commerce avec Microservices Spring Boot et Angular

## 1. Configuration de l'Architecture Microservices

- [✅] Configurer le projet Spring Boot pour chaque microservice :
  - [✅] User Microservice
  - [✅] Product Microservice
  - [✅] Media Microservice
- [✅] Mettre en place Eureka Server pour la découverte de services
- [✅] Configurer Kafka pour la communication inter-services
- [✅] Configurer un API Gateway (Spring Cloud Gateway) pour router les requêtes

## 2. Conception et Mise en Place de la Base de Données

- [✅] Concevoir le schéma de base de données pour chaque microservice
- [✅] Configurer MongoDB pour chaque microservice
- [✅] Créer les modèles de données (entités) pour :
- [✅] Utilisateurs (clients et SELLER)
- [✅] Produits
- [✅] Médias

## 3. Développement des API

### 3.1 User Microservice

- [✅] Implémenter l'inscription des utilisateurs (clients et SELLER)
- [✅] Développer la fonctionnalité d'authentification
- [✅] Créer les endpoints pour la gestion de profil
- [✅] Ajouter la fonctionnalité d'upload d'avatar pour les vendeurs

### 3.2 Product Microservice

- [✅] Développer les opérations CRUD pour les produits
- [✅] Implémenter la logique pour associer les produits aux vendeurs
- [✅] Créer les endpoints pour lister les produits
- [✅] Ajouter la gestion des images de produits (lien avec Media Microservice)

### 3.3 Media Microservice

- [✅] Créer les endpoints pour l'upload de médias
- [✅] Implémenter la validation de taille (limite de 2MB)
- [✅] Ajouter la vérification du type de fichier (images uniquement)
- [✅] Développer la gestion du stockage des fichiers

## 4. Sécurité et Authentification

- [✅] Configurer Spring Security avec JWT
- [✅] Implémenter l'authentification basée sur les rôles (client/SELLER)
- [✅] Mettre en place la protection des routes sensibles
- [✅] Implémenter le hachage des mots de passe

## 5. Sécurité Avancée

- [✅] Configurer HTTPS avec Let's Encrypt
- [✅] Mettre en place la protection contre les attaques CSRF
- [✅] Implémenter la limitation de débit (rate limiting)
- [✅] Configurer les en-têtes de sécurité HTTP

## 6. Tests
- [✅] Écrire des tests unitaires pour chaque microservice


## 7. Développement Frontend avec Angular

- [✅]Configurer le projet Angular
- [ ]Créer les composants pour :
  - [✅] Inscription et Connexion
  - [✅] Dashboard Vendeur
  - [✅] Liste des Produits
  - [✅] Gestion des Médias
- [✅] Implémenter les services Angular pour communiquer avec les API
- [✅] Développer les formulaires avec validation
- [✅] Créer les guards pour la protection des routes côté client
- [✅] Implémenter la gestion des erreurs côté frontend
- [ ✅] Créer des messages d'erreur personnalisés pour les cas spécifiques

## 8. Documentation

- [✅] Générer la documentation API avec Swagger
- [ ] Créer un README détaillé pour le projet
