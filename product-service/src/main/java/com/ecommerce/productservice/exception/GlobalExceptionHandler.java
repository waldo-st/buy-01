package com.ecommerce.productservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.Map;

/**
 * Gestionnaire global des exceptions pour Product Service
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Gère les erreurs de taille de fichier dépassée
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        System.err.println("❌ File size exceeded: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Fichier trop volumineux",
                        "message", "La taille maximale autorisée est de 2MB par fichier",
                        "maxSize", "2MB",
                        "errorType", "FILE_TOO_LARGE"
                ));
    }

    /**
     * Gère les erreurs multipart générales
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<?> handleMultipartException(MultipartException e) {
        System.err.println("❌ Multipart error: " + e.getMessage());

        // Vérifier si c'est un problème de taille
        if (e.getMessage() != null &&
                (e.getMessage().contains("SizeLimitExceededException") ||
                        e.getMessage().contains("maximum allowed size"))) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of(
                            "error", "Fichier trop volumineux",
                            "message", "La taille maximale autorisée est de 2MB par fichier ou 10MB au total",
                            "maxFileSize", "2MB",
                            "maxRequestSize", "10MB",
                            "errorType", "FILE_SIZE_EXCEEDED"
                    ));
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Erreur lors du traitement du fichier",
                        "message", "Le fichier n'a pas pu être traité correctement",
                        "errorType", "MULTIPART_ERROR"
                ));
    }

    /**
     * Gère les erreurs de produit non trouvé
     */
    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<?> handleProductNotFound(ProductNotFoundException e) {
        System.err.println("❌ Product not found: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "error", "Produit non trouvé",
                        "message", e.getMessage(),
                        "errorType", "PRODUCT_NOT_FOUND"
                ));
    }

    /**
     * Gère les erreurs d'accès non autorisé
     */
    @ExceptionHandler(UnauthorizedProductAccessException.class)
    public ResponseEntity<?> handleUnauthorizedAccess(UnauthorizedProductAccessException e) {
        System.err.println("❌ Unauthorized access: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of(
                        "error", "Accès non autorisé",
                        "message", "Vous ne pouvez modifier que vos propres produits",
                        "errorType", "UNAUTHORIZED_ACCESS"
                ));
    }

    /**
     * Gère les erreurs de validation
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleIllegalArgument(IllegalArgumentException e) {
        System.err.println("❌ Validation error: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Données invalides",
                        "message", e.getMessage(),
                        "errorType", "VALIDATION_ERROR"
                ));
    }

    /**
     * Gère toutes les autres erreurs
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleGenericException(Exception e) {
        System.err.println("❌ Unexpected error: " + e.getClass().getSimpleName() + " - " + e.getMessage());

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "error", "Erreur interne du serveur",
                        "message", "Une erreur inattendue s'est produite",
                        "errorType", "INTERNAL_ERROR"
                ));
    }
}