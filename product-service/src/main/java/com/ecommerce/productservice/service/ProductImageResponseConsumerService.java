package com.ecommerce.productservice.service;

import com.ecommerce.productservice.event.ProductImageEvents;
import com.ecommerce.productservice.model.Product;
import com.ecommerce.productservice.repository.ProductRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

/**
 * Service responsable de la consommation et du traitement des messages de réponse
 * d'images produits provenant des topics Kafka - VERSION CORRIGÉE
 */
@Service
public class ProductImageResponseConsumerService {

    private final ProductRepository productRepository;
    private final ObjectMapper objectMapper;

    // Map pour stocker les latches en attente de réponse
    private final Map<String, CountDownLatch> pendingRequests = new ConcurrentHashMap<>();
    private final Map<String, ProductImageProcessingResult> results = new ConcurrentHashMap<>();

    public ProductImageResponseConsumerService(ProductRepository productRepository, ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Utiliser ConsumerRecord une meilleure gestion
     */
    @KafkaListener(
            topics = {"product-images-processed", "product-images-failed"},
            groupId = "product-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void handleProductImageResponse(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        try {
            String message = convertToString(record.value());

            if (record.topic().equals("product-images-processed")) {
                handleSuccessMessage(message);
            } else if (record.topic().equals("product-images-failed")) {
                handleErrorMessage(message);
            } else {
                System.out.println("⚠️ Unknown topic: " + record.topic());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            System.err.println("❌ Error processing product image response: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Convertit la valeur reçue en String pour traitement uniforme
     */
    private String convertToString(Object value) {
        try {
            if (value instanceof String) {
                return (String) value;
            } else if (value instanceof Map || value instanceof List) {
                return objectMapper.writeValueAsString(value);
            } else {
                // Essayer de convertir n'importe quel objet en JSON
                return objectMapper.writeValueAsString(value);
            }
        } catch (Exception e) {
            System.err.println("❌ Error converting value to string: " + e.getMessage());
            return value.toString();
        }
    }

    /**
     * Traite un message de succès
     */
    private void handleSuccessMessage(String message) {
        try {
            System.out.println("🎉 Processing SUCCESS message");
            System.out.println("📋 Message content: " + message);

            JsonNode jsonNode = objectMapper.readTree(message);

            String tempProductId = getJsonValue(jsonNode, "tempProductId");
            String productId = getJsonValue(jsonNode, "productId");
            String userEmail = getJsonValue(jsonNode, "userEmail");

            // Extraire les images traitées
            List<ProductImageEvents.ProcessedImage> processedImages = extractProcessedImages(jsonNode);

            System.out.println("📸 Processed images count: " + processedImages.size());

            if (tempProductId != null && productId != null && !processedImages.isEmpty()) {
                System.out.println("✅ All required fields present, updating product...");

                // Mettre à jour le produit avec les IDs des médias
                boolean updateSuccess = updateProductImages(productId, processedImages);

                if (updateSuccess) {
                    // Notifier le processus en attente
                    notifyPendingRequest(tempProductId, true, processedImages, null);
                } else {
                    notifyPendingRequest(tempProductId, false, null, "Failed to update product in database");
                }
            } else {
                System.err.println("❌ Missing required fields in message");
                if (tempProductId != null) {
                    notifyPendingRequest(tempProductId, false, null, "Missing required fields in success message");
                }
            }

        } catch (Exception e) {
            System.err.println("❌ Error handling success message: " + e.getMessage());
        }
    }

    /**
     * Traite un message d'erreur - VERSION AMÉLIORÉE
     */
    private void handleErrorMessage(String message) {
        try {
            System.out.println("❌ Processing ERROR message");
            System.out.println("📋 Message content: " + message);

            JsonNode jsonNode = objectMapper.readTree(message);
            String tempProductId = getJsonValue(jsonNode, "tempProductId");
            String errorMessage = getJsonValue(jsonNode, "errorMessage");
            String userEmail = getJsonValue(jsonNode, "userEmail");

            System.out.println("📋 Error details:");
            System.out.println("   TempProductId: " + tempProductId);
            System.out.println("   UserEmail: " + userEmail);
            System.out.println("   Error: " + errorMessage);

            if (tempProductId != null) {
                notifyPendingRequest(tempProductId, false, null, errorMessage);
            }

        } catch (Exception e) {
            System.err.println("❌ Error handling error message: " + e.getMessage());
        }
    }

    /**
     * Met à jour les images du produit - VERSION AMÉLIORÉE
     */
    private boolean updateProductImages(String productId, List<ProductImageEvents.ProcessedImage> processedImages) {
        try {
            System.out.println("🔍 Looking for product with ID: " + productId);

            Product product = productRepository.findById(productId).orElse(null);

            if (product != null) {
                System.out.println("🛍️ Found product: " + product.getId() + " - " + product.getName());

                // Extraire les IDs des médias
                List<String> mediaIds = processedImages.stream()
                        .map(ProductImageEvents.ProcessedImage::getMediaId)
                        .collect(Collectors.toList());

                System.out.println("📝 Current mediaIds: " + product.getMediaIds());
                System.out.println("📝 New mediaIds: " + mediaIds);

                // Sauvegarder les IDs des médias
                product.setMediaIds(mediaIds);

                Product savedProduct = productRepository.save(product);

                System.out.println("✅ Updated product images in database:");
                System.out.println("   Product ID: " + savedProduct.getId());
                System.out.println("   Product Name: " + savedProduct.getName());
                System.out.println("   Media IDs: " + savedProduct.getMediaIds());
                System.out.println("   Images Count: " + savedProduct.getImageCount());

                // Vérification supplémentaire
                Product verifyProduct = productRepository.findById(savedProduct.getId()).orElse(null);
                if (verifyProduct != null && verifyProduct.getMediaIds() != null && !verifyProduct.getMediaIds().isEmpty()) {
                    System.out.println("🔍 Verification successful - mediaIds in DB: " + verifyProduct.getMediaIds());
                } else {
                    System.err.println("❌ Verification failed - product update may not have persisted");
                }

                return true;

            } else {
                System.err.println("❌ Product not found for ID: " + productId);
                return false;
            }

        } catch (Exception e) {
            System.err.println("❌ Error updating product images: " + e.getMessage());
            return false;
        }
    }

    // Méthodes utilitaires inchangées, mais avec meilleure gestion d'erreur
    private String getJsonValue(JsonNode jsonNode, String fieldName) {
        try {
            JsonNode field = jsonNode.get(fieldName);
            return field != null && !field.isNull() ? field.asText() : null;
        } catch (Exception e) {
            System.err.println("❌ Error extracting field " + fieldName + ": " + e.getMessage());
            return null;
        }
    }

    private List<ProductImageEvents.ProcessedImage> extractProcessedImages(JsonNode jsonNode) {
        try {
            JsonNode imagesNode = jsonNode.get("processedImages");
            if (imagesNode != null && imagesNode.isArray()) {
                List<ProductImageEvents.ProcessedImage> images = objectMapper.convertValue(imagesNode,
                        new TypeReference<>() {
                        });

                for (int i = 0; i < images.size(); i++) {
                    ProductImageEvents.ProcessedImage img = images.get(i);
                    System.out.println("   Image " + (i+1) + ": " + img.getOriginalFilename() +
                            " -> " + img.getMediaId());
                }

                return images;
            }
        } catch (Exception e) {
            System.err.println("❌ Error extracting processed images: " + e.getMessage());
        }
        return List.of();
    }

    public void registerPendingRequest(String tempProductId) {
        CountDownLatch latch = new CountDownLatch(1);
        pendingRequests.put(tempProductId, latch);
        System.out.println("📝 Registered pending request for: " + tempProductId);
    }

    public ProductImageProcessingResult waitForResponse(String tempProductId, long timeoutSeconds) {
        try {
            CountDownLatch latch = pendingRequests.get(tempProductId);
            if (latch == null) {
                System.err.println("❌ No pending request found for: " + tempProductId);
                return new ProductImageProcessingResult(false, null, "No pending request found");
            }

            System.out.println("⏳ Waiting for response for: " + tempProductId + " (timeout: " + timeoutSeconds + "s)");
            boolean completed = latch.await(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS);

            if (completed) {
                System.out.println("✅ Response received for: " + tempProductId);
                return results.getOrDefault(tempProductId, new ProductImageProcessingResult(false, null, "No result found"));
            } else {
                System.out.println("⏰ Timeout waiting for: " + tempProductId);
                return new ProductImageProcessingResult(false, null, "Timeout waiting for product images processing");
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("❌ Interrupted while waiting for: " + tempProductId);
            return new ProductImageProcessingResult(false, null, "Interrupted while waiting for response");
        } finally {
            pendingRequests.remove(tempProductId);
            results.remove(tempProductId);
        }
    }

    private void notifyPendingRequest(String tempProductId, boolean success,
                                      List<ProductImageEvents.ProcessedImage> processedImages, String errorMessage) {
        results.put(tempProductId, new ProductImageProcessingResult(success, processedImages, errorMessage));

        CountDownLatch latch = pendingRequests.get(tempProductId);
        if (latch != null) {
            latch.countDown();
            System.out.println("📢 Notified pending request for: " + tempProductId);
        } else {
            System.out.println("⚠️ No latch found for: " + tempProductId + " (may have timed out)");
        }
    }

    public static class ProductImageProcessingResult {
        private final boolean success;
        private final List<ProductImageEvents.ProcessedImage> processedImages;
        private final String errorMessage;

        public ProductImageProcessingResult(boolean success, List<ProductImageEvents.ProcessedImage> processedImages, String errorMessage) {
            this.success = success;
            this.processedImages = processedImages;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() { return success; }
        public List<ProductImageEvents.ProcessedImage> getProcessedImages() { return processedImages; }
        public String getErrorMessage() { return errorMessage; }
    }
}