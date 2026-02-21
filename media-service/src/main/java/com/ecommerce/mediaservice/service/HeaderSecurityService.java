package com.ecommerce.mediaservice.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Service pour valider que les requêtes viennent bien de l'API Gateway
 */
@Service
public class HeaderSecurityService {

    private static final String GATEWAY_SECRET_HEADER = "X-Gateway-Secret";

    @Value("${gateway.security.secret}")
    private String expectedSecret;

    /**
     * Vérifie que la requête vient bien de l'API Gateway
     * S'applique à TOUTES les routes /media/**
     */
    public boolean hasValidGatewayHeaders(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        String clientIP = getClientIpAddress(request);

        // 1. Vérifier le secret partagé (OBLIGATOIRE pour toutes les routes)
        String gatewaySecret = request.getHeader(GATEWAY_SECRET_HEADER);

        if (!expectedSecret.equals(gatewaySecret)) {
            logSecurityWarning(path, method, clientIP, "Missing or invalid Gateway secret");
            return false;
        }

        // 2. Pour les routes PROTÉGÉES (qui nécessitent une authentification),
        //    vérifier la cohérence des headers utilisateur
        if (isProtectedRoute(path, method)) {
            return validateUserHeaders(request, path, method, clientIP);
        }

        // 3. Pour les routes PUBLIQUES ou INTER-SERVICES,
        //    le secret Gateway suffit
        System.out.println("✅ Valid Gateway request to PUBLIC/INTER-SERVICE route: " + path);
        return true;
    }

    /**
     * Détermine si une route nécessite une authentification utilisateur
     */
    private boolean isProtectedRoute(String method, String path) {

        // Routes PUBLIQUES (consultation) - PAS d'authentification utilisateur requise
        if ("GET".equals(method)) {
            if (
                    // path.startsWith("/media/avatars/") ||
                    path.startsWith("/media/produits/") ||
                            path.startsWith("/media/info/") ||
                            path.startsWith("/media/exists/")) {
                return false; // Routes publiques
            }
        }

        // Routes PROTÉGÉES (upload, modification, suppression)
        if ("POST".equals(method) && path.contains("/upload")) {
            return true; // Upload nécessite authentification
        }

        if ("PUT".equals(method) || "DELETE".equals(method)) {
            return true; // Modification/suppression nécessite authentification
        }

        // Par défaut, considérer comme protégé si pas explicitement public
        return false;
    }

    /**
     * Valide-les headers utilisateur pour les routes protégées
     */
    private boolean validateUserHeaders(HttpServletRequest request, String path, String method, String clientIP) {
        String userId = request.getHeader("X-User-Id");
        String userEmail = request.getHeader("X-User-Email");
        String userRole = request.getHeader("X-User-Role");

        // Les routes protégées DOIVENT avoir les headers d'authentification
        if (userId == null || userEmail == null || userRole == null ||
                userId.trim().isEmpty() || userEmail.trim().isEmpty() || userRole.trim().isEmpty()) {

            logSecurityWarning(path, method, clientIP, "Absence d'en-têtes d'authentification utilisateur pour la route protégée");
            return false;
        }

        // Vérification spécifique pour les opérations sensibles
        if (isSensitiveOperation(method, path)) {
            if (!"SELLER".equals(userRole)) {
                logSecurityWarning(path, method, clientIP,
                        "Utilisateur non vendeur tentant une opération sensible (Utilisateur : " + userEmail + ", Role: " + userRole + ")");
                return false;
            }
        }

        System.out.println("✅ Valid Gateway request to PROTECTED route: " + path + " (User: " + userEmail + ", Role: " + userRole + ")");
        return true;
    }

    /**
     * Détermine si l'opération est sensible (upload, delete)
     */
    private boolean isSensitiveOperation(String method, String path) {
        return ("POST".equals(method) && path.contains("/upload")) ||
                "DELETE".equals(method) ||
                ("PUT".equals(method) && !path.endsWith("/health"));
    }

    /**
     * Log les tentatives d'accès direct avec plus de détails
     */
    private void logSecurityWarning(String path, String method, String clientIP, String reason) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        System.err.println("🚨 MEDIA SERVICE SECURITY WARNING 🚨");
        System.err.println("Timestamp: " + timestamp);
        System.err.println("Reason: " + reason);
        System.err.println("Path: " + method + " " + path);
        System.err.println("Client IP: " + clientIP);
        System.err.println("Service: Media Service");
        System.err.println("Action: REQUEST BLOCKED");
        System.err.println("===============================");
    }

    /**
     * Récupère l'IP réelle du client
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String[] headerNames = {
                "X-Forwarded-For",
                "X-Real-IP",
                "Proxy-Client-IP",
                "WL-Proxy-Client-IP",
                "HTTP_X_FORWARDED_FOR",
                "HTTP_X_FORWARDED",
                "HTTP_X_CLUSTER_CLIENT_IP",
                "HTTP_CLIENT_IP",
                "HTTP_FORWARDED_FOR",
                "HTTP_FORWARDED",
                "HTTP_VIA",
                "REMOTE_ADDR"
        };

        for (String headerName : headerNames) {
            String headerValue = request.getHeader(headerName);
            if (headerValue != null && !headerValue.isEmpty() && !"unknown".equalsIgnoreCase(headerValue)) {
                return headerValue.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr();
    }
}