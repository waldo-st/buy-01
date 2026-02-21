package com.ecommerce.userservice.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.userservice.dto.AuthResponseDTO;
import com.ecommerce.userservice.dto.LoginRequestDTO;
import com.ecommerce.userservice.dto.UserRequestDTO;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Controller pour l'authentification
 */
@RestController
@CrossOrigin(origins = "http://localhost:4200", allowCredentials = "true")
@Tag(name = "🔐 Authentification", description = "Gestion de l'inscription, connexion et validation des utilisateurs")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * POST /users/auth/register - Inscription utilisateur
     * Supporte à la fois JSON et multipart/form-data
     */
    @Operation(
            summary = "Inscription d'un nouvel utilisateur",
            description = "Permet l'inscription d'un CLIENT ou d'un SELLER. " +
                    "Les SELLERS peuvent uploader un avatar lors de l'inscription (optionnel)."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "✅ Utilisateur créé avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "❌ Données invalides",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Le nom est obligatoire"
                                    }
                                    """)
                    )
            )
    })
    @PostMapping(value = "/users/auth/register",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<?> register(
            @Parameter(
                    description = "Nom complet de l'utilisateur",
                    required = true,
                    example = "Fatou Ka"
            )
            @RequestParam("name") String name,

            @Parameter(
                    description = "Adresse email unique",
                    required = true,
                    example = "fatou@example.com"
            )
            @RequestParam("email") String email,

            @Parameter(
                    description = "Mot de passe (minimum 6 caractères)",
                    required = true,
                    example = "password123"
            )
            @RequestParam("password") String password,

            @Parameter(
                    description = "Rôle de l'utilisateur",
                    required = true,
                    schema = @Schema(implementation = UserRole.class),
                    example = "CLIENT"
            )
            @RequestParam("role") UserRole role,

            @Parameter(
                    description = "Avatar (uniquement pour les SELLERS, max 2MB, formats: JPEG, PNG, GIF, WEBP)"
            )
            @RequestParam(value = "avatar", required = false) MultipartFile avatarFile) {

        try {
            // Créer le DTO à partir des paramètres
            UserRequestDTO registerRequest = new UserRequestDTO();
            registerRequest.setName(name);
            registerRequest.setEmail(email);
            registerRequest.setPassword(password);
            registerRequest.setRole(role);
            registerRequest.setAvatarFile(avatarFile);

            // Validation manuelle puisqu'on ne peut pas utiliser @Valid avec @RequestParam
            if (name == null || name.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Le nom est obligatoire"));
            }
            if (email == null || email.trim().isEmpty() || !email.contains("@")) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Email invalide"));
            }
            if (password == null || password.length() < 6) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Le mot de passe doit contenir au moins 6 caractères"));
            }
            if (role == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Le rôle est obligatoire"));
            }

            // Validation spécifique avatar
            if (avatarFile != null && !avatarFile.isEmpty()) {
                if (role != UserRole.SELLER) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Seuls les vendeurs peuvent avoir un avatar"));
                }
                if (registerRequest.isAValidAvatar()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Avatar invalide (max 2MB, formats: JPEG, PNG, GIF, WEBP)"));
                }
            }

            // Procéder à l'inscription
            AuthResponseDTO response = authService.register(registerRequest);

            System.out.println("✅ Registration successful for: " + registerRequest.getEmail());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (RuntimeException e) {
            System.err.println("❌ Registration failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Registration failed", "message", e.getMessage()));
        } catch (Exception e) {
            System.err.println("❌ Unexpected error during registration: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Internal server error", "message", "Une erreur inattendue s'est produite"));
        }
    }

    /**
     * POST /users/auth/login - Connexion utilisateur
     */
    @Operation(
            summary = "Connexion utilisateur",
            description = "Authentifie un utilisateur avec email et mot de passe. " +
                    "Retourne un JWT token valide pour 24h."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Connexion réussie",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "❌ Identifiants incorrects",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Login failed",
                                      "message": "Email ou mot de passe incorrect"
                                    }
                                    """)
                    )
            )
    })
    @PostMapping("/users/auth/login")
    public ResponseEntity<?> login(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Identifiants de connexion",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = LoginRequestDTO.class)
                    )
            )
            @Valid @RequestBody LoginRequestDTO loginRequest) {
        System.out.println("🔐 Login attempt for: " + loginRequest.getEmail());

        try {
            AuthResponseDTO response = authService.login(loginRequest);
            System.out.println("✅ Login successful for: " + loginRequest.getEmail());
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            System.err.println("❌ Login failed for: " + loginRequest.getEmail() + " - " + e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Login failed", "message", e.getMessage()));
        }
    }

    /**
     * GET /users/auth/validate
     */
    @Operation(
            summary = "Validation d'un token JWT",
            description = "Vérifie si un token JWT est valide et n'a pas expiré. " +
                    "Utilisé par d'autres microservices pour valider l'authentification."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Token valide",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "userId": "64f1a2b3c4d5e6f7a8b9c0d1",
                                      "valid": true
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "❌ Token invalide ou expiré",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Invalid token",
                                      "valid": false
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/users/auth/validate")
    public ResponseEntity<?> validateToken(
            @Parameter(
                    description = "Token JWT à valider",
                    required = true,
                    example = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
            )
            @RequestParam String token,

            @Parameter(
                    description = "Email de l'utilisateur propriétaire du token",
                    required = true,
                    example = "jean.dupont@example.com"
            )
            @RequestParam String email) {
        try {
            boolean isValid = authService.validateAccessToken(token, email);
            if (isValid) {
                String userId = authService.extractUserIdFromToken(token);
                return ResponseEntity.ok(Map.of("userId", userId, "valid", true));
            } else {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid token", "valid", false));
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Token validation failed", "valid", false));
        }
    }
}