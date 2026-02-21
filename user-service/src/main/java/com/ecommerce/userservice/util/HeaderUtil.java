package com.ecommerce.userservice.util;

import com.ecommerce.userservice.model.UserRole;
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
    public UserRole extractUserRole(HttpServletRequest request) {
        String roleHeader = request.getHeader(USER_ROLE_HEADER);
        if (roleHeader == null) {
            return null;
        }
        try {
            return UserRole.valueOf(roleHeader);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Vérifie si l'utilisateur est authentifié (headers présents)
     */
    public boolean isAUserAuthenticated(HttpServletRequest request) {
        return extractUserId(request) == null || extractUserEmail(request) == null;
    }

    /**
     * Vérifie si l'utilisateur peut accéder à la ressource (même utilisateur)
     */
    public boolean canAccessUserResource(HttpServletRequest request, String targetUserId) {
        String currentUserId = extractUserId(request);
        return currentUserId != null && currentUserId.equals(targetUserId);
    }
}