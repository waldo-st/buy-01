package com.ecommerce.productservice.exception;

/**
 * Exception levée quand un utilisateur tente d'accéder à un produit qu'il ne possède pas
 */
public class UnauthorizedProductAccessException extends RuntimeException {
    public UnauthorizedProductAccessException(String message) {
        super(message);
    }

    public UnauthorizedProductAccessException(String productId, String userId, String ownerId) {
        super("Accès non autorisé au produit " + productId +
                ". Utilisateur: " + userId + ", Propriétaire: " + ownerId);
    }
}
