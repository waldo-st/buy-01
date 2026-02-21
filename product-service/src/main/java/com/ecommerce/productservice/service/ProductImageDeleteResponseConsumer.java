package com.ecommerce.productservice.service;

import com.ecommerce.productservice.event.ProductImageEvents;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Service pour consommer les réponses de suppression d'images produits
 */
@Service
public class ProductImageDeleteResponseConsumer {

    private final ObjectMapper objectMapper;

    public ProductImageDeleteResponseConsumer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Consomme les événements de suppression réussie
     */
    @KafkaListener(
            topics = ProductImageEvents.PRODUCT_IMAGES_DELETED_TOPIC,
            groupId = "product-service-group"
    )
    public void handleDeleteSuccess(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {
        try {
            System.out.println("✅ Received delete success response for product: " + record.key());

            ProductImageEvents.ProductImagesDeletedEvent event = deserializeDeletedEvent(record.value());

            if (event != null) {
                System.out.println("📊 Delete success summary:");
                System.out.println("   Product ID: " + event.getProductId());
                System.out.println("   User: " + event.getUserEmail());
                System.out.println("   Successfully deleted: " + event.getDeletedImages().size() + " images");
                System.out.println("   Failed deletions: " + event.getFailedDeletions().size() + " images");

                // Log des images supprimées
                event.getDeletedImages().forEach(img -> {
                    System.out.println("   ✅ Deleted: " + img.getOriginalFilename() +
                            " (File: " + img.isFileDeleted() + ", DB: " + img.isDbRecordDeleted() + ")");
                });

                // Log des échecs
                event.getFailedDeletions().forEach(failedId -> {
                    System.err.println("   ❌ Failed to delete: " + failedId);
                });
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            System.err.println("❌ Error processing delete success response: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Consomme les événements de suppression échouée
     */
    @KafkaListener(
            topics = ProductImageEvents.PRODUCT_IMAGES_DELETE_FAILED_TOPIC,
            groupId = "product-service-group"
    )
    public void handleDeleteFailure(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {
        try {
            System.err.println("❌ Received delete failure response for product: " + record.key());

            ProductImageEvents.ProductImagesDeleteFailedEvent event = deserializeDeleteFailedEvent(record.value());

            if (event != null) {
                System.err.println("📊 Delete failure summary:");
                System.err.println("   Product ID: " + event.getProductId());
                System.err.println("   User: " + event.getUserEmail());
                System.err.println("   Error Code: " + event.getErrorCode());
                System.err.println("   Error Message: " + event.getErrorMessage());
                System.err.println("   Failed media IDs: " + event.getMediaIds());

                // Log détaillé des échecs
                event.getMediaIds().forEach(mediaId -> {
                    System.err.println("   ❌ Failed to delete media: " + mediaId);
                });
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            System.err.println("❌ Error processing delete failure response: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Désérialise l'événement de suppression réussie
     */
    private ProductImageEvents.ProductImagesDeletedEvent deserializeDeletedEvent(Object value) {
        try {
            if (value instanceof ProductImageEvents.ProductImagesDeletedEvent) {
                return (ProductImageEvents.ProductImagesDeletedEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, ProductImageEvents.ProductImagesDeletedEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, ProductImageEvents.ProductImagesDeletedEvent.class);
            }

            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, ProductImageEvents.ProductImagesDeletedEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing deleted event: " + e.getMessage());
            return null;
        }
    }

    /**
     * Désérialise l'événement de suppression échouée
     */
    private ProductImageEvents.ProductImagesDeleteFailedEvent deserializeDeleteFailedEvent(Object value) {
        try {
            if (value instanceof ProductImageEvents.ProductImagesDeleteFailedEvent) {
                return (ProductImageEvents.ProductImagesDeleteFailedEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, ProductImageEvents.ProductImagesDeleteFailedEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, ProductImageEvents.ProductImagesDeleteFailedEvent.class);
            }

            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, ProductImageEvents.ProductImagesDeleteFailedEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing delete failed event: " + e.getMessage());
            return null;
        }
    }
}