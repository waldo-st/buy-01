package com.ecommerce.productservice.service;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.util.Objects;

/**
 * Client pour communiquer avec User Service depuis Product Service
 */
@Service
public class UserServiceClient {

    @Value("${app.user-service.base-url:http://localhost:8084}")
    private String userServiceBaseUrl;

    @Value("${gateway.security.secret}")
    private String gatewaySecret;

    private final RestTemplate restTemplate;

    public UserServiceClient() {
        this.restTemplate = new RestTemplate();
    }

    /**
     * DTO pour les informations utilisateur simplifiées
     */
    @Data
    public static class UserInfo {
        private String id;
        private String name;
        private String email;
        private String role;
        private String avatar;

        /**
         * Obtient les informations formatées pour affichage
         */
        public String getFormattedInfo() {
            if (name != null && email != null) {
                return String.format("%s (%s)", name, email);
            } else if (name != null) {
                return name;
            } else return Objects.requireNonNullElse(email, "Utilisateur inconnu");
        }
    }

    /**
     * Récupère les informations d'un utilisateur par son ID - VERSION CORRIGÉE
     */
    public UserInfo getUserInfo(String userId) {
        if (userId == null || userId.isEmpty()) {
            System.out.println("⚠️ User ID is null or empty");
            return null;
        }

        try {
            // CORRECTION : Utiliser le bon endpoint
            String url = userServiceBaseUrl + "/users/info/" + userId;

            System.out.println("👤 Fetching user info from: " + url);
            System.out.println("🔑 Using gateway secret: " + (gatewaySecret != null ? gatewaySecret.substring(0, Math.min(5, gatewaySecret.length())) + "..." : "NULL"));

            // Créer les headers avec authentification inter-services
            HttpHeaders headers = createAuthHeaders();
            HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

            ResponseEntity<UserInfo> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    requestEntity,
                    UserInfo.class
            );

            UserInfo userInfo = response.getBody();

            if (userInfo != null) {
                System.out.println("✅ Retrieved user info: " + userInfo.getFormattedInfo());
                System.out.println("   ID: " + userInfo.getId());
                System.out.println("   Name: " + userInfo.getName());
                System.out.println("   Email: " + userInfo.getEmail());
                System.out.println("   Role: " + userInfo.getRole());
            } else {
                System.out.println("❌ No user found for ID: " + userId);
            }

            return userInfo;

        } catch (RestClientException e) {
            System.err.println("❌ Error fetching user info for ID " + userId + ": " + e.getMessage());

            // Détail de l'erreur pour debug
            if (e.getMessage().contains("403")) {
                System.err.println("🚨 Security error: User Service rejected the request (403 Forbidden)");
                System.err.println("💡 Verify gateway.security.secret configuration");
                System.err.println("🔧 Current secret configured: " + (gatewaySecret != null ? "YES (length: " + gatewaySecret.length() + ")" : "NO"));
            } else if (e.getMessage().contains("404")) {
                System.err.println("📭 User not found (404) - Check if user exists or endpoint is correct");
                System.err.println("🔗 Attempted URL: " + userServiceBaseUrl + "/users/info/" + userId);
            } else if (e.getMessage().contains("500")) {
                System.err.println("💥 User Service internal error (500)");
            } else {
                System.err.println("🔧 Connection error: " + e.getMessage());
                System.err.println("🔗 User Service URL: " + userServiceBaseUrl);
            }

            return null;
        }
    }

    /**
     * Crée-les headers nécessaires pour l'authentification inter-services
     */
    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", gatewaySecret);
        headers.set("Content-Type", "application/json");
        headers.set("Accept", "application/json");
        return headers;
    }
}