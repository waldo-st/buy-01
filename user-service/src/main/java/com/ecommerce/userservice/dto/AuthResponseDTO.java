package com.ecommerce.userservice.dto;

import com.ecommerce.userservice.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO pour les réponses d'authentification simplifiée
 * Contient le JWT token et les informations utilisateur
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {

    private String accessToken;      // JWT token
    private String tokenType = "Bearer";
    private Long expiresIn;         // Durée de vie en secondes

    // Informations utilisateur
    private String userId;
    private String name;
    private String email;
    private UserRole role;
    private String avatar;

    public AuthResponseDTO(String accessToken, Long expiresIn,
                           String userId, String name, String email, UserRole role, String avatar) {
        this.accessToken = accessToken;
        this.tokenType = "Bearer";
        this.expiresIn = expiresIn;
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.avatar = avatar;
    }
}