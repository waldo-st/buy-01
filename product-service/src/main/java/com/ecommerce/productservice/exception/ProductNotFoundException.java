package com.ecommerce.productservice.exception;

/**
 * Exception levée quand un produit n'est pas trouvé
 */
public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(String message) {
        super(message);
    }

    public ProductNotFoundException(String productId, String userId) {
        super("Produit non trouvé avec ID: " + productId + " pour l'utilisateur: " + userId);
    }
}