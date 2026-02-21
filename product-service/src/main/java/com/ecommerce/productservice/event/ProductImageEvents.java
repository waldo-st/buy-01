package com.ecommerce.productservice.event;

import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Events Kafka pour la communication entre Product Service et Media Service
 * concernant le traitement des images produits
 */
public class ProductImageEvents {

    /**
     * Event envoyé par Product Service vers Media Service
     * pour demander le traitement d'images produits
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProcessProductImagesEvent {
        private String eventId;           // ID unique event
        private String tempProductId;     // ID temporaire du produit
        private String productId;         // ID réel du produit en base
        private String userId;            // ID du vendeur
        private String userEmail;         // Email pour tracking
        private List<ImageData> tempFilePaths;   // Liste des images à traiter
        private LocalDateTime timestamp;  // Timestamp event

        public static ProcessProductImagesEvent create(String tempProductId, String productId,
                                                       String userId, String userEmail,
                                                       List<ImageData> images) {
            return ProcessProductImagesEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempProductId(tempProductId)
                    .productId(productId)
                    .userId(userId)
                    .userEmail(userEmail)
                    .tempFilePaths(images)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Données d'une image individuelle
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ImageData {
        private String originalFilename;
        private String contentType;
        private Long fileSize;
        private String tempFilePath;
    }

    /**
     * Event de succès renvoyé par Media Service
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductImagesProcessedEvent {
        private String eventId;
        private String tempProductId;
        private String productId;
        private String userEmail;
        private List<ProcessedImage> processedImages;
        private LocalDateTime timestamp;

        public static ProductImagesProcessedEvent create(String tempProductId, String productId,
                                                         String userEmail, List<ProcessedImage> images) {
            return ProductImagesProcessedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempProductId(tempProductId)
                    .productId(productId)
                    .userEmail(userEmail)
                    .processedImages(images)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event d'échec renvoyé par Media Service
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductImagesFailedEvent {
        private String eventId;
        private String tempProductId;
        private String productId;
        private String userEmail;
        private String errorCode;
        private String errorMessage;
        private LocalDateTime timestamp;

        public static ProductImagesFailedEvent create(String tempProductId, String productId,
                                                      String userEmail, String errorCode, String errorMessage) {
            return ProductImagesFailedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempProductId(tempProductId)
                    .productId(productId)
                    .userEmail(userEmail)
                    .errorCode(errorCode)
                    .errorMessage(errorMessage)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Image traitée avec succès
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProcessedImage {
        private String mediaId;
        private String imageUrl;
        private String originalFilename;
    }


    // ====================================================================
// À ajouter dans ProductImageEvents.java (Product Service + Media Service)
// ====================================================================

    /**
     * Event pour demander la suppression d'images
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeleteProductImagesEvent {
        private String eventId;
        private String productId;
        private String userId;
        private String userEmail;
        private List<String> mediaIds;          // IDs des médias à supprimer
        private String reason;                  // Raison de la suppression
        private LocalDateTime timestamp;

        public static DeleteProductImagesEvent create(String productId, String userId,
                                                      String userEmail, List<String> mediaIds, String reason) {
            return DeleteProductImagesEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .productId(productId)
                    .userId(userId)
                    .userEmail(userEmail)
                    .mediaIds(mediaIds)
                    .reason(reason)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event de confirmation de suppression
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductImagesDeletedEvent {
        private String eventId;
        private String productId;
        private String userId;
        private String userEmail;
        private List<DeletedImage> deletedImages;
        private List<String> failedDeletions;   // IDs qui n'ont pas pu être supprimés
        private LocalDateTime timestamp;

        public static ProductImagesDeletedEvent create(String productId, String userId,
                                                       String userEmail, List<DeletedImage> deletedImages,
                                                       List<String> failedDeletions) {
            return ProductImagesDeletedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .productId(productId)
                    .userId(userId)
                    .userEmail(userEmail)
                    .deletedImages(deletedImages)
                    .failedDeletions(failedDeletions)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event d'échec de suppression
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductImagesDeleteFailedEvent {
        private String eventId;
        private String productId;
        private String userId;
        private String userEmail;
        private List<String> mediaIds;
        private String errorCode;
        private String errorMessage;
        private LocalDateTime timestamp;

        public static ProductImagesDeleteFailedEvent create(String productId, String userId,
                                                            String userEmail, List<String> mediaIds,
                                                            String errorCode, String errorMessage) {
            return ProductImagesDeleteFailedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .productId(productId)
                    .userId(userId)
                    .userEmail(userEmail)
                    .mediaIds(mediaIds)
                    .errorCode(errorCode)
                    .errorMessage(errorMessage)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Information sur une image supprimée
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeletedImage {
        private String mediaId;
        private String originalFilename;
        private String filePath;
        private boolean fileDeleted;        // Fichier supprimé du disque
        private boolean dbRecordDeleted;    // Enregistrement supprimé de la DB
    }

    // Constants pour les topics Kafka
    public static final String PROCESS_PRODUCT_IMAGES_TOPIC = "product-images-process";
    public static final String PRODUCT_IMAGES_PROCESSED_TOPIC = "product-images-processed";
    public static final String PRODUCT_IMAGES_FAILED_TOPIC = "product-images-failed";
    public static final String DELETE_PRODUCT_IMAGES_TOPIC = "product-images-delete";
    public static final String PRODUCT_IMAGES_DELETED_TOPIC = "product-images-deleted";
    public static final String PRODUCT_IMAGES_DELETE_FAILED_TOPIC = "product-images-delete-failed";
}