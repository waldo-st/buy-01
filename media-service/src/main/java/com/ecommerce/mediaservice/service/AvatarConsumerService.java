package com.ecommerce.mediaservice.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import com.ecommerce.mediaservice.event.AvatarEvents;
import com.ecommerce.mediaservice.model.Media;
import com.ecommerce.mediaservice.repository.MediaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * Service Consumer Kafka pour traiter les avatars
 */
@Service
@Slf4j
public class AvatarConsumerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private final MediaRepository mediaRepository;

    private final ObjectMapper objectMapper;

    private final TempStorageService tempStorageService;

    // ✅ Configuration externalisée
    @Value("${app.storage.avatars.path:uploads/avatars/}")
    private String avatarStoragePath;

    @Value("${app.storage.avatars.base-url:http://localhost:8080/api/media/avatars/}")
    private String baseUrl;

    public AvatarConsumerService(KafkaTemplate<String, Object> kafkaTemplate, MediaRepository mediaRepository,
            ObjectMapper objectMapper, TempStorageService tempStorageService) {
        this.kafkaTemplate = kafkaTemplate;
        this.mediaRepository = mediaRepository;
        this.objectMapper = objectMapper;
        this.tempStorageService = tempStorageService;
    }

    @KafkaListener(topics = AvatarEvents.PROCESS_AVATAR_TOPIC, groupId = "media-service-group")
    public void processAvatar(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        System.out.println("📸 Received avatar processing request");
        System.out.println("Key: " + record.key());

        try {
            AvatarEvents.ProcessAvatarEvent event = deserializeEvent(record.value());

            if (event == null) {
                System.err.println("❌ Failed to deserialize event");
                acknowledgment.acknowledge();
                return;
            }

            System.out.println("Event ID: " + event.getEventId());
            System.out.println("User: " + event.getUserEmail());
            System.out.println("File: " + event.getOriginalFilename() + " (" + event.getFileSize() + " bytes)");

            processAvatarInternal(event);
            acknowledgment.acknowledge();
            System.out.println("✅ Message acknowledged successfully");

        } catch (Exception e) {
            System.err.println("❌ Failed to process avatar: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    private AvatarEvents.ProcessAvatarEvent deserializeEvent(Object value) {
        try {
            if (value instanceof AvatarEvents.ProcessAvatarEvent) {
                return (AvatarEvents.ProcessAvatarEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, AvatarEvents.ProcessAvatarEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, AvatarEvents.ProcessAvatarEvent.class);
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, AvatarEvents.ProcessAvatarEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing event: " + e.getMessage());
            return null;
        }
    }

    private void processAvatarInternal(AvatarEvents.ProcessAvatarEvent event) {
        try {

            // 1. 🔥 UTILISER TempStorageService pour récupérer le fichier
            File tempFile = this.tempStorageService.getTempFile(event.getTempFilePath());

            // 2.producerFactory Lire le contenu du fichier
            byte[] fileData = Files.readAllBytes(tempFile.toPath());

            // 3. Validation
            if (!isValidAvatarData(event, fileData)) {
                sendFailureEvent(event, "INVALID_DATA", "Invalid avatar data or format");
                this.tempStorageService.deleteTempFile(event.getTempFilePath());
                return;
            }

            // 4. Créer le répertoire
            createStorageDirectory();

            // 5. Générer nom de fichier
            String fileExtension = getFileExtension(event.getContentType());
            String fileName = generateUniqueFileName(event.getTempUserId(), fileExtension);

            // 6. Construire le chemin complet pour la sauvegarde
            Path filePath = Paths.get(avatarStoragePath + fileName);
            File absoluteFile = filePath.toAbsolutePath().toFile();

            System.out.println("📁 Saving avatar to: " + absoluteFile.getAbsolutePath());

            // 7. Sauvegarder le fichier
            Files.write(filePath, fileData);

            System.out.println("✅ File saved successfully");

            // ✅ 8. IMPORTANT : Stocker seulement le nom du fichier en base
            Media media = createMediaRecord(event, fileName);
            Media savedMedia = mediaRepository.save(media);

            System.out.println("💾 Media saved to database with ID: " + savedMedia.getId());
            System.out.println("🗂️ Stored filename in DB: " + savedMedia.getImagePath());

            // 9. Générer l'URL d'accès
            String avatarUrl = baseUrl + fileName;

            // 10. Envoyer event de succès
            sendSuccessEvent(event, savedMedia.getId(), avatarUrl);

            System.out.println("✅ Avatar processed successfully: " + avatarUrl);
            this.tempStorageService.deleteTempFile(event.getTempFilePath());

        } catch (Exception e) {
            System.err.println("❌ Failed to process avatar: " + e.getMessage());
            sendFailureEvent(event, "PROCESSING_ERROR", "Failed to process avatar: " + e.getMessage());
            this.tempStorageService.deleteTempFile(event.getTempFilePath());
        }
    }

    /**
     * Création du Média avec seulement le nom du fichier
     */
    private Media createMediaRecord(AvatarEvents.ProcessAvatarEvent event, String fileName) {
        return Media.builder()
                .imagePath(fileName) // ✅ Seulement le nom du fichier !
                .productId("USER_AVATAR")
                .originalFilename(event.getOriginalFilename())
                .fileSize(event.getFileSize())
                .contentType(event.getContentType())
                .uploadedBy(event.getTempUserId())
                .createdAt(LocalDateTime.now())
                .build();
    }

    private void createStorageDirectory() throws IOException {
        Path storagePath = Paths.get(avatarStoragePath);
        File absoluteDir = storagePath.toAbsolutePath().toFile();

        System.out.println("📁 Storage configuration:");
        System.out.println("   Configured path: " + avatarStoragePath);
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

    // Méthodes utilitaires inchangées...
    private boolean isValidAvatarData(AvatarEvents.ProcessAvatarEvent event, byte[] data) {
        if (data == null || data.length == 0) {
            return false;
        }
        if (event.getFileSize() > 2 * 1024 * 1024) {
            log.warn("❌ La taille de l'avatar est supérieur 2Mo...");
            return false;
        }
        return isValidImageType(event.getContentType());
    }

    private boolean isValidImageType(String contentType) {
        return contentType != null && (contentType.equals("image/jpeg") ||
                contentType.equals("image/jpg") ||
                contentType.equals("image/png") ||
                contentType.equals("image/gif") ||
                contentType.equals("image/webp"));
    }

    private String generateUniqueFileName(String tempUserId, String extension) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        return String.format("avatar_%s_%s_%s.%s", tempUserId, timestamp, uniqueId, extension);
    }

    private String getFileExtension(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/jpg" -> "jpg"; // NO SONAR
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
    }

    private void sendSuccessEvent(AvatarEvents.ProcessAvatarEvent originalEvent, String mediaId, String avatarUrl) {
        AvatarEvents.AvatarProcessedEvent successEvent = AvatarEvents.AvatarProcessedEvent.create(
                originalEvent.getTempUserId(),
                originalEvent.getUserEmail(),
                mediaId,
                avatarUrl);

        kafkaTemplate.send(AvatarEvents.AVATAR_PROCESSED_TOPIC, originalEvent.getTempUserId(), successEvent);
        System.out.println("✅ Sent success event for user: " + originalEvent.getUserEmail());
    }

    private void sendFailureEvent(AvatarEvents.ProcessAvatarEvent originalEvent, String errorCode,
            String errorMessage) {
        AvatarEvents.AvatarFailedEvent failureEvent = AvatarEvents.AvatarFailedEvent.create(
                originalEvent.getTempUserId(),
                originalEvent.getUserEmail(),
                errorCode,
                errorMessage);

        kafkaTemplate.send(AvatarEvents.AVATAR_FAILED_TOPIC, originalEvent.getTempUserId(), failureEvent);
        log.error("❌ Sent failure event for user: " + originalEvent.getUserEmail());
    }
}