package com.ecommerce.productservice.repository;

import com.ecommerce.productservice.model.Product;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository pour l'entité Product
 */
@Repository
public interface ProductRepository extends MongoRepository<Product, String> {
    
    /**
     * Recherche tous les produits d'un vendeur spécifique
     * @param userId L'ID du vendeur
     * @return Liste des produits de ce vendeur
     */
    List<Product> findByUserId(String userId);
    
    /**
     * Recherche des produits par nom (insensible à la casse)
     * @param name Le nom à rechercher
     * @return Liste des produits dont le nom contient la chaîne
     */
    @Query("{'name': {$regex: ?0, $options: 'i'}}")
    List<Product> findByNameContainingIgnoreCase(String name);
    
    /**
     * Recherche des produits dans une fourchette de prix
     * @param minPrice Prix minimum
     * @param maxPrice Prix maximum
     * @return Liste des produits dans cette fourchette
     */
    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);
    
    /**
     * Recherche des produits en stock (quantité > 0)
     * @return Liste des produits disponibles
     */
    List<Product> findByQuantityGreaterThan(Integer quantity);
    
    /**
     * Recherche des produits avec pagination (pour l'affichage par pages)
     * @param pageable Configuration de pagination
     * @return Page de produits
     */
    Page<Product> findAll(Pageable pageable);
    
    /**
     * Recherche des produits d'un vendeur avec pagination
     * @param userId L'ID du vendeur
     * @param pageable Configuration de pagination
     * @return Page de produits de ce vendeur
     */
    Page<Product> findByUserId(String userId, Pageable pageable);
    
    /**
     * Compte le nombre de produits d'un vendeur
     * @param userId L'ID du vendeur
     * @return Le nombre de produits de ce vendeur
     */
    long countByUserId(String userId);
}