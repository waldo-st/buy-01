package com.ecommerce.userservice.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Events Kafka pour la suppression d'utilisateur et cleanup des données associées
 */
public class UserDeletionEvents {

    /**
     * Event envoyé par User Service quand un utilisateur est supprimé
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserDeletedEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private String userName;
        private String userRole;           // SELLER, CLIENT
        private String reason;             // "account_deletion", "admin_action"
        private LocalDateTime timestamp;

        public static UserDeletedEvent create(String userId, String userEmail, String userName,
                                              String userRole, String reason) {
            return UserDeletedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .userName(userName)
                    .userRole(userRole)
                    .reason(reason)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event de confirmation que tous les produits ont été supprimés
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserProductsCleanedEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private int deletedProducts;
        private int deletedImages;
        private LocalDateTime timestamp;

        public static UserProductsCleanedEvent create(String userId, String userEmail,
                                                      int deletedProducts, int deletedImages) {
            return UserProductsCleanedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .deletedProducts(deletedProducts)
                    .deletedImages(deletedImages)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event d'échec de nettoyage des produits
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UserProductsCleanupFailedEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private String errorCode;
        private String errorMessage;
        private LocalDateTime timestamp;

        public static UserProductsCleanupFailedEvent create(String userId, String userEmail,
                                                            String errorCode, String errorMessage) {
            return UserProductsCleanupFailedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .errorCode(errorCode)
                    .errorMessage(errorMessage)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    // Constants pour les topics Kafka
    public static final String USER_DELETED_TOPIC = "user-deleted";
    public static final String USER_PRODUCTS_CLEANED_TOPIC = "user-products-cleaned";
    public static final String USER_PRODUCTS_CLEANUP_FAILED_TOPIC = "user-products-cleanup-failed";
}