package com.ecommerce.userservice.controller;

import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.userservice.dto.AuthResponseDTO;
import com.ecommerce.userservice.dto.UpdateProfileRequestDTO;
import com.ecommerce.userservice.dto.UserResponseDTO;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.service.UserService;
import com.ecommerce.userservice.util.HeaderUtil;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Controller REST pour la gestion des utilisateurs
 * Utilise les headers transmis par l'API Gateway pour l'authentification
 */
@RestController
@CrossOrigin(origins = "*")
@Tag(name = "👤 Gestion des profils", description = "Opérations sur les profils utilisateurs (lecture, modification, suppression)")
@SecurityRequirement(name = "Bearer Authentication")
public class UserController {

    private final UserService userService;
    private final HeaderUtil headerUtil;

    public UserController(UserService userService, HeaderUtil headerUtil) {
        this.userService = userService;
        this.headerUtil = headerUtil;
    }


    /**
     * GET /users/me - Récupérer le profil de l'utilisateur connecté
     */
    @Operation(
            summary = "Récupérer mon profil",
            description = "Récupère les informations complètes du profil de l'utilisateur actuellement connecté. " +
                    "Inclut l'URL de l'avatar si l'utilisateur est un SELLER."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Profil récupéré avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "❌ Authentification requise - Token manquant ou invalide",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Authentification requise"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Utilisateur non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Utilisateur inconnu"
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/users/me")
    public ResponseEntity<UserResponseDTO> getMyProfile(HttpServletRequest request) {
        if (headerUtil.isAUserAuthenticated(request)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }

        String userId = headerUtil.extractUserId(request);
        Optional<UserResponseDTO> user = userService.getUserById(userId);

        return user.map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur inconnu"));
    }

    /**
     * GET /users/info/{userId} - Récupérer les informations d'un utilisateur (INTER-SERVICE)
     * Endpoint utilisé par les autres microservices pour récupérer les infos utilisateur
     */
    @Operation(
            summary = "Récupérer les informations d'un utilisateur",
            description = """
                Récupère les informations publiques d'un utilisateur par son ID.
                **Endpoint inter-services** : utilisé par Product Service pour enrichir les données.
                
                🔐 **Authentification** : Gateway secret requis (pas de JWT utilisateur)
                🔹 **Données publiques** : ID, nom, email, rôle (pas de données sensibles)
                """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Informations utilisateur récupérées",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "id": "64f1a2b3c4d5e6f7a8b9c0d1",
                                  "name": "Jean Dupont",
                                  "email": "jean.dupont@example.com",
                                  "role": "SELLER",
                                  "avatar": "https://localhost:8443/api/media/avatars/avatar_123.jpg"
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Utilisateur non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Utilisateur non trouvé",
                                  "userId": "64f1a2b3c4d5e6f7a8b9c0d1"
                                }
                                """)
                    )
            )
    })
    @GetMapping("/users/info/{userId}")
    public ResponseEntity<?> getUserInfo(
            @Parameter(description = "ID de l'utilisateur", required = true, example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String userId) {

        try {
            System.out.println("ℹ️ Inter-service request for user info: " + userId);

            Optional<UserResponseDTO> user = userService.getUserById(userId);

            if (user.isPresent()) {
                UserResponseDTO userInfo = user.get();

                // Créer un DTO simplifié pour les autres services
                Map<String, Object> response = Map.of(
                        "id", userInfo.getId(),
                        "name", userInfo.getName(),
                        "email", userInfo.getEmail(),
                        "role", userInfo.getRole().toString(),
                        "avatar", userInfo.getAvatar() != null ? userInfo.getAvatar() : ""
                );

                System.out.println("✅ User info found: " + userInfo.getName() + " (" + userInfo.getRole() + ")");
                return ResponseEntity.ok(response);
            } else {
                System.out.println("❌ User not found: " + userId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Utilisateur non trouvé", "userId", userId));
            }

        } catch (Exception e) {
            System.err.println("❌ Error fetching user info " + userId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur lors de la récupération des informations utilisateur"));
        }
    }

    /**
     * PUT /users/me - Mettre à jour le profil de l'utilisateur connecté
     * Supporte multipart/form-data pour les avatars
     */
    @Operation(
            summary = "Mettre à jour mon profil",
            description = """
                    Met à jour les informations du profil utilisateur. Fonctionnalités :
                    
                    🔹 **Mise à jour sélective** : Seuls les champs fournis sont modifiés
                    🔹 **Changement de mot de passe** : Nécessite l'ancien mot de passe
                    🔹 **Gestion d'avatar** : Uniquement pour les SELLERS (ajout/modification/suppression)
                    🔹 **Nouveau token** : Généré automatiquement si le mot de passe change
                    
                    **Formats d'avatar acceptés** : JPEG, PNG, GIF, WEBP (max 2MB)
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Profil mis à jour avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "message": "Profil mis à jour avec succès",
                                      "tokenUpdated": false,
                                      "user": {
                                        "id": "64f1a2b3c4d5e6f7a8b9c0d1",
                                        "name": "Fatou Ka",
                                        "email": "fatou@example.com",
                                        "role": "CLIENT",
                                        "avatar": null,
                                        "createdAt": "2025-07-12T10:30:00",
                                        "updatedAt": "2025-07-12T16:45:30"
                                      }
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "❌ Données invalides",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Avatar invalide (max 2MB, formats: JPEG, PNG, GIF, WEBP)"
                                    }
                                    """)
                    )
            )
    })
    @PutMapping(value = "/users/me",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<?> updateMyProfile(
            @Parameter(
                    description = "Nouveau nom (optionnel)",
                    example = "Amy Ba"
            )
            @RequestParam(value = "name", required = false) String name,

            @Parameter(
                    description = "Nouvel email (optionnel)",
                    example = "amy@example.com"
            )
            @RequestParam(value = "email", required = false) String email,

            @Parameter(
                    description = "Nouveau rôle (optionnel)",
                    schema = @Schema(implementation = UserRole.class)
            )
            @RequestParam(value = "role", required = false) UserRole role,

            @Parameter(
                    description = "Mot de passe actuel (requis pour changer le mot de passe)",
                    example = "ancienMotDePasse"
            )
            @RequestParam(value = "currentPassword", required = false) String currentPassword,

            @Parameter(
                    description = "Nouveau mot de passe (minimum 6 caractères)",
                    example = "nouveauMotDePasse123"
            )
            @RequestParam(value = "newPassword", required = false) String newPassword,

            @Parameter(
                    description = "Nouvel avatar (uniquement pour les SELLERS, max 2MB)"
            )
            @RequestParam(value = "avatar", required = false) MultipartFile avatarFile,

            @Parameter(
                    description = "Supprimer l'avatar existant (true/false)",
                    example = "false"
            )
            @RequestParam(value = "removeAvatar", required = false) Boolean removeAvatar,

            HttpServletRequest request) {

        if (headerUtil.isAUserAuthenticated(request)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentification requise"));
        }

        String userId = headerUtil.extractUserId(request);
        UserRole currentUserRole = headerUtil.extractUserRole(request);

        try {
            // Créer le DTO de mise à jour
            UpdateProfileRequestDTO updateRequest = new UpdateProfileRequestDTO();
            updateRequest.setName(name);
            updateRequest.setEmail(email);
            updateRequest.setRole(role);
            updateRequest.setCurrentPassword(currentPassword);
            updateRequest.setNewPassword(newPassword);
            updateRequest.setAvatarFile(avatarFile);
            updateRequest.setRemoveAvatar(removeAvatar);
        System.out.println("🔄 Profile uAvatar: " + avatarFile);

            // Validations
            if (updateRequest.hasPasswordChange()) {
                if (newPassword.length() < 6) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Le nouveau mot de passe doit contenir au moins 6 caractères"));
                }
            }

            // Validation avatar pour les non-SELLERS
            if (updateRequest.hasAvatar() && currentUserRole != UserRole.SELLER) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Seuls les vendeurs peuvent avoir un avatar"));
            }

            if (updateRequest.hasAvatar() && updateRequest.isAValidAvatar()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Avatar invalide (max 2MB, formats: JPEG, PNG, GIF, WEBP)"));
            }

            // Validation email format
            if (email != null && !email.trim().isEmpty() && !email.contains("@")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Format d'email invalide"));
            }

            Object result = userService.updateProfile(userId, updateRequest);

            // Vérifier le type de retour
            if (result instanceof AuthResponseDTO authResponse) {
                System.out.println("🔄 Profile updated with new token for: " + authResponse.getEmail());

                return ResponseEntity.ok(Map.of(
                        "message", "Profil mis à jour avec succès. Nouveau token généré.",
                        "tokenUpdated", true,
                        "auth", authResponse
                ));
            } else {
                // Mise à jour normale sans changement de mot de passe
                UserResponseDTO userResponse = (UserResponseDTO) result;
                System.out.println("✅ Profile updated successfully for: " + userResponse.getEmail());

                return ResponseEntity.ok(Map.of(
                        "message", "Profil mis à jour avec succès",
                        "tokenUpdated", false,
                        "user", userResponse
                ));
            }

        } catch (RuntimeException e) {
            System.err.println("❌ Profile update failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            System.err.println("❌ Unexpected error during profile update: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Une erreur inattendue s'est produite"));
        }
    }

// Dans UserController.java - Modifier la méthode deleteMyAccount

    /**
     * DELETE /users/me - Supprimer son propre compte avec confirmation par mot de passe
     * Le mot de passe est passé en paramètre de requête pour plus de simplicité
     */
    @Operation(
            summary = "Supprimer mon compte",
            description = """
                    ⚠️ **ATTENTION : Action irréversible !**
                    
