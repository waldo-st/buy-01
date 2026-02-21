package com.ecommerce.userservice.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.userservice.dto.AuthResponseDTO;
import com.ecommerce.userservice.dto.UpdateProfileRequestDTO;
import com.ecommerce.userservice.dto.UserRequestDTO;
import com.ecommerce.userservice.dto.UserResponseDTO;
import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.repository.UserRepository;

/**
 * Service utilisateur
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MediaServiceClient mediaServiceClient;
    private final AvatarEventService avatarEventService;
    private final JwtService jwtService;
    private final AvatarDeleteService avatarDeleteService;
    private final UserDeletionEventService userDeletionEventService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       MediaServiceClient mediaServiceClient, AvatarEventService avatarEventService,
                       JwtService jwtService,
                       AvatarDeleteService avatarDeleteService,
                       UserDeletionEventService userDeletionEventService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mediaServiceClient = mediaServiceClient;
        this.avatarEventService = avatarEventService;
        this.jwtService = jwtService;
        this.avatarDeleteService = avatarDeleteService;
        this.userDeletionEventService = userDeletionEventService;
    }

    public UserResponseDTO createUser(UserRequestDTO userRequestDTO) {
        if (userRepository.existsByEmail(userRequestDTO.getEmail())) {
            throw new RuntimeException("Un utilisateur avec cet email existe déjà");
        }

        User user = new User();
        user.setName(userRequestDTO.getName());
        user.setEmail(userRequestDTO.getEmail());
        user.setPassword(passwordEncoder.encode(userRequestDTO.getPassword()));
        user.setRole(userRequestDTO.getRole());

        User savedUser = userRepository.save(user);
        return convertToResponseDTO(savedUser);
    }

    public List<UserResponseDTO> getAllUsers() {
        List<User> users = userRepository.findAll();
        return users.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());
    }

    public Optional<UserResponseDTO> getUserById(String id) {
        Optional<User> user = userRepository.findById(id);
        return user.map(this::convertToResponseDTO);
    }

    public Optional<UserResponseDTO> getUserByEmail(String email) {
        Optional<User> user = userRepository.findByEmail(email);
        return user.map(this::convertToResponseDTO);
    }

    public List<UserResponseDTO> getUsersByRole(UserRole role) {
        List<User> users = userRepository.findByRole(role);
        return users.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public Object updateProfile(String userId, UpdateProfileRequestDTO updateRequest) {
        System.out.println("🔄 Update profile attempt for user ID: " + userId);

        // 1. Récupérer l'utilisateur existant
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            throw new RuntimeException("Utilisateur non trouvé");
        }

        User existingUser = userOpt.get();
        System.out.println("👤 Found user: " + existingUser.getEmail());

        // 2. Validation des permissions pour l'avatar
        if (updateRequest.hasAvatar() && existingUser.getRole() != UserRole.SELLER) {
            throw new RuntimeException("Seuls les vendeurs peuvent avoir un avatar");
        }

        // 3. Validation de l'avatar si fourni
        if (updateRequest.hasAvatar() && updateRequest.isAValidAvatar()) {
            throw new RuntimeException("Avatar invalide (max 2MB, formats: JPEG, PNG, GIF, WEBP)");
        }

        // 4. Vérification de l'email unique (si changé)
        if (updateRequest.getEmail() != null &&
                !existingUser.getEmail().equals(updateRequest.getEmail()) &&
                userRepository.existsByEmail(updateRequest.getEmail())) {
            throw new RuntimeException("Un utilisateur avec cet email existe déjà");
        }

        // 5. Validation et mise à jour du mot de passe
        if (updateRequest.hasPasswordChange()) {
            if (!passwordEncoder.matches(updateRequest.getCurrentPassword(), existingUser.getPassword())) {
                throw new RuntimeException("Mot de passe actuel incorrect");
            }
            existingUser.setPassword(passwordEncoder.encode(updateRequest.getNewPassword()));
            System.out.println("🔐 Password updated for user: " + existingUser.getEmail());
        }

        // 6. Mise à jour des champs basiques (seulement si fournis)
        if (updateRequest.getName() != null && !updateRequest.getName().trim().isEmpty()) {
            existingUser.setName(updateRequest.getName().trim());
        }

        if (updateRequest.getEmail() != null && !updateRequest.getEmail().trim().isEmpty()) {
            existingUser.setEmail(updateRequest.getEmail().trim());
        }

        if (updateRequest.getRole() != null) {
            existingUser.setRole(updateRequest.getRole());
        }

        // 7. Traitement de la suppression d'avatar
        if (updateRequest.shouldRemoveAvatar() && existingUser.hasAvatar()) {
            String oldAvatarMediaId = existingUser.getAvatarMediaId();

            existingUser.setAvatarMediaId(null);
            System.out.println("🗑️ Avatar removed for user: " + existingUser.getEmail());

            // Supprimer l'ancien avatar via Kafka
            avatarDeleteService.deleteProfileAvatar(
                    existingUser.getId(),
                    existingUser.getEmail(),
                    oldAvatarMediaId
            );
        }

        // 8. Sauvegarde des modifications de base
        User savedUser = userRepository.save(existingUser);

        // 9. Si le mot de passe a été changé, générer un nouveau token
        boolean passwordChanged = updateRequest.hasPasswordChange();

        // 10. Traitement du nouvel avatar (si fourni)
        if (updateRequest.hasAvatar()) {
            UserResponseDTO updatedUser = updateUserAvatar(savedUser, updateRequest);

            // Si mot de passe changé, retourner AuthResponseDTO avec nouveau token
            if (passwordChanged) {
                return generateNewAuthResponse(savedUser, updatedUser.getAvatar());
            }
            return updatedUser;
        } else {
            UserResponseDTO updatedUser = convertToResponseDTO(savedUser);

            // Si mot de passe changé, retourner AuthResponseDTO avec nouveau token
            if (passwordChanged) {
                return generateNewAuthResponse(savedUser, updatedUser.getAvatar());
            }
            return updatedUser;
        }
    }

    private UserResponseDTO updateUserAvatar(User user, UpdateProfileRequestDTO updateRequest) {
        String tempUserId = UUID.randomUUID().toString();

        System.out.println("📸 Processing avatar update for user: " + user.getEmail());

        try {
            AvatarEventService.AvatarResult avatarResult = avatarEventService.processAvatar(
                    tempUserId,
                    user.getEmail(),
                    updateRequest.getAvatarFile()
            );

            if (avatarResult.isSuccess()) {
                User updatedUser = userRepository.findById(user.getId()).orElse(user);
                System.out.println("✅ Avatar updated successfully for: " + user.getEmail());
                return convertToResponseDTO(updatedUser);
            } else {
                System.err.println("⚠️ Avatar update failed: " + avatarResult.getErrorMessage());
                return convertToResponseDTO(user);
            }

        } catch (Exception e) {
            System.err.println("❌ Avatar update error: " + e.getMessage());
            return convertToResponseDTO(user);
        }
    }

    private AuthResponseDTO generateNewAuthResponse(User user, String avatarUrl) {
        try {
            String newAccessToken = jwtService.generateAccessToken(user);

            System.out.println("🔄 New token generated due to password change for: " + user.getEmail());

            return new AuthResponseDTO(
                    newAccessToken,
                    jwtService.getAccessTokenExpiration(),
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole(),
                    avatarUrl
            );
        } catch (Exception e) {
            System.err.println("❌ Error generating new token: " + e.getMessage());
            throw new RuntimeException("Erreur lors de la génération du nouveau token", e);
        }
    }

// Dans UserService.java - Ajouter cette méthode

    /**
     * Supprime le compte utilisateur avec vérification du mot de passe
     *
     * @param userId   ID de l'utilisateur à supprimer
     * @param password Mot de passe pour confirmation
     * @return true si suppression réussie
     */
    @Transactional
    public boolean deleteUserAccount(String userId, String password) {
        System.out.println("🗑️ Delete account attempt for user ID: " + userId);

        // 1. Récupérer l'utilisateur existant
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            throw new RuntimeException("Utilisateur non trouvé");
        }

        User user = userOpt.get();
        System.out.println("👤 Found user for deletion: " + user.getEmail() + " (Role: " + user.getRole() + ")");

        // 2. Vérifier le mot de passe pour confirmation
        if (password == null || password.isEmpty()) {
            throw new RuntimeException("Mot de passe requis pour confirmer la suppression");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            System.err.println("❌ Invalid password for account deletion: " + user.getEmail());
            throw new RuntimeException("Mot de passe incorrect");
        }

        // 3. Nettoyer l'avatar si l'utilisateur en a un (asynchrone)
        if (user.hasAvatar()) {
            avatarDeleteService.deleteUserAvatar(user.getId(), user.getEmail(), user.getAvatarMediaId());
        }

        // 4. Supprimer l'utilisateur de la base de données FIRST
        try {
            userRepository.deleteById(userId);
            System.out.println("✅ User account deleted successfully: " + user.getEmail());

            // 5. ✅ NOUVEAU : Envoyer événement Kafka pour nettoyage asynchrone des produits
            if (user.getRole() == UserRole.SELLER) {
                System.out.println("📤 Sending user deletion event for SELLER cleanup...");
                userDeletionEventService.sendUserDeletedEvent(user, "account_deletion");
            }

            // 6. Log pour audit
            logAccountDeletion(user);

            return true;

        } catch (Exception e) {
            System.err.println("❌ Error deleting user account: " + e.getMessage());
            throw new RuntimeException("Erreur lors de la suppression du compte");
        }
    }

    /**
     * Log de la suppression de compte pour audit
     */
    private void logAccountDeletion(User user) {
        String timestamp = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        System.out.println("📋 ACCOUNT DELETION LOG:");
        System.out.println("   Timestamp: " + timestamp);
        System.out.println("   User ID: " + user.getId());
        System.out.println("   Email: " + user.getEmail());
        System.out.println("   Name: " + user.getName());
        System.out.println("   Role: " + user.getRole());
        System.out.println("   Had Avatar: " + user.hasAvatar());
        System.out.println("   ✅ CASCADE DELETIONS (ASYNC):");
        if (user.getRole() == UserRole.SELLER) {
            System.out.println("     🛍️ Products: DELETION EVENT SENT (async cleanup)");
        }
        if (user.hasAvatar()) {
            System.out.println("     🖼️ Avatar: DELETION EVENT SENT (async cleanup)");
        }
        System.out.println("=========================");
    }

    public List<UserResponseDTO> searchUsersByName(String name) {
        List<User> users = userRepository.findByNameContainingIgnoreCase(name);
        return users.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());
    }

    public long countUsersByRole(UserRole role) {
        return userRepository.countByRole(role);
    }

    /**
     * Conversion avec appel au Media Service pour construire l'URL d'avatar
     */
    private UserResponseDTO convertToResponseDTO(User user) {
        String avatarUrl = null;

        //  Si l'utilisateur a un avatar, récupérer l'URL via Media Service
        if (user.hasAvatar()) {
            try {
                avatarUrl = mediaServiceClient.buildAvatarUrl(user.getAvatarMediaId());

                if (avatarUrl != null) {
                    System.out.println("🖼️ Built avatar URL for " + user.getEmail() + ": " + avatarUrl);
                } else {
                    System.out.println("⚠️ Could not build avatar URL for media ID: " + user.getAvatarMediaId());
                }

            } catch (Exception e) {
                System.err.println("❌ Error building avatar URL for user " + user.getEmail() + ": " + e.getMessage());
                // En cas d'erreur, continuer sans avatar
            }
        }

        return new UserResponseDTO(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                avatarUrl,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}