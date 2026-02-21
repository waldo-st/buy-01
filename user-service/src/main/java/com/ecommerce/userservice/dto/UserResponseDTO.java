package com.ecommerce.userservice.dto;

import com.ecommerce.userservice.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * DTO pour les réponses d'utilisateur
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserResponseDTO {

    private String id;
    private String name;
    private String email;
    private UserRole role;
    private String avatar;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}