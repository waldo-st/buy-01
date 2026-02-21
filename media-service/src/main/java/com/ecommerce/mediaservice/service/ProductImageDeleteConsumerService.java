package com.ecommerce.mediaservice.service;

import com.ecommerce.mediaservice.event.ProductImageEvents;
import com.ecommerce.mediaservice.model.Media;
import com.ecommerce.mediaservice.repository.MediaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service Consumer Kafka pour supprimer les images produits
 */
@Service
public class ProductImageDeleteConsumerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MediaRepository mediaRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.storage.products.path:uploads/produits/}")
    private String productStoragePath;

    public ProductImageDeleteConsumerService(KafkaTemplate<String, Object> kafkaTemplate,
                                             MediaRepository mediaRepository, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.mediaRepository = mediaRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = ProductImageEvents.DELETE_PRODUCT_IMAGES_TOPIC, groupId = "media-service-group")
    public void handleDeleteProductImages(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        System.out.println("🗑️ Received product images deletion request");
        System.out.println("Key: " + record.key());
        System.out.println("Topic: " + record.topic());

        try {
            ProductImageEvents.DeleteProductImagesEvent event = deserializeDeleteEvent(record.value());

            if (event == null) {
                System.err.println("❌ Failed to deserialize delete event");
                acknowledgment.acknowledge();
                return;
            }

            System.out.println("📋 Delete event details:");
            System.out.println("   Event ID: " + event.getEventId());
            System.out.println("   Product ID: " + event.getProductId());
            System.out.println("   User: " + event.getUserEmail());
            System.out.println("   Media IDs: " + event.getMediaIds());
            System.out.println("   Reason: " + event.getReason());

            processImageDeletion(event);
            acknowledgment.acknowledge();

            System.out.println("✅ Delete request processed successfully");

        } catch (Exception e) {
            System.err.println("❌ Failed to process image deletion: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Désérialise l'événement de suppression
     */
    private ProductImageEvents.DeleteProductImagesEvent deserializeDeleteEvent(Object value) {
        try {
            if (value instanceof ProductImageEvents.DeleteProductImagesEvent) {
                return (ProductImageEvents.DeleteProductImagesEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, ProductImageEvents.DeleteProductImagesEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, ProductImageEvents.DeleteProductImagesEvent.class);
            }

            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, ProductImageEvents.DeleteProductImagesEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing delete event: " + e.getMessage());
            return null;
        }
    }

    /**
     * Traite la suppression des images
     */
    private void processImageDeletion(ProductImageEvents.DeleteProductImagesEvent event) {
        List<ProductImageEvents.DeletedImage> deletedImages = new ArrayList<>();
        List<String> failedDeletions = new ArrayList<>();

        System.out.println("🗑️ Processing deletion of " + event.getMediaIds().size() + " images");

        for (String mediaId : event.getMediaIds()) {
            try {
                System.out.println("🔍 Processing deletion of media ID: " + mediaId);

                ProductImageEvents.DeletedImage deletedImage = deleteSingleImage(mediaId);

                if (deletedImage != null) {
                    deletedImages.add(deletedImage);
                    System.out.println("✅ Successfully deleted image: " + mediaId + " (" + deletedImage.getOriginalFilename() + ")");
                } else {
                    failedDeletions.add(mediaId);
                    System.err.println("❌ Failed to delete image: " + mediaId);
                }

            } catch (Exception e) {
                System.err.println("❌ Error deleting image " + mediaId + ": " + e.getMessage());
                failedDeletions.add(mediaId);
            }
        }

        // Envoyer la réponse
        if (!deletedImages.isEmpty() || !failedDeletions.isEmpty()) {
            sendDeleteResponse(event, deletedImages, failedDeletions);
        }

        System.out.println("📊 Deletion summary:");
        System.out.println("   Successfully deleted: " + deletedImages.size());
        System.out.println("   Failed deletions: " + failedDeletions.size());
    }

    /**
     * Supprime une seule image (base de données + fichier)
     */
    private ProductImageEvents.DeletedImage deleteSingleImage(String mediaId) {
        try {
            // 1. Récupérer les informations du média en base
            Optional<Media> mediaOpt = mediaRepository.findById(mediaId);
            if (mediaOpt.isEmpty()) {
                System.err.println("⚠️ Media not found in database: " + mediaId);
                // Créer un résultat même si pas trouvé en base
                return ProductImageEvents.DeletedImage.builder()
                        .mediaId(mediaId)
                        .originalFilename("Unknown")
                        .filePath("Unknown")
                        .fileDeleted(false)
                        .dbRecordDeleted(false)
                        .build();
            }

            Media media = mediaOpt.get();
            System.out.println("📋 Found media in database:");
            System.out.println("   Original filename: " + media.getOriginalFilename());
            System.out.println("   File path: " + media.getImagePath());
            System.out.println("   Product ID: " + media.getProductId());

            // 2. Supprimer le fichier physique
            boolean fileDeleted = deletePhysicalFile(media.getImagePath());

            // 3. Supprimer l'enregistrement de la base de données
            boolean dbRecordDeleted = deleteFromDatabase(mediaId);

            // 4. Créer le résultat
            return ProductImageEvents.DeletedImage.builder()
                    .mediaId(mediaId)
                    .originalFilename(media.getOriginalFilename())
                    .filePath(media.getImagePath())
                    .fileDeleted(fileDeleted)
                    .dbRecordDeleted(dbRecordDeleted)
                    .build();

        } catch (Exception e) {
            System.err.println("❌ Error deleting single image " + mediaId + ": " + e.getMessage());

            // Retourner un résultat d'échec au lieu de null
            return ProductImageEvents.DeletedImage.builder()
                    .mediaId(mediaId)
                    .originalFilename("Error")
                    .filePath("Error")
                    .fileDeleted(false)
                    .dbRecordDeleted(false)
                    .build();
        }
    }

    /**
     * Supprime le fichier physique du disque
     */
    private boolean deletePhysicalFile(String filename) {
        try {
            if (filename == null || filename.trim().isEmpty()) {
                System.err.println("❌ Invalid filename provided for deletion");
                return false;
            }

            Path filePath = Paths.get(productStoragePath + filename);
            File file = filePath.toAbsolutePath().toFile();

            System.out.println("🗑️ Attempting to delete file: " + file.getAbsolutePath());

            if (!file.exists()) {
                System.out.println("⚠️ File does not exist: " + file.getAbsolutePath());
                return true; // Considérer comme succès si le fichier n'existe pas
            }

            if (!file.isFile()) {
                System.err.println("❌ Path is not a file: " + file.getAbsolutePath());
                return false;
            }

            // Vérifier les permissions avant suppression
            if (!file.canWrite()) {
                System.err.println("❌ No write permission for file: " + file.getAbsolutePath());
                return false;
            }

            boolean deleted = Files.deleteIfExists(filePath);

            if (deleted) {
                System.out.println("✅ File deleted successfully: " + file.getAbsolutePath());
            } else {
                System.err.println("❌ Failed to delete file: " + file.getAbsolutePath());
            }

            return deleted;

        } catch (Exception e) {
            System.err.println("❌ Error deleting physical file " + filename + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Supprime l'enregistrement de la base de données
     */
    private boolean deleteFromDatabase(String mediaId) {
        try {
            mediaRepository.deleteById(mediaId);

            // Vérifier que la suppression a fonctionné
            boolean exists = mediaRepository.existsById(mediaId);

            if (!exists) {
                System.out.println("✅ Database record deleted successfully: " + mediaId);
                return true;
            } else {
                System.err.println("❌ Database record still exists after deletion: " + mediaId);
                return false;
            }

        } catch (Exception e) {
            System.err.println("❌ Error deleting from database " + mediaId + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Envoie la réponse de suppression
     */
    private void sendDeleteResponse(ProductImageEvents.DeleteProductImagesEvent originalEvent,
                                    List<ProductImageEvents.DeletedImage> deletedImages,
                                    List<String> failedDeletions) {
        try {
            // Séparer les succès complets des échecs partiels
            List<ProductImageEvents.DeletedImage> successfulDeletions = deletedImages.stream()
                    .filter(img -> img.isFileDeleted() && img.isDbRecordDeleted())
                    .collect(Collectors.toList());

            List<ProductImageEvents.DeletedImage> partialFailures = deletedImages.stream()
                    .filter(img -> !img.isFileDeleted() || !img.isDbRecordDeleted())
                    .collect(Collectors.toList());

            if (failedDeletions.isEmpty() && partialFailures.isEmpty()) {
                // Succès complet
                ProductImageEvents.ProductImagesDeletedEvent successEvent =
                        ProductImageEvents.ProductImagesDeletedEvent.create(
                                originalEvent.getProductId(),
                                originalEvent.getUserId(),
                                originalEvent.getUserEmail(),
                                successfulDeletions,
                                failedDeletions
                        );

                kafkaTemplate.send(ProductImageEvents.PRODUCT_IMAGES_DELETED_TOPIC,
                        originalEvent.getProductId(), successEvent);

                System.out.println("✅ Sent success delete response for product: " + originalEvent.getProductId());

            } else {
                // Échec partiel ou total
                List<String> allFailures = new ArrayList<>(failedDeletions);
                partialFailures.forEach(img -> allFailures.add(img.getMediaId()));

                ProductImageEvents.ProductImagesDeleteFailedEvent failureEvent =
                        ProductImageEvents.ProductImagesDeleteFailedEvent.create(
                                originalEvent.getProductId(),
                                originalEvent.getUserId(),
                                originalEvent.getUserEmail(),
                                allFailures,
                                "PARTIAL_DELETE_FAILURE",
                                String.format("Failed to delete %d images, succeeded with %d images",
                                        allFailures.size(), successfulDeletions.size())
                        );

                kafkaTemplate.send(ProductImageEvents.PRODUCT_IMAGES_DELETE_FAILED_TOPIC,
                        originalEvent.getProductId(), failureEvent);

                System.err.println("❌ Sent failure delete response for product: " + originalEvent.getProductId());
            }

        } catch (Exception e) {
            System.err.println("❌ Error sending delete response: " + e.getMessage());
        }
    }
}