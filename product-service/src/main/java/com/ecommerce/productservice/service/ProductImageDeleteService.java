package com.ecommerce.productservice.service;

import com.ecommerce.productservice.event.ProductImageEvents;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service pour gérer la suppression d'images produits via Kafka
 */
@Service
public class ProductImageDeleteService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ProductImageDeleteService(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Supprime des images produits de manière asynchrone
     */
    public void deleteProductImages(String productId, String userId, String userEmail,
                                    List<String> mediaIds, String reason) {

        if (mediaIds == null || mediaIds.isEmpty()) {
            System.out.println("⚠️ No images to delete for product: " + productId);
            return;
        }

        try {
            System.out.println("🗑️ Requesting deletion of " + mediaIds.size() + " images for product: " + productId);
            System.out.println("📋 Media IDs: " + mediaIds);
            System.out.println("📝 Reason: " + reason);

            // Créer l'événement de suppression
            ProductImageEvents.DeleteProductImagesEvent event =
                    ProductImageEvents.DeleteProductImagesEvent.create(
                            productId, userId, userEmail, mediaIds, reason);

            // Envoyer l'événement
            kafkaTemplate.send(ProductImageEvents.DELETE_PRODUCT_IMAGES_TOPIC, productId, event);

            System.out.println("✅ Delete request sent to Kafka for product: " + productId);

        } catch (Exception e) {
            System.err.println("❌ Error sending delete request: " + e.getMessage());
            // Ne pas faire échouer l'opération principale
        }
    }

    /**
     * Supprime des images orphelines après mise à jour de produit
     */
    public void deleteOrphanedImages(String productId, String userId, String userEmail,
                                     List<String> oldMediaIds, List<String> newMediaIds) {

        List<String> orphanedIds = oldMediaIds.stream()
                .filter(id -> !newMediaIds.contains(id))
                .collect(java.util.stream.Collectors.toList());

        if (!orphanedIds.isEmpty()) {
            System.out.println("🧹 Found " + orphanedIds.size() + " orphaned images to delete");
            deleteProductImages(productId, userId, userEmail, orphanedIds, "Product update - orphaned images");
        }
    }

    /**
     * Supprime toutes les images d'un produit (lors de la suppression du produit)
     */
    public void deleteAllProductImages(String productId, String userId, String userEmail,
                                       List<String> mediaIds) {
        if (!mediaIds.isEmpty()) {
            deleteProductImages(productId, userId, userEmail, mediaIds, "Product deletion");
        }
    }
}