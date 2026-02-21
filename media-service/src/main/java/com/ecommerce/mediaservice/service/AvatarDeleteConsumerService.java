package com.ecommerce.mediaservice.service;

import com.ecommerce.mediaservice.event.AvatarEvents;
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
import java.util.Map;
import java.util.Optional;

/**
 * Service Consumer Kafka pour supprimer les avatars
 */
@Service
public class AvatarDeleteConsumerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MediaRepository mediaRepository;
    private final ObjectMapper objectMapper;

    @Value("${app.storage.avatars.path:uploads/avatars/}")
    private String avatarStoragePath;

    public AvatarDeleteConsumerService(KafkaTemplate<String, Object> kafkaTemplate,
                                       MediaRepository mediaRepository, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.mediaRepository = mediaRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = AvatarEvents.DELETE_AVATAR_TOPIC, groupId = "media-service-group")
    public void handleDeleteAvatar(ConsumerRecord<String, Object> record, Acknowledgment acknowledgment) {

        System.out.println("🗑️ Received avatar deletion request");
        System.out.println("Key: " + record.key());

        try {
            AvatarEvents.DeleteAvatarEvent event = deserializeDeleteEvent(record.value());

            if (event == null) {
                System.err.println("❌ Failed to deserialize avatar delete event");
                acknowledgment.acknowledge();
                return;
            }

            System.out.println("📋 Avatar delete event details:");
            System.out.println("   User: " + event.getUserEmail());
            System.out.println("   Media ID: " + event.getMediaId());
            System.out.println("   Reason: " + event.getReason());

            processAvatarDeletion(event);
            acknowledgment.acknowledge();

            System.out.println("✅ Avatar delete request processed successfully");

        } catch (Exception e) {
            System.err.println("❌ Failed to process avatar deletion: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     * Désérialise l'événement de suppression d'avatar
     */
    private AvatarEvents.DeleteAvatarEvent deserializeDeleteEvent(Object value) {
        try {
            if (value instanceof AvatarEvents.DeleteAvatarEvent) {
                return (AvatarEvents.DeleteAvatarEvent) value;
            }

            if (value instanceof Map) {
                return objectMapper.convertValue(value, AvatarEvents.DeleteAvatarEvent.class);
            }

            if (value instanceof String) {
                return objectMapper.readValue((String) value, AvatarEvents.DeleteAvatarEvent.class);
            }

            Map<String, Object> mapValue = objectMapper.convertValue(value, Map.class);
            return objectMapper.convertValue(mapValue, AvatarEvents.DeleteAvatarEvent.class);

        } catch (Exception e) {
            System.err.println("❌ Error deserializing avatar delete event: " + e.getMessage());
            return null;
        }
    }

    /**
     * Traite la suppression de l'avatar
     */
    private void processAvatarDeletion(AvatarEvents.DeleteAvatarEvent event) {
        try {
            System.out.println("🗑️ Processing avatar deletion for media ID: " + event.getMediaId());

            AvatarEvents.AvatarDeletedEvent result = deleteSingleAvatar(event.getMediaId(), event);

            if (result != null) {
                // Envoyer la confirmation de suppression
                kafkaTemplate.send(AvatarEvents.AVATAR_DELETED_TOPIC, event.getUserId(), result);
                System.out.println("✅ Avatar deletion completed successfully");
            } else {
                // Envoyer l'échec de suppression
                AvatarEvents.AvatarDeleteFailedEvent failEvent =
                        AvatarEvents.AvatarDeleteFailedEvent.create(
                                event.getUserId(),
                                event.getUserEmail(),
                                event.getMediaId(),
                                "DELETION_FAILED",
                                "Could not delete avatar"
                        );

                kafkaTemplate.send(AvatarEvents.AVATAR_DELETE_FAILED_TOPIC, event.getUserId(), failEvent);
                System.err.println("❌ Avatar deletion failed");
            }

        } catch (Exception e) {
            System.err.println("❌ Error processing avatar deletion: " + e.getMessage());
        }
    }

    /**
     * Supprime un seul avatar (base de données + fichier)
     */
    private AvatarEvents.AvatarDeletedEvent deleteSingleAvatar(String mediaId, AvatarEvents.DeleteAvatarEvent event) {
        try {
            // 1. Récupérer les informations du média en base
            Optional<Media> mediaOpt = mediaRepository.findById(mediaId);
            if (mediaOpt.isEmpty()) {
                System.err.println("⚠️ Avatar media not found in database: " + mediaId);
                return null;
            }

            Media media = mediaOpt.get();
            System.out.println("📋 Found avatar media in database:");
            System.out.println("   Original filename: " + media.getOriginalFilename());
            System.out.println("   File path: " + media.getImagePath());

            // 2. Supprimer le fichier physique
            boolean fileDeleted = deletePhysicalAvatarFile(media.getImagePath());

            // 3. Supprimer l'enregistrement de la base de données
            boolean dbRecordDeleted = deleteFromDatabase(mediaId);

            // 4. Créer le résultat
            return AvatarEvents.AvatarDeletedEvent.create(
                    event.getUserId(),
                    event.getUserEmail(),
                    mediaId,
                    media.getOriginalFilename(),
                    fileDeleted,
                    dbRecordDeleted
            );

        } catch (Exception e) {
            System.err.println("❌ Error deleting avatar " + mediaId + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Supprime le fichier avatar physique du disque
     */
    private boolean deletePhysicalAvatarFile(String filename) {
        try {
            if (filename == null || filename.trim().isEmpty()) {
                System.err.println("❌ Invalid avatar filename provided for deletion");
                return false;
            }

            Path filePath = Paths.get(avatarStoragePath + filename);
            File file = filePath.toAbsolutePath().toFile();

            System.out.println("🗑️ Attempting to delete avatar file: " + file.getAbsolutePath());

            if (!file.exists()) {
                System.out.println("⚠️ Avatar file does not exist: " + file.getAbsolutePath());
                return true; // Considérer comme succès si le fichier n'existe pas
            }

            boolean deleted = Files.deleteIfExists(filePath);

            if (deleted) {
                System.out.println("✅ Avatar file deleted successfully: " + file.getAbsolutePath());
            } else {
                System.err.println("❌ Failed to delete avatar file: " + file.getAbsolutePath());
            }

            return deleted;

        } catch (Exception e) {
            System.err.println("❌ Error deleting physical avatar file " + filename + ": " + e.getMessage());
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
                System.out.println("✅ Avatar database record deleted successfully: " + mediaId);
                return true;
            } else {
                System.err.println("❌ Avatar database record still exists after deletion: " + mediaId);
                return false;
            }

        } catch (Exception e) {
            System.err.println("❌ Error deleting avatar from database " + mediaId + ": " + e.getMessage());
            return false;
        }
    }
}