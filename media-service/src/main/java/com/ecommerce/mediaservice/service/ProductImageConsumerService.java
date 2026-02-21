package com.ecommerce.mediaservice.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import com.ecommerce.mediaservice.event.ProductImageEvents;
import com.ecommerce.mediaservice.model.Media;
import com.ecommerce.mediaservice.repository.MediaRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Service Consumer Kafka pour traiter les images produits - VERSION CORRIGÉE
 */
@Service
public class ProductImageConsumerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MediaRepository mediaRepository;
    private final ObjectMapper objectMapper;
    private final TempStorageService tempStorageService;

    // Configuration pour les images produits
    @Value("${app.storage.products.path:uploads/produits/}")
    private String productStoragePath;

    @Value("${app.storage.products.base-url:https://localhost:8443/api/media/produits/}")
    private String baseUrl;

    public ProductImageConsumerService(KafkaTemplate<String, Object> kafkaTemplate,
            MediaRepository mediaRepository, ObjectMapper objectMapper,
            TempStorageService tempStorageService) {
        this.kafkaTemplate = kafkaTemplate;
        this.mediaRepository = mediaRepository;
        this.objectMapper = objectMapper;
        this.tempStorageService = tempStorageService;
    }

    @KafkaListener(topics = ProductImageEvents.PROCESS_PRODUCT_IMAGES_TOPIC, groupId = "media-service-group")
    public void processProductImages(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        System.out.println("🛍️ Received product images processing request");
        System.out.println("Key: " + record.key());
        System.out.println("Topic: " + record.topic());

        try {
            ProductImageEvents.ProcessProductImagesEvent event = deserializeEvent(record.value());

            if (event == null) {
                System.err.println("❌ Failed to deserialize event");
                acknowledgment.acknowledge();
                return;
            }

            // LOGGING DÉTAILLÉ pour debug
            System.out.println("📋 Event details:");
            System.out.println("   Event ID: " + event.getEventId());
            System.out.println("   Product ID: " + event.getProductId());
            System.out.println("   User: " + event.getUserEmail());
            System.out.println(
                    "   Path Images: " + (event.getTempFilePaths() != null ? event.getTempFilePaths().size() : "NULL"));

            // VALIDATION AMÉLIORÉE
            if (event.getTempFilePaths() == null) {
                System.err.println("❌ Images list is null in event");
                sendFailureEvent(event, "NULL_IMAGES", "No images provided in event");
                acknowledgment.acknowledge();
                return;
            }

            if (event.getTempFilePaths().isEmpty()) {
                System.err.println("❌ Images list is empty in event");
                sendFailureEvent(event, "EMPTY_IMAGES", "Images list is empty");
                acknowledgment.acknowledge();
                return;
            }

            processProductImagesInternal(event);
            acknowledgment.acknowledge();
            System.out.println("✅ Message acknowledged successfully");

        } catch (Exception e) {
            System.err.println("❌ Failed to process product images: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * DÉSÉRIALISATION AMÉLIORÉE avec gestion robuste
     */
    private ProductImageEvents.ProcessProductImagesEvent deserializeEvent(Object value) {
        try {
            System.out.println("🔍 Deserializing event of type: " + value.getClass().getName());
            System.out.println("📄 Raw value: " + value);

            ProductImageEvents.ProcessProductImagesEvent event;

            // Cas 1 : Déjà le bon type
            if (value instanceof ProductImageEvents.ProcessProductImagesEvent) {
                event = (ProductImageEvents.ProcessProductImagesEvent) value;
                System.out.println("✅ Direct cast successful");
            }
            // Cas 2: Map générique
            else if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> mapValue = (Map<String, Object>) value;
                event = objectMapper.convertValue(mapValue, ProductImageEvents.ProcessProductImagesEvent.class);
                System.out.println("✅ Map conversion successful");

                // VALIDATION SUPPLÉMENTAIRE : vérifier les images
                if (event.getTempFilePaths() == null && mapValue.containsKey("tempFilePaths")) {
                    Object imagesObj = mapValue.get("tempFilePaths");
                    if (imagesObj != null) {
                        List<ProductImageEvents.ImageData> images = objectMapper.convertValue(
                                imagesObj,
                                new TypeReference<>() {
                                });
                        event.setTempFilePaths(images);
                        System.out.println("✅ Images manually mapped: " + images.size());
                    }
                }
            }
            // Cas 3: String JSON
            else if (value instanceof String) {
                event = objectMapper.readValue((String) value, ProductImageEvents.ProcessProductImagesEvent.class);
                System.out.println("✅ JSON string conversion successful");
            }
            // Cas 4: Autre objet - convertir via Jackson
            else {
                Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
                event = objectMapper.convertValue(mapValue, ProductImageEvents.ProcessProductImagesEvent.class);
                System.out.println("✅ Generic object conversion successful");
            }

            // VALIDATION FINALE
            if (event != null) {
                System.out.println("📋 Final event validation:");
                System.out.println("   Event ID: " + event.getEventId());
                System.out.println("   Product ID: " + event.getProductId());
                System.out.println("   User Email: " + event.getUserEmail());
                System.out.println("   Images count: "
                        + (event.getTempFilePaths() != null ? event.getTempFilePaths().size() : "NULL"));

                if (event.getTempFilePaths() != null) {
                    for (int i = 0; i < event.getTempFilePaths().size(); i++) {
                        ProductImageEvents.ImageData img = event.getTempFilePaths().get(i);
                        System.out.println("   Image " + (i + 1) + ": " + img.getOriginalFilename() +
                                " (" + img.getFileSize() + " bytes)");
                    }
                }
            }

            return event;

        } catch (Exception e) {
            System.err.println("❌ Error deserializing event: " + e.getMessage());
            System.err.println("📄 Problematic value: " + value);
            return null;
        }
    }

    // Le reste des méthodes reste identique...
    private void processProductImagesInternal(ProductImageEvents.ProcessProductImagesEvent event) {
        try {
            // 1. Validation
            if (!isValidProductImagesData(event)) {
                sendFailureEvent(event, "INVALID_DATA", "Invalid product images data or format");
                for (ProductImageEvents.ImageData imageData : event.getTempFilePaths()) {
                    if (imageData != null && imageData.getTempFilePath() != null) {
                        this.tempStorageService.deleteTempFile(imageData.getTempFilePath());
                    }
                }
                return;
            }

            // 2. Créer le répertoire
            createStorageDirectory();

            List<ProductImageEvents.ProcessedImage> processedImages = new ArrayList<>();

            // 3. Traiter chaque image
            for (int i = 0; i < event.getTempFilePaths().size(); i++) {
                ProductImageEvents.ImageData imageData = event.getTempFilePaths().get(i);

                try {
                    System.out.println("📸 Processing image " + (i + 1) + "/" + event.getTempFilePaths().size() +
                            ": " + imageData.getOriginalFilename());

                    ProductImageEvents.ProcessedImage processedImage = processSingleImage(imageData, event);

                    if (processedImage != null) {
                        processedImages.add(processedImage);
                        System.out.println("✅ Image processed: " + processedImage.getOriginalFilename() +
                                " -> " + processedImage.getMediaId());
                    }

                } catch (Exception e) {
                    System.err.println("❌ Failed to process image " + imageData.getOriginalFilename() +
                            ": " + e.getMessage());
                    // Continuer avec les autres images
                }
            }

            // 4. Vérifier si au moins une image a été traitée
            if (processedImages.isEmpty()) {
                sendFailureEvent(event, "NO_IMAGES_PROCESSED", "No images could be processed successfully");
                for (ProductImageEvents.ImageData imageData : event.getTempFilePaths()) {
                    if (imageData != null && imageData.getTempFilePath() != null) {
                        this.tempStorageService.deleteTempFile(imageData.getTempFilePath());
                    }
                }
                return;
            }

            // 5. Envoyer event de succès
            sendSuccessEvent(event, processedImages);
            for (ProductImageEvents.ImageData imageData : event.getTempFilePaths()) {
                if (imageData != null && imageData.getTempFilePath() != null) {
                    this.tempStorageService.deleteTempFile(imageData.getTempFilePath());
                }
            }
            System.out.println("✅ Product images processed successfully: " + processedImages.size() + " images");

        } catch (Exception e) {
            System.err.println("❌ Failed to process product images: " + e.getMessage());
            sendFailureEvent(event, "PROCESSING_ERROR", "Failed to process product images: " + e.getMessage());
        }
    }

    private ProductImageEvents.ProcessedImage processSingleImage(ProductImageEvents.ImageData imageData,
            ProductImageEvents.ProcessProductImagesEvent event) throws IOException {

        File tempFile = this.tempStorageService.getTempFile(imageData.getTempFilePath());
        byte[] fileData = Files.readAllBytes(tempFile.toPath());
        // 1. Générer nom de fichier unique
        String fileExtension = getFileExtension(imageData.getContentType());
        String fileName = generateUniqueFileName(event.getProductId(), imageData.getOriginalFilename(), fileExtension);

        // 2. Construire le chemin complet pour la sauvegarde
        Path filePath = Paths.get(productStoragePath + fileName);
        File absoluteFile = filePath.toAbsolutePath().toFile();

        System.out.println("📁 Saving product image to: " + absoluteFile.getAbsolutePath());

        // 3. Sauvegarder le fichier
        Files.write(filePath, fileData);

        // 4. Créer l'enregistrement Media en base
        Media media = createProductMediaRecord(imageData, event, fileName);
        Media savedMedia = mediaRepository.save(media);

        System.out.println("💾 Media saved to database with ID: " + savedMedia.getId());

        // 5. Générer l'URL d'accès
        String imageUrl = baseUrl + fileName;

        // 6. Retourner l'image traitée
        return ProductImageEvents.ProcessedImage.builder()
                .mediaId(savedMedia.getId())
                .imageUrl(imageUrl)
                .originalFilename(imageData.getOriginalFilename())
                .build();
    }

    private Media createProductMediaRecord(ProductImageEvents.ImageData imageData,
            ProductImageEvents.ProcessProductImagesEvent event, String fileName) {
        return Media.builder()
                .imagePath(fileName) // Seulement le nom du fichier
                .productId(event.getProductId()) // ID du produit réel
                .originalFilename(imageData.getOriginalFilename())
                .fileSize(imageData.getFileSize())
                .contentType(imageData.getContentType())
                .uploadedBy(event.getUserId())
                .createdAt(LocalDateTime.now())
                .build();
    }

    private void createStorageDirectory() throws IOException {
        Path storagePath = Paths.get(productStoragePath);
        File absoluteDir = storagePath.toAbsolutePath().toFile();

        System.out.println("📁 Product storage configuration:");
        System.out.println("   Absolute path: " + absoluteDir.getAbsolutePath());

        if (!absoluteDir.exists()) {
            boolean created = absoluteDir.mkdirs();
            if (!created) {
                throw new IOException("Failed to create directory: " + absoluteDir.getAbsolutePath());
            }
            System.out.println("✅ Directory created successfully");
        }

        if (!absoluteDir.canWrite()) {
            throw new IOException("Directory is not writable: " + absoluteDir.getAbsolutePath());
        }
    }

    private boolean isValidProductImagesData(ProductImageEvents.ProcessProductImagesEvent event) {
        if (event.getTempFilePaths() == null || event.getTempFilePaths().isEmpty()) {
            return false;
        }

        // Vérifier chaque image
        for (ProductImageEvents.ImageData imageData : event.getTempFilePaths()) {
            if (imageData.getTempFilePath() == null || imageData.getTempFilePath().isEmpty()) {
                return false;
            }
            if (imageData.getFileSize() > 2 * 1024 * 1024) { // 2MB max
                return false;
            }
            if (!isValidImageType(imageData.getContentType())) {
                return false;
            }
        }

        return true;
    }

    private boolean isValidImageType(String contentType) {
        return contentType != null && (contentType.equals("image/jpeg") ||
                contentType.equals("image/jpg") ||
                contentType.equals("image/png") ||
                contentType.equals("image/gif") ||
                contentType.equals("image/webp"));
    }

    private String generateUniqueFileName(String productId, String originalFilename, String extension) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);

        // Nettoyer le nom original
        String cleanOriginalName = originalFilename != null ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_")
                : "image";

        // Enlever l'extension du nom original si présente
        if (cleanOriginalName.contains(".")) {
            cleanOriginalName = cleanOriginalName.substring(0, cleanOriginalName.lastIndexOf("."));
        }

        return String.format("product_%s_%s_%s_%s.%s",
                productId, cleanOriginalName, timestamp, uniqueId, extension);
    }

    private String getFileExtension(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
    }

    private void sendSuccessEvent(ProductImageEvents.ProcessProductImagesEvent originalEvent,
            List<ProductImageEvents.ProcessedImage> processedImages) {
        ProductImageEvents.ProductImagesProcessedEvent successEvent = ProductImageEvents.ProductImagesProcessedEvent
                .create(
                        originalEvent.getTempProductId(),
                        originalEvent.getProductId(),
                        originalEvent.getUserEmail(),
                        processedImages);

        kafkaTemplate.send(ProductImageEvents.PRODUCT_IMAGES_PROCESSED_TOPIC,
                originalEvent.getTempProductId(), successEvent);
        System.out.println("✅ Sent success event for product: " + originalEvent.getProductId());
    }

    private void sendFailureEvent(ProductImageEvents.ProcessProductImagesEvent originalEvent,
            String errorCode, String errorMessage) {
        ProductImageEvents.ProductImagesFailedEvent failureEvent = ProductImageEvents.ProductImagesFailedEvent.create(
                originalEvent.getTempProductId(),
                originalEvent.getProductId(),
                originalEvent.getUserEmail(),
                errorCode,
                errorMessage);

        kafkaTemplate.send(ProductImageEvents.PRODUCT_IMAGES_FAILED_TOPIC,
                originalEvent.getTempProductId(), failureEvent);
        System.err.println("❌ Sent failure event for product: " + originalEvent.getProductId());
    }
}