package com.ecommerce.productservice.service;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * Client pour communiquer avec Media Service depuis Product Service
 * Gère upload des images produits et la récupération d'infos
 */
@Service
public class MediaServiceClient {

    @Value("${app.media-service.base-url:http://localhost:8083}")
    private String mediaServiceBaseUrl;

    @Value("${app.media-service.public-url:https://localhost:8443/api}")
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
        private String originalFilename;
        private String contentType;
        private Long fileSize;
        private String imagePath;

        public MediaInfo() {}

        /**
         * Construit l'URL d'accès au média produit (via API Gateway)
         */
        public String buildAccessUrl(String publicBaseUrl) {
            if (imagePath == null || imagePath.isEmpty()) {
                return null;
            }
            // URL pour les images produits : /media/produits/{filename}
            return publicBaseUrl + "/media/produits/" + imagePath;
        }
    }

    /**
     * DTO pour la réponse d'upload
     */
    @Data
    public static class UploadResponse {
        private String mediaId;
        private String imageUrl;
        private String originalFilename;
        private String message;
        private boolean success;

        public UploadResponse() {}

        public UploadResponse(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    /**
     * Upload plusieurs images de produit vers Media Service
     */
    public List<UploadResponse> uploadProductImages(List<MultipartFile> images, String productId, String userId) {
        List<UploadResponse> responses = new ArrayList<>();

        if (images == null || images.isEmpty()) {
            return responses;
        }

        System.out.println("📸 Uploading " + images.size() + " images for product: " + productId);

        for (int i = 0; i < images.size(); i++) {
            MultipartFile image = images.get(i);
            if (image != null && !image.isEmpty()) {
                System.out.println("📷 Uploading image " + (i + 1) + ": " + image.getOriginalFilename());
                UploadResponse response = uploadSingleProductImage(image, productId, userId);
                responses.add(response);
            }
        }

        return responses;
    }

    /**
     * Upload une seule image de produit
     */
    private UploadResponse uploadSingleProductImage(MultipartFile image, String productId, String userId) {
        try {
            String url = mediaServiceBaseUrl + "/media/upload/product";

            // Créer les headers avec authentification
            HttpHeaders headers = createAuthHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            // Créer le body multipart
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();

            // Ajouter le fichier
            ByteArrayResource fileResource = new ByteArrayResource(image.getBytes()) {
                @Override
                public String getFilename() {
                    return image.getOriginalFilename();
                }
            };

            body.add("image", fileResource);
            body.add("productId", productId);
            body.add("userId", userId);

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            System.out.println("📤 Sending upload request to: " + url);
            System.out.println("📋 File: " + image.getOriginalFilename() + " (" + image.getSize() + " bytes)");

            ResponseEntity<UploadResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    UploadResponse.class
            );

            UploadResponse uploadResponse = response.getBody();
            if (uploadResponse != null && uploadResponse.isSuccess()) {
                System.out.println("✅ Image uploaded successfully: " + uploadResponse.getImageUrl());
                return uploadResponse;
            } else {
                System.err.println("❌ Upload failed: " + (uploadResponse != null ? uploadResponse.getMessage() : "Unknown error"));
                return new UploadResponse(false, "Upload failed");
            }

        } catch (Exception e) {
            System.err.println("❌ Error uploading image " + image.getOriginalFilename() + ": " + e.getMessage());
            return new UploadResponse(false, "Upload error: " + e.getMessage());
        }
    }

    /**
     * Récupère les informations d'un média par son ID
     */
    public MediaInfo getMediaInfo(String mediaId) {
        if (mediaId == null || mediaId.isEmpty()) {
            return null;
        }

        try {
            String url = mediaServiceBaseUrl + "/media/info/" + mediaId;

            System.out.println("🔍 Fetching media info from: " + url);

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
            return null;
        }
    }

    /**
     * Construit l'URL d'accès à une image produit via son ID
     */
    public String buildProductImageUrl(String mediaId) {
        MediaInfo mediaInfo = getMediaInfo(mediaId);
        if (mediaInfo != null) {
            // Pour les images produits, utiliser /media/produits/ au lieu de /media/avatars/
            String imageUrl = mediaServicePublicUrl + "/media/produits/" + mediaInfo.getImagePath();
            System.out.println("🔗 Built product image URL: " + imageUrl);
            return imageUrl;
        }
        return null;
    }

    /**
     * Construit les URLs pour une liste d'IDs de médias produits
     */
    public List<String> buildProductImageUrls(List<String> mediaIds) {
        List<String> urls = new ArrayList<>();

        if (mediaIds == null || mediaIds.isEmpty()) {
            return urls;
        }

        for (String mediaId : mediaIds) {
            String url = buildProductImageUrl(mediaId);
            if (url != null) {
                urls.add(url);
            }
        }

        return urls;
    }

    /**
     * Crée les headers nécessaires pour l'authentification avec Media Service
     */
    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", gatewaySecret);
        headers.set("Accept", "application/json");
        return headers;
    }
}