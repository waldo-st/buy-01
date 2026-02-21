package com.ecommerce.productservice.service;

import com.ecommerce.productservice.event.ProductImageEvents;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * Service pour gérer les événements d'images produits via Kafka
 */
@Service
public class ProductImageEventService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProductImageResponseConsumerService responseConsumerService;
    private final TempStorageService tempStorageService;

    public ProductImageEventService(KafkaTemplate<String, Object> kafkaTemplate,
                                    ProductImageResponseConsumerService responseConsumerService, TempStorageService tempStorageService) {
        this.kafkaTemplate = kafkaTemplate;
        this.responseConsumerService = responseConsumerService;
        this.tempStorageService = tempStorageService;
    }

    /**
     * Traite les images produits en les envoyant au Media Service et attend la réponse
     */
    public ProductImageResult processProductImages(List<MultipartFile> images, String productId,
                                                   String userId, String userEmail) {
        try {
            System.out.println("📸 Sending product images processing request for product: " + productId);

            // 1. Validation
            if (images == null || images.isEmpty()) {
                return new ProductImageResult(false, null, "No images provided");
            }

            String tempProductId = java.util.UUID.randomUUID().toString();

            // 2. Enregistrer la demande en attente
            responseConsumerService.registerPendingRequest(tempProductId);

            // 3. Convertir les MultipartFile en ImageData
            List<ProductImageEvents.ImageData> pathImageDataList = convertToImageData(images, tempProductId);

            // 4. Créer l'événement
            ProductImageEvents.ProcessProductImagesEvent event =
                    ProductImageEvents.ProcessProductImagesEvent.create(
                            tempProductId, productId, userId, userEmail, pathImageDataList);

            System.out.println("Event ID: " + event.getEventId());
            System.out.println("Images count: " + pathImageDataList.size());

            // 5. Envoyer l'événement
            kafkaTemplate.send(ProductImageEvents.PROCESS_PRODUCT_IMAGES_TOPIC, tempProductId, event);
            System.out.println("📤 Product images processing event sent to Kafka");

            // 6. Attendre la réponse avec timeout de 45 secondes (plus long que les avatars)
            ProductImageResponseConsumerService.ProductImageProcessingResult result =
                    responseConsumerService.waitForResponse(tempProductId, 45);

            if (result.isSuccess()) {
                System.out.println("✅ Product images processing completed: " + result.getProcessedImages().size() + " images");
                return new ProductImageResult(true, result.getProcessedImages(), null);
            } else {
                System.err.println("❌ Product images processing failed: " + result.getErrorMessage());
                return new ProductImageResult(false, null, result.getErrorMessage());
            }

        } catch (Exception e) {
            System.err.println("❌ Product images processing error: " + e.getMessage());
            return new ProductImageResult(false, null, "Product images processing error: " + e.getMessage());
        }
    }

    /**
     * Convertit les MultipartFile en ImageData
     */
    private List<ProductImageEvents.ImageData> convertToImageData(List<MultipartFile> files, String tempProductId) {
        List<ProductImageEvents.ImageData> imageDataList = new ArrayList<>();

        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                try {
                    String tempFilePath = this.tempStorageService.saveTempFile(file, tempProductId);

                    ProductImageEvents.ImageData imageData = ProductImageEvents.ImageData.builder()
                            .originalFilename(file.getOriginalFilename())
                            .contentType(file.getContentType())
                            .fileSize(file.getSize())
                            .tempFilePath(tempFilePath)
                            .build();

                    imageDataList.add(imageData);
                    System.out.println("📷 Converted image: " + file.getOriginalFilename() +
                            " (" + file.getSize() + " bytes)");

                } catch (Exception e) {
                    System.err.println("❌ Error converting image " + file.getOriginalFilename() + ": " + e.getMessage());
                }
            }
        }

        return imageDataList;
    }

    /**
     * Classe pour encapsuler le résultat du traitement d'images produits
     */
    public static class ProductImageResult {
        private final boolean success;
        private final List<ProductImageEvents.ProcessedImage> processedImages;
        private final String errorMessage;

        public ProductImageResult(boolean success, List<ProductImageEvents.ProcessedImage> processedImages, String errorMessage) {
            this.success = success;
            this.processedImages = processedImages;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() { return success; }
        public List<ProductImageEvents.ProcessedImage> getProcessedImages() { return processedImages; }
        public String getErrorMessage() { return errorMessage; }

        @Override
        public String toString() {
            return "ProductImageResult{" +
                    "success=" + success +
                    ", processedImages=" + (processedImages != null ? processedImages.size() : 0) +
                    ", errorMessage='" + errorMessage + '\'' +
                    '}';
        }
    }
}