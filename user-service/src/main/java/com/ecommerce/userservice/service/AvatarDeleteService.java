package com.ecommerce.userservice.service;

import com.ecommerce.userservice.event.AvatarEvents;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Service pour gérer la suppression d'avatars via Kafka
 */
@Service
public class AvatarDeleteService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AvatarDeleteService(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Supprime un avatar de manière asynchrone
     */
    public void deleteAvatar(String userId, String userEmail, String mediaId, String reason) {
        if (mediaId == null || mediaId.trim().isEmpty()) {
            System.out.println("⚠️ No avatar to delete for user: " + userEmail);
            return;
        }

        try {
            System.out.println("🗑️ Requesting avatar deletion for user: " + userEmail);
            System.out.println("📋 Media ID: " + mediaId);
            System.out.println("📝 Reason: " + reason);

            // Créer l'événement de suppression
            AvatarEvents.DeleteAvatarEvent event =
                    AvatarEvents.DeleteAvatarEvent.create(userId, userEmail, mediaId, reason);

            // Envoyer l'événement
            kafkaTemplate.send(AvatarEvents.DELETE_AVATAR_TOPIC, userId, event);

            System.out.println("✅ Avatar delete request sent to Kafka for user: " + userEmail);

        } catch (Exception e) {
            System.err.println("❌ Error sending avatar delete request: " + e.getMessage());
            // Ne pas faire échouer l'opération principale (suppression utilisateur)
        }
    }

    /**
     * Supprime un avatar lors de la suppression d'utilisateur
     */
    public void deleteUserAvatar(String userId, String userEmail, String mediaId) {
        deleteAvatar(userId, userEmail, mediaId, "User account deletion");
    }

    /**
     * Supprime un avatar lors de la mise à jour de profil
     */
    public void deleteProfileAvatar(String userId, String userEmail, String mediaId) {
        deleteAvatar(userId, userEmail, mediaId, "Profile update - avatar removal");
    }
}