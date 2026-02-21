package com.ecommerce.userservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.Map;

/**
 * Gestionnaire global des exceptions pour User Service
 */
@RestControllerAdvice
public class UserGlobalExceptionHandler {

    /**
     * Gère les erreurs de taille d'avatar dépassée
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<?> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        System.err.println("❌ Avatar size exceeded: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Avatar trop volumineux",
                        "message", "La taille maximale autorisée pour l'avatar est de 2MB",
                        "maxSize", "2MB",
                        "errorType", "AVATAR_TOO_LARGE",
                        "service", "User Service"
                ));
    }

    /**
     * Gère les erreurs multipart générales
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<?> handleMultipartException(MultipartException e) {
        System.err.println("❌ Avatar multipart error: " + e.getMessage());

        if (e.getMessage() != null &&
                (e.getMessage().contains("SizeLimitExceededException") ||
                        e.getMessage().contains("maximum allowed size"))) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of(
                            "error", "Avatar trop volumineux",
                            "message", "La taille maximale autorisée pour l'avatar est de 2MB",
                            "maxSize", "2MB",
                            "errorType", "AVATAR_SIZE_EXCEEDED",
                            "service", "User Service"
                    ));
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Erreur lors du traitement de l'avatar",
                        "message", "Le fichier avatar n'a pas pu être traité correctement",
                        "errorType", "AVATAR_PROCESSING_ERROR",
                        "service", "User Service"
                ));
    }

    /**
     * Gère les erreurs d'utilisateur non trouvé
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<?> handleRuntimeException(RuntimeException e) {
        System.err.println("❌ User service error: " + e.getMessage());

        // Détection d'erreurs spécifiques
        String message = e.getMessage().toLowerCase();

        if (message.contains("user not found") || message.contains("utilisateur non trouvé")) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                            "error", "Utilisateur non trouvé",
                            "message", e.getMessage(),
                            "errorType", "USER_NOT_FOUND",
                            "service", "User Service"
                    ));
        }

        if (message.contains("email") && message.contains("exist")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "error", "Email déjà utilisé",
                            "message", e.getMessage(),
                            "errorType", "EMAIL_ALREADY_EXISTS",
                            "service", "User Service"
                    ));
        }

        if (message.contains("unauthorized") || message.contains("non autorisé")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error", "Accès non autorisé",
                            "message", e.getMessage(),
                            "errorType", "UNAUTHORIZED_ACCESS",
                            "service", "User Service"
                    ));
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Erreur de validation",
                        "message", e.getMessage(),
                        "errorType", "VALIDATION_ERROR",
                        "service", "User Service"
                ));
    }

    /**
     * Gère les erreurs de validation
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> handleIllegalArgument(IllegalArgumentException e) {
        System.err.println("❌ User validation error: " + e.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                        "error", "Données invalides",
                        "message", e.getMessage(),
                        "errorType", "VALIDATION_ERROR",
                        "service", "User Service"
                ));
    }

    /**
     * Gère toutes les autres erreurs
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleGenericException(Exception e) {
        System.err.println("❌ Unexpected user service error: " + e.getClass().getSimpleName() + " - " + e.getMessage());

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "error", "Erreur interne du service utilisateur",
                        "message", "Une erreur inattendue s'est produite",
                        "errorType", "INTERNAL_ERROR",
                        "service", "User Service"
                ));
    }
}