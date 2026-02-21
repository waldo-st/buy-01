package com.ecommerce.userservice.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;

import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Service responsable de la consommation et du traitement des messages de réponse avatar provenant des topics Kafka.
 */
@Service
public class AvatarResponseConsumerService {

    private final UserRepository userRepository;

    private final ObjectMapper objectMapper;

    // Map pour stocker les latches en attente de réponse
    private final Map<String, CountDownLatch> pendingRequests = new ConcurrentHashMap<>();
    private final Map<String, AvatarProcessingResult> results = new ConcurrentHashMap<>();

    public AvatarResponseConsumerService(UserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = {"user-avatar-processed", "user-avatar-failed"},
            groupId = "user-service-group",
            containerFactory = "stringKafkaListenerContainerFactory"
    )
    public void handleAvatarResponse(String message, Acknowledgment acknowledgment) {
        System.out.println("📨 Received avatar response message");
        System.out.println("📄 Raw message: " + message);

        try {
            if (message.contains("avatarUrl")) {
                handleSuccessMessage(message);
            } else if (message.contains("errorMessage")) {
                handleErrorMessage(message);
            } else {
                System.out.println("⚠️ Unknown message format: " + message);
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            System.err.println("❌ Error processing avatar response: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    /**
     *  Traite un message de succès
     */
    private void handleSuccessMessage(String message) {
        try {
            System.out.println("🎉 Processing SUCCESS message");

            // ✅ AMÉLIORATION : Utiliser ObjectMapper pour parser le JSON
            JsonNode jsonNode = objectMapper.readTree(message);

            String tempUserId = getJsonValue(jsonNode, "tempUserId");
            String avatarUrl = getJsonValue(jsonNode, "avatarUrl");
            String mediaId = getJsonValue(jsonNode, "mediaId");
            String userEmail = getJsonValue(jsonNode, "userEmail");

            System.out.println("📋 Extracted values:");
            System.out.println("   TempUserId: " + tempUserId);
            System.out.println("   AvatarUrl: " + avatarUrl);
            System.out.println("   MediaId: " + mediaId);
            System.out.println("   UserEmail: " + userEmail);

            if (tempUserId != null && avatarUrl != null && mediaId != null && userEmail != null) {
                System.out.println("✅ All required fields present, updating user...");

                // Mettre à jour l'utilisateur avec l'ID du média
                boolean updateSuccess = updateUserAvatar( mediaId, userEmail);

                if (updateSuccess) {
                    // Notifier le processus en attente
                    notifyPendingRequest(tempUserId, true, avatarUrl, null);
                } else {
                    notifyPendingRequest(tempUserId, false, null, "Failed to update user in database");
                }
            } else {
                System.err.println("❌ Missing required fields in message");
                if (tempUserId != null) {
                    notifyPendingRequest(tempUserId, false, null, "Missing required fields in success message");
                }
            }

        } catch (Exception e) {
            System.err.println("❌ Error handling success message: " + e.getMessage());
        }
    }

    private String getJsonValue(JsonNode jsonNode, String fieldName) {
        JsonNode field = jsonNode.get(fieldName);
        return field != null && !field.isNull() ? field.asText() : null;
    }

    /**
     * Traite un message d'erreur
     */
    private void handleErrorMessage(String message) {
        try {
            System.out.println("❌ Processing ERROR message");

            JsonNode jsonNode = objectMapper.readTree(message);
            String tempUserId = getJsonValue(jsonNode, "tempUserId");
            String errorMessage = getJsonValue(jsonNode, "errorMessage");
            String userEmail = getJsonValue(jsonNode, "userEmail");

            System.out.println("📋 Error details:");
            System.out.println("   TempUserId: " + tempUserId);
            System.out.println("   UserEmail: " + userEmail);
            System.out.println("   Error: " + errorMessage);

            if (tempUserId != null) {
                notifyPendingRequest(tempUserId, false, null, errorMessage);
            }

        } catch (Exception e) {
            System.err.println("❌ Error handling error message: " + e.getMessage());
        }
    }

    /**
     * Met à jour l'avatar de l'utilisateur
     */
    private boolean updateUserAvatar(String mediaId, String userEmail) {
        try {
            System.out.println("🔍 Looking for user with email: " + userEmail);

            User user = userRepository.findByEmail(userEmail).orElse(null);

            if (user != null) {
                System.out.println("👤 Found user: " + user.getId() + " - " + user.getName());
                System.out.println("📝 Current avatarMediaId: " + user.getAvatarMediaId());

                //  Sauvegarder l'ID du média
                user.setAvatarMediaId(mediaId);

                User savedUser = userRepository.save(user);

                System.out.println("✅ Updated user avatar in database:");
                System.out.println("   User ID: " + savedUser.getId());
                System.out.println("   Email: " + savedUser.getEmail());
                System.out.println("   Media ID: " + savedUser.getAvatarMediaId());
                System.out.println("   Has Avatar: " + savedUser.hasAvatar());

                //  VÉRIFICATION : Relire depuis la base pour confirmer
                User verifyUser = userRepository.findById(savedUser.getId()).orElse(null);
                if (verifyUser != null) {
                    System.out.println("🔍 Verification - avatarMediaId in DB: " + verifyUser.getAvatarMediaId());
                } else {
                    System.err.println("❌ Could not verify user update");
                }

                return true;

            } else {
                System.err.println("❌ User not found for email: " + userEmail);
                return false;
            }

        } catch (Exception e) {
            System.err.println("❌ Error updating user avatar: " + e.getMessage());
            return false;
        }
    }

    public void registerPendingRequest(String tempUserId) {
        CountDownLatch latch = new CountDownLatch(1);
        pendingRequests.put(tempUserId, latch);
        System.out.println("📝 Registered pending request for: " + tempUserId);
    }

    public AvatarProcessingResult waitForResponse(String tempUserId, long timeoutSeconds) {
        try {
            CountDownLatch latch = pendingRequests.get(tempUserId);
            if (latch == null) {
                return new AvatarProcessingResult(false, null, "No pending request found");
            }

            System.out.println("⏳ Waiting for response for tempUserId: " + tempUserId);
            boolean completed = latch.await(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS);

            if (completed) {
                System.out.println("✅ Response received for: " + tempUserId);
                return results.getOrDefault(tempUserId, new AvatarProcessingResult(false, null, "No result found"));
            } else {
                System.out.println("⏰ Timeout waiting for: " + tempUserId);
                return new AvatarProcessingResult(false, null, "Timeout waiting for avatar processing");
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new AvatarProcessingResult(false, null, "Interrupted while waiting for response");
        } finally {
            pendingRequests.remove(tempUserId);
            results.remove(tempUserId);
        }
    }

    private void notifyPendingRequest(String tempUserId, boolean success, String avatarUrl, String errorMessage) {
        results.put(tempUserId, new AvatarProcessingResult(success, avatarUrl, errorMessage));

        CountDownLatch latch = pendingRequests.get(tempUserId);
        if (latch != null) {
            latch.countDown();
            System.out.println("📢 Notified pending request for: " + tempUserId);
        } else {
            System.out.println("⚠️ No latch found for: " + tempUserId + " (may have timed out)");
        }
    }

    public static class AvatarProcessingResult {
        private final boolean success;
        private final String avatarUrl;
        private final String errorMessage;

        public AvatarProcessingResult(boolean success, String avatarUrl, String errorMessage) {
            this.success = success;
            this.avatarUrl = avatarUrl;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() { return success; }
        public String getAvatarUrl() { return avatarUrl; }
        public String getErrorMessage() { return errorMessage; }
    }
}