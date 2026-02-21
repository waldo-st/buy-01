package com.ecommerce.userservice.event;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Events Kafka pour la communication entre User Service et Media Service
 * concernant le traitement des avatars
 */
public class AvatarEvents {

    /**
     * Event envoyé par User Service vers Media Service
     * pour demander le traitement d'un avatar
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProcessAvatarEvent {
        private String eventId;           // ID unique event
        private String tempUserId;        // ID temporaire de l'utilisateur
        private String userEmail;         // Email pour tracking
        private String originalFilename;  // Nom original du fichier
        private String contentType;       // Type MIME
        private Long fileSize;           // Taille en bytes
        private String tempFilePath;      // Chemin absolue de l'avatar
        private LocalDateTime timestamp; // Timestamp event

        public static ProcessAvatarEvent create(String tempUserId, String userEmail,
                                                String filename, String contentType,
                                                Long fileSize, String path) {
            return ProcessAvatarEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempUserId(tempUserId)
                    .userEmail(userEmail)
                    .originalFilename(filename)
                    .contentType(contentType)
                    .fileSize(fileSize)
                    .tempFilePath(path)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event pour demander la suppression d'un avatar
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeleteAvatarEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private String mediaId;           // ID du média à supprimer
        private String reason;            // Raison de la suppression
        private LocalDateTime timestamp;

        public static DeleteAvatarEvent create(String userId, String userEmail,
                                               String mediaId, String reason) {
            return DeleteAvatarEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .mediaId(mediaId)
                    .reason(reason)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event de confirmation de suppression d'avatar
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AvatarDeletedEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private String mediaId;
        private String originalFilename;
        private boolean fileDeleted;      // Fichier supprimé du disque
        private boolean dbRecordDeleted;  // Enregistrement supprimé de la DB
        private LocalDateTime timestamp;

        public static AvatarDeletedEvent create(String userId, String userEmail,
                                                String mediaId, String originalFilename,
                                                boolean fileDeleted, boolean dbRecordDeleted) {
            return AvatarDeletedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .mediaId(mediaId)
                    .originalFilename(originalFilename)
                    .fileDeleted(fileDeleted)
                    .dbRecordDeleted(dbRecordDeleted)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    /**
     * Event d'échec de suppression d'avatar
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AvatarDeleteFailedEvent {
        private String eventId;
        private String userId;
        private String userEmail;
        private String mediaId;
        private String errorCode;
        private String errorMessage;
        private LocalDateTime timestamp;

        public static AvatarDeleteFailedEvent create(String userId, String userEmail,
                                                     String mediaId, String errorCode, String errorMessage) {
            return AvatarDeleteFailedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .userId(userId)
                    .userEmail(userEmail)
                    .mediaId(mediaId)
                    .errorCode(errorCode)
                    .errorMessage(errorMessage)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    // Constants pour les topics Kafka
    public static final String PROCESS_AVATAR_TOPIC = "user-avatar-process";
    public static final String DELETE_AVATAR_TOPIC = "user-avatar-delete";
    public static final String AVATAR_DELETED_TOPIC = "user-avatar-deleted";
    public static final String AVATAR_DELETE_FAILED_TOPIC = "user-avatar-delete-failed";
}