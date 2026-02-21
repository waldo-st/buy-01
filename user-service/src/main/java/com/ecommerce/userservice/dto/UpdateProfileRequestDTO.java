package com.ecommerce.userservice.dto;

import com.ecommerce.userservice.model.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

/**
 * DTO pour les requêtes de mise à jour de profil utilisateur
 * Supporte la modification du mot de passe et des avatars pour SELLERS
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequestDTO {

    @Size(min = 2, max = 50, message = "Le nom doit contenir entre 2 et 50 caractères")
    private String name;

    @Email(message = "Format d'email invalide")
    private String email;

    private UserRole role;

    // Champs pour changement de mot de passe
    private String currentPassword;

    @Size(min = 6, max = 100, message = "Le nouveau mot de passe doit contenir au moins 6 caractères")
    private String newPassword;

    // Avatar pour les SELLERS
    private MultipartFile avatarFile;

    // Flag pour supprimer l'avatar existant
    private Boolean removeAvatar;

    /**
     * Vérifie si l'utilisateur veut changer son mot de passe
     */
    public boolean hasPasswordChange() {
        return currentPassword != null && !currentPassword.isEmpty() &&
                newPassword != null && !newPassword.isEmpty();
    }

    /**
     * Vérifie si l'utilisateur a fourni un avatar
     */
    public boolean hasAvatar() {
        return avatarFile != null && !avatarFile.isEmpty();
    }

    /**
     * Vérifie si l'utilisateur veut supprimer son avatar
     */
    public boolean shouldRemoveAvatar() {
        return removeAvatar != null && removeAvatar;
    }

    /**
     * Valide l'avatar (taille et format)
     */
    public boolean isAValidAvatar() {
        if (!hasAvatar()) return false; // Pas d'avatar = valide

        // Vérifier la taille (2MB max)
        if (avatarFile.getSize() > 2 * 1024 * 1024) {
            return true;
        }

        // Vérifier le type de fichier
        String contentType = avatarFile.getContentType();
        return contentType == null || (!contentType.equals("image/jpeg") &&
                !contentType.equals("image/jpg") &&
                !contentType.equals("image/png") &&
                !contentType.equals("image/gif") &&
                !contentType.equals("image/webp"));
    }


}