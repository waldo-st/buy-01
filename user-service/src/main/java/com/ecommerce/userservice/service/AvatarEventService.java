package com.ecommerce.userservice.service;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.userservice.event.AvatarEvents;

/**
 * Service pour gérer les événements d'avatar via Kafka
 * Version mise à jour avec Consumer de réponse
 */
@Service
public class AvatarEventService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private final AvatarResponseConsumerService workingAvatarResponseConsumerService;

    private final TempStorageService tempStorageService;

    public AvatarEventService(KafkaTemplate<String, Object> kafkaTemplate,
            AvatarResponseConsumerService workingAvatarResponseConsumerService, TempStorageService tempStorageService) {
        this.kafkaTemplate = kafkaTemplate;
        this.workingAvatarResponseConsumerService = workingAvatarResponseConsumerService;
        this.tempStorageService = tempStorageService;
    }

    /**
     * Traite un avatar en l'envoyant au Media Service et attend la réponse
     */
    public AvatarResult processAvatar(String tempUserId, String userEmail, MultipartFile avatarFile) {
        try {
            System.out.println("📸 Sending avatar processing request for user: " + userEmail);

            // 1. Validation
            if (avatarFile == null || avatarFile.isEmpty()) {
                return new AvatarResult(false, null, "Avatar file is empty");
            }
            
            //Sauvegarder le fichier temporairement
            String tempFilePath = tempStorageService.saveTempFile(avatarFile, tempUserId);

            // 2. Enregistrer la demande en attente
            workingAvatarResponseConsumerService.registerPendingRequest(tempUserId);

            // 3. Créer l'événement
            AvatarEvents.ProcessAvatarEvent event = AvatarEvents.ProcessAvatarEvent.create(
                    tempUserId,
                    userEmail,
                    avatarFile.getOriginalFilename(),
                    avatarFile.getContentType(),
                    avatarFile.getSize(),
                    tempFilePath
                    // avatarFile.getBytes()
            );

            System.out.println("Event ID: " + event.getEventId());
            System.out.println("File info: " + event.getOriginalFilename() + " (" + event.getFileSize() + " bytes)");

            // 4. Envoyer l'événement
            kafkaTemplate.send(AvatarEvents.PROCESS_AVATAR_TOPIC, tempUserId, event);
            System.out.println("📤 Avatar processing event sent to Kafka");

            // 5. Attendre la réponse avec timeout de 15 secondes
            AvatarResponseConsumerService.AvatarProcessingResult result =
                    workingAvatarResponseConsumerService.waitForResponse(tempUserId, 15);

            if (result.isSuccess()) {
                System.out.println("✅ Avatar processing completed: " + result.getAvatarUrl());
                return new AvatarResult(true, result.getAvatarUrl(), null);
            } else {
                System.err.println("❌ Avatar processing failed: " + result.getErrorMessage());
                return new AvatarResult(false, null, result.getErrorMessage());
            }

        } catch (Exception e) {
            System.err.println("❌ Avatar processing error: " + e.getMessage());

            return new AvatarResult(false, null, "Avatar processing error: " + e.getMessage());
        }
    }

    /**
     * Classe pour encapsuler le résultat du traitement d'avatar
     */

    public static class AvatarResult {
        private final boolean success;
        private final String avatarUrl;
        private final String errorMessage;

        public AvatarResult(boolean success, String avatarUrl, String errorMessage) {
            this.success = success;
            this.avatarUrl = avatarUrl;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getAvatarUrl() {
            return avatarUrl;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        @Override
        public String toString() {
            return "AvatarResult{" +
                    "success=" + success +
                    ", avatarUrl='" + avatarUrl + '\'' +
                    ", errorMessage='" + errorMessage + '\'' +
                    '}';
        }
    }
}