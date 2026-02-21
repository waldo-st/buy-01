package com.ecommerce.productservice.service;

import com.ecommerce.productservice.event.UserDeletionEvents;
import com.ecommerce.productservice.model.Product;
import com.ecommerce.productservice.repository.ProductRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Service Consumer Kafka pour nettoyer les produits lors de la suppression d'utilisateur
 */
@Service
public class UserDeletionConsumerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProductRepository productRepository;
    private final ProductImageDeleteService productImageDeleteService;
    private final ObjectMapper objectMapper;

    public UserDeletionConsumerService(KafkaTemplate<String, Object> kafkaTemplate,
                                       ProductRepository productRepository,
                                       ProductImageDeleteService productImageDeleteService,
                                       ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.productRepository = productRepository;
        this.productImageDeleteService = productImageDeleteService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = UserDeletionEvents.USER_DELETED_TOPIC, groupId = "product-service-group")
    public void handleUserDeleted(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        System.out.println("🗑️ Received user deletion event");
        System.out.println("Key: " + record.key());

        try {
            UserDeletionEvents.UserDeletedEvent event = deserializeUserDeletedEvent(record.value());

            if (event == null) {
                System.err.println("❌ Failed to deserialize user deletion event");
                acknowledgment.acknowledge();
                return;
            }

            System.out.println("📋 User deletion event details:");
            System.out.println("   User: " + event.getUserEmail() + " (Role: " + event.getUserRole() + ")");
            System.out.println("   Reason: " + event.getReason());

            // Ne traiter que les SELLERS (les CLIENTS n'ont pas de produits).
            if ("SELLER".equals(event.getUserRole())) {
                processUserProductsCleanup(event);
            } else {
                System.out.println("ℹ️ User is " + event.getUserRole() + " - no products to clean up");
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            System.err.println("❌ Failed to process user deletion: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Désérialise l'événement de suppression d'utilisateur
     */
    private UserDeletionEvents.UserDeletedEvent deserializeUserDeletedEvent(Object value) {
        try {
            if (value instanceof UserDeletionEvents.UserDeletedEvent) {
                return (UserDeletionEvents.UserDeletedEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, UserDeletionEvents.UserDeletedEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, UserDeletionEvents.UserDeletedEvent.class);
            }

            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, UserDeletionEvents.UserDeletedEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing user deletion event: " + e.getMessage());
            return null;
        }
    }

    /**
     * Traite le nettoyage des produits d'un utilisateur
     */
    private void processUserProductsCleanup(UserDeletionEvents.UserDeletedEvent event) {
        try {
            System.out.println("🛍️ Starting products cleanup for SELLER: " + event.getUserEmail());

            // 1. Récupérer tous les produits de l'utilisateur
            List<Product> userProducts = productRepository.findByUserId(event.getUserId());

            if (userProducts.isEmpty()) {
                System.out.println("ℹ️ No products found for user: " + event.getUserEmail());
                sendCleanupSuccessEvent(event, 0, 0);
                return;
            }

            System.out.println("📋 Found " + userProducts.size() + " products to delete for user: " + event.getUserEmail());

            int deletedProducts = 0;
            int totalImages = 0;

            // 2. Supprimer chaque produit avec ses images
            for (Product product : userProducts) {
                try {
                    System.out.println("🗑️ Deleting product: " + product.getName() + " (ID: " + product.getId() + ")");

                    // Compter les images pour stats
                    List<String> mediaIds = new ArrayList<>(product.getMediaIds());
                    totalImages += mediaIds.size();

                    // Supprimer le produit de la base
                    productRepository.deleteById(product.getId());

                    // Supprimer les images associées en arrière-plan
                    if (!mediaIds.isEmpty()) {
                        productImageDeleteService.deleteAllProductImages(
                                product.getId(), event.getUserId(), event.getUserEmail(), mediaIds);
                    }

                    deletedProducts++;
                    System.out.println("✅ Deleted product: " + product.getName() + " with " + mediaIds.size() + " images");

                } catch (Exception e) {
                    System.err.println("❌ Error deleting product " + product.getId() + ": " + e.getMessage());
                    // Continuer avec les autres produits
                }
            }

            System.out.println("✅ Products cleanup completed for user: " + event.getUserEmail());
            System.out.println("   Deleted products: " + deletedProducts + "/" + userProducts.size());
            System.out.println("   Total images to delete: " + totalImages);

            // 3. Envoyer confirmation de succès
            sendCleanupSuccessEvent(event, deletedProducts, totalImages);

        } catch (Exception e) {
            System.err.println("❌ Error during products cleanup: " + e.getMessage());
            sendCleanupFailureEvent(event, e.getMessage());
        }
    }

    /**
     * Envoie un événement de succès de nettoyage
     */
    private void sendCleanupSuccessEvent(UserDeletionEvents.UserDeletedEvent originalEvent,
                                         int deletedProducts, int deletedImages) {
        try {
            UserDeletionEvents.UserProductsCleanedEvent event =
                    UserDeletionEvents.UserProductsCleanedEvent.create(
                            originalEvent.getUserId(),
                            originalEvent.getUserEmail(),
                            deletedProducts,
                            deletedImages
                    );

            kafkaTemplate.send(UserDeletionEvents.USER_PRODUCTS_CLEANED_TOPIC,
                    originalEvent.getUserId(), event);

            System.out.println("✅ Sent cleanup success event for user: " + originalEvent.getUserEmail());

        } catch (Exception e) {
            System.err.println("❌ Error sending cleanup success event: " + e.getMessage());
        }
    }

    /**
     * Envoie un événement d'échec de nettoyage
     */
    private void sendCleanupFailureEvent(UserDeletionEvents.UserDeletedEvent originalEvent,
                                         String errorMessage) {
        try {
            UserDeletionEvents.UserProductsCleanupFailedEvent event =
                    UserDeletionEvents.UserProductsCleanupFailedEvent.create(
                            originalEvent.getUserId(),
                            originalEvent.getUserEmail(),
                            "CLEANUP_ERROR",
                            errorMessage
                    );

            kafkaTemplate.send(UserDeletionEvents.USER_PRODUCTS_CLEANUP_FAILED_TOPIC,
                    originalEvent.getUserId(), event);

            System.err.println("❌ Sent cleanup failure event for user: " + originalEvent.getUserEmail());

        } catch (Exception e) {
            System.err.println("❌ Error sending cleanup failure event: " + e.getMessage());
        }
    }
}