                    Supprime définitivement le compte utilisateur et toutes ses données associées.
                    
                    🔒 **Sécurité** : Nécessite la confirmation par mot de passe
                    🗑️ **Nettoyage** : L'avatar est automatiquement supprimé si présent
                    📋 **Audit** : L'opération est logged pour traçabilité
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Compte supprimé avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "message": "Compte supprimé avec succès",
                                      "email": "jean.dupont@example.com",
                                      "deletedAt": "2025-07-12T16:30:45.123"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "❌ Mot de passe incorrect ou manquant",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Mot de passe incorrect"
                                    }
                                    """)
                    )
            )
    })
    @DeleteMapping("/users/me")
    public ResponseEntity<?> deleteMyAccount(
            @Parameter(
                    description = "Mot de passe pour confirmer la suppression définitive",
                    required = true,
                    example = "monMotDePasse123"
            )
            @RequestParam("password") String password,
            HttpServletRequest request) {

        if (headerUtil.isAUserAuthenticated(request)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Authentification requise"));
        }

        String userId = headerUtil.extractUserId(request);
        String userEmail = headerUtil.extractUserEmail(request);

        try {
            // Validation du mot de passe
            if (password == null || password.trim().isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Le mot de passe est obligatoire pour confirmer la suppression"));
            }

            // Effectuer la suppression avec vérification du mot de passe
            boolean deleted = userService.deleteUserAccount(userId, password);

            if (deleted) {
                System.out.println("✅ Account deletion successful for: " + userEmail);

                return ResponseEntity.ok(Map.of(
                        "message", "Compte supprimé avec succès",
                        "email", userEmail,
                        "deletedAt", java.time.LocalDateTime.now().toString()
                ));
            } else {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "Échec de la suppression du compte"));
            }

        } catch (RuntimeException e) {
            System.err.println("❌ Account deletion failed for " + userEmail + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            System.err.println("❌ Unexpected error during account deletion: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Une erreur inattendue s'est produite"));
        }
    }

}