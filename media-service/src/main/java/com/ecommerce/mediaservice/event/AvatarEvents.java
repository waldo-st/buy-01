package com.ecommerce.mediaservice.event;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Events Kafka pour la communication entre User Service et Media Service
 */
public class AvatarEvents {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProcessAvatarEvent {
        private String eventId;
        private String tempUserId;
        private String userEmail;
        private String originalFilename;
        private String contentType;
        private Long fileSize;
        private String tempFilePath;
        private LocalDateTime timestamp;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AvatarProcessedEvent {
        private String eventId;
        private String tempUserId;
        private String userEmail;
        private String mediaId;
        private String avatarUrl;
        private String thumbnailUrl;
        private LocalDateTime timestamp;

        public static AvatarProcessedEvent create(String tempUserId, String userEmail,
                                                  String mediaId, String avatarUrl) {
            return AvatarProcessedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempUserId(tempUserId)
                    .userEmail(userEmail)
                    .mediaId(mediaId)
                    .avatarUrl(avatarUrl)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AvatarFailedEvent {
        private String eventId;
        private String tempUserId;
        private String userEmail;
        private String errorCode;
        private String errorMessage;
        private LocalDateTime timestamp;

        public static AvatarFailedEvent create(String tempUserId, String userEmail,
                                               String errorCode, String errorMessage) {
            return AvatarFailedEvent.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .tempUserId(tempUserId)
                    .userEmail(userEmail)
                    .errorCode(errorCode)
                    .errorMessage(errorMessage)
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
    public static final String AVATAR_PROCESSED_TOPIC = "user-avatar-processed";
    public static final String AVATAR_FAILED_TOPIC = "user-avatar-failed";
    public static final String DELETE_AVATAR_TOPIC = "user-avatar-delete";
    public static final String AVATAR_DELETED_TOPIC = "user-avatar-deleted";
    public static final String AVATAR_DELETE_FAILED_TOPIC = "user-avatar-delete-failed";
}