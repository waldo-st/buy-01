package com.ecommerce.userservice.dto;

import com.ecommerce.userservice.model.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

/**
 * DTO pour les requêtes de création/modification d'utilisateur
 * Support pour les avatars via multipart/form-data
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRequestDTO {

    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 2, max = 50, message = "Le nom doit contenir entre 2 et 50 caractères")
    private String name;

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Format d'email invalide")
    private String email;

    @NotBlank(message = "Le mot de passe est obligatoire")
    @Size(min = 6, max = 100, message = "Le mot de passe doit contenir au moins 6 caractères")
    private String password;

    @NotNull(message = "Le rôle est obligatoire")
    private UserRole role;

    private MultipartFile avatarFile;

    private String avatar;

    public UserRequestDTO(String name, String email, String password, UserRole role) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.role = role;
    }

    public boolean hasAvatar() {
        return avatarFile != null && !avatarFile.isEmpty();
    }

    public boolean canHaveAvatar() {
        return UserRole.SELLER.equals(role);
    }

    public boolean isAValidAvatar() {
        if (!hasAvatar()) return false; // Pas d'avatar = valide

        // Vérifier la taille (2MB max pour avatar)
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

    /**
     * Obtient les informations de l'avatar pour logs
     */
    public String getAvatarInfo() {
        if (!hasAvatar()) return "No avatar";

        return String.format("Avatar[name=%s, size=%d, type=%s]",
                avatarFile.getOriginalFilename(),
                avatarFile.getSize(),
                avatarFile.getContentType()
        );
    }
}