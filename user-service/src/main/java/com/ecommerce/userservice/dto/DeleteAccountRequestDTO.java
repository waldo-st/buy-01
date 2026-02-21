package com.ecommerce.userservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO pour les requêtes de suppression de compte
 * Nécessite confirmation par mot de passe
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeleteAccountRequestDTO {

    @NotBlank(message = "Le mot de passe est obligatoire pour confirmer la suppression")
    private String password;
}