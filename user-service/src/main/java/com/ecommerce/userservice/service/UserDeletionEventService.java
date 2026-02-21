package com.ecommerce.userservice.service;

import com.ecommerce.userservice.event.UserDeletionEvents;
import com.ecommerce.userservice.model.User;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Service pour gérer les événements de suppression d'utilisateur
 */
@Service
public class UserDeletionEventService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public UserDeletionEventService(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Envoie un événement de suppression d'utilisateur
     */
    public void sendUserDeletedEvent(User user, String reason) {
        try {
            System.out.println("📤 Sending user deletion event for: " + user.getEmail());

            UserDeletionEvents.UserDeletedEvent event =
                    UserDeletionEvents.UserDeletedEvent.create(
                            user.getId(),
                            user.getEmail(),
                            user.getName(),
                            user.getRole().toString(),
                            reason
                    );

            kafkaTemplate.send(UserDeletionEvents.USER_DELETED_TOPIC, user.getId(), event);

            System.out.println("✅ User deletion event sent for: " + user.getEmail());
            System.out.println("   Event ID: " + event.getEventId());
            System.out.println("   User Role: " + event.getUserRole());
            System.out.println("   Reason: " + event.getReason());

        } catch (Exception e) {
            System.err.println("❌ Error sending user deletion event: " + e.getMessage());
            // Ne pas faire échouer la suppression de l'utilisateur
        }
    }
}