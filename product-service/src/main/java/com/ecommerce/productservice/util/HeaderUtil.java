package com.ecommerce.productservice.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Utilitaire pour extraire les informations utilisateur des headers
 * Ces headers sont ajoutés par l'API Gateway après validation du JWT
 */
@Component
public class HeaderUtil {

    // Noms des headers ajoutés par l'API Gateway
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_EMAIL_HEADER = "X-User-Email";
    public static final String USER_ROLE_HEADER = "X-User-Role";
    public static final String USER_NAME_HEADER = "X-User-Name";

    /**
     * Extrait l'ID utilisateur du header
     */
    public String extractUserId(HttpServletRequest request) {
        return request.getHeader(USER_ID_HEADER);
    }

    /**
     * Extrait l'email utilisateur du header
     */
    public String extractUserEmail(HttpServletRequest request) {
        return request.getHeader(USER_EMAIL_HEADER);
    }

    /**
     * Extrait le rôle utilisateur du header
     */
    public String extractUserRole(HttpServletRequest request) {
        return request.getHeader(USER_ROLE_HEADER);
    }

    /**
     * Extrait le nom utilisateur du header
     */
    public String extractUserName(HttpServletRequest request) {
        return request.getHeader(USER_NAME_HEADER);
    }

    /**
     * Vérifie si l'utilisateur est authentifié (headers présents)
     */
    public boolean isUserAuthenticated(HttpServletRequest request) {
        return extractUserId(request) != null &&
                extractUserEmail(request) != null &&
                extractUserRole(request) != null;
    }

    /**
     * Vérifie si l'utilisateur est un SELLER
     */
    public boolean isUserSeller(HttpServletRequest request) {
        String role = extractUserRole(request);
        return "SELLER".equals(role);
    }

    /**
     * Vérifie si l'utilisateur peut créer des produits (doit être SELLER)
     */
    public boolean canCreateProducts(HttpServletRequest request) {
        return isUserAuthenticated(request) && isUserSeller(request);
    }

    /**
     * Vérifie si l'utilisateur peut accéder à la ressource produite (propriétaire ou public)
     */
    public boolean canAccessProduct(HttpServletRequest request, String productOwnerId) {
        String currentUserId = extractUserId(request);
        return currentUserId != null && currentUserId.equals(productOwnerId);
    }

    /**
     * Obtient un résumé des informations utilisateur pour les logs
     */
    public String getUserSummary(HttpServletRequest request) {
        if (!isUserAuthenticated(request)) {
            return "Non authentifié";
        }

        return String.format("User[id=%s, email=%s, role=%s]",
                extractUserId(request),
                extractUserEmail(request),
                extractUserRole(request));
    }
}