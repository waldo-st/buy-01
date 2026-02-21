package com.ecommerce.userservice.service;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

/**
 *  Client pour communiquer avec Media Service avec headers de sécurité
 * Récupère les infos des médias via l'API avec authentification
 */
@Service
public class MediaServiceClient {

    @Value("${app.media-service.base-url:http://localhost:8083}")
    private String mediaServiceBaseUrl;

    @Value("${app.media-service.public-url:http://localhost:8080/api}")
    private String mediaServicePublicUrl;

    @Value("${gateway.security.secret}")
    private String gatewaySecret;

    private final RestTemplate restTemplate;

    public MediaServiceClient() {
        this.restTemplate = new RestTemplate();
    }

    /**
     * DTO pour les informations de média
     */
    @Data
    public static class MediaInfo {
        @Setter
        @Getter
        private String id;
        @Getter
        private String originalFilename;
        private String imagePath;

        // Constructeurs, getters, setters
        public MediaInfo() {}

        /**
         *  Construit l'URL d'accès au média (via API Gateway)
         */
        public String buildAccessUrl(String publicBaseUrl) {
            if (imagePath == null || imagePath.isEmpty()) {
                return null;
            }
            //  Utiliser l'URL publique (via API Gateway) au lieu de l'URL interne
            return publicBaseUrl + "/media/avatars/" + imagePath;
        }
    }

    /**
     *  Crée les headers nécessaires pour l'authentification avec Media Service
     */
    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", gatewaySecret);
        headers.set("Content-Type", "application/json");
        return headers;
    }

    /**
     *  Récupère les informations d'un média par son ID avec authentification
     */
    public MediaInfo getMediaInfo(String mediaId) {
        if (mediaId == null || mediaId.isEmpty()) {
            return null;
        }

        try {
            String url = mediaServiceBaseUrl + "/media/info/" + mediaId;

            System.out.println("🔍 Fetching media info from: " + url);
            System.out.println("🔑 Using gateway secret: " + (gatewaySecret != null ? gatewaySecret.substring(0, Math.min(5, gatewaySecret.length())) + "..." : "NULL"));

            // ✅ Créer la requête avec headers d'authentification
            HttpHeaders headers = createAuthHeaders();
            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            ResponseEntity<MediaInfo> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    requestEntity,
                    MediaInfo.class
            );

            MediaInfo mediaInfo = response.getBody();

            if (mediaInfo != null) {
                System.out.println("✅ Retrieved media info: " + mediaInfo.getOriginalFilename());
            } else {
                System.out.println("❌ No media found for ID: " + mediaId);
            }

            return mediaInfo;

        } catch (RestClientException e) {
            System.err.println("❌ Error fetching media info for ID " + mediaId + ": " + e.getMessage());

            // Détail de l'erreur pour debug
            if (e.getMessage().contains("403")) {
                System.err.println("🚨 Security error: Media Service rejected the request (403 Forbidden)");
                System.err.println("💡 Verify gateway.security.secret configuration");
                System.err.println("🔧 Current secret configured: " + (gatewaySecret != null ? "YES (length: " + gatewaySecret.length() + ")" : "NO"));
            } else if (e.getMessage().contains("404")) {
                System.err.println("📭 Media not found (404) - Check if /media/info endpoint exists");
            } else if (e.getMessage().contains("500")) {
                System.err.println("💥 Media Service internal error (500)");
            }

            return null;
        }
    }

    /**
     *  Construit l'URL d'accès à un avatar via son ID (URL publique)
     */
    public String buildAvatarUrl(String mediaId) {
        MediaInfo mediaInfo = getMediaInfo(mediaId);
        if (mediaInfo != null) {
            //  Utiliser l'URL publique au lieu de l'URL interne
            String avatarUrl = mediaInfo.buildAccessUrl(mediaServicePublicUrl);
            System.out.println("🔗 Built public avatar URL: " + avatarUrl);
            return avatarUrl;
        }
        return null;
    }


}