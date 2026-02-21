package com.ecommerce.userservice.service;

import com.ecommerce.userservice.dto.AuthResponseDTO;
import com.ecommerce.userservice.dto.LoginRequestDTO;
import com.ecommerce.userservice.dto.UserRequestDTO;
import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * La classe AuthService fournit des services d'authentification et d'autorisation pour l'application,
 * Fonctionnalités clés
 *  Gère la connexion utilisateur et la validation des identifiants.
 *  Gère l'inscription utilisateur avec prise en charge optionnelle des avatars.
 */
@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;

    private final JwtService jwtService;

    private final PasswordEncoder passwordEncoder;

    private final AvatarEventService avatarEventService;

    private final MediaServiceClient mediaServiceClient;

    public AuthService(UserRepository userRepository, JwtService jwtService, PasswordEncoder passwordEncoder, AvatarEventService avatarEventService, MediaServiceClient mediaServiceClient) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.avatarEventService = avatarEventService;
        this.mediaServiceClient = mediaServiceClient;
    }

    public AuthResponseDTO login(LoginRequestDTO loginRequest) {
        System.out.println("🔐 Login attempt for: " + loginRequest.getEmail());

        Optional<User> userOpt = userRepository.findByEmail(loginRequest.getEmail());
        if (userOpt.isEmpty()) {
            System.out.println("❌ User not found: " + loginRequest.getEmail());
            throw new RuntimeException("Email ou mot de passe incorrect");
        }

        User user = userOpt.get();

        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            System.out.println("❌ Password mismatch for: " + loginRequest.getEmail());
            throw new RuntimeException("Email ou mot de passe incorrect");
        }

        System.out.println("✅ Login successful for: " + loginRequest.getEmail());
        return generateTokenResponse(user);
    }

    /**
     *  Inscription
     */
    @Transactional
    public AuthResponseDTO register(UserRequestDTO registerRequest) {
        System.out.println("📝 Registration attempt for: " + registerRequest.getEmail() + " (Role: " + registerRequest.getRole() + ")");
        System.out.println("Avatar info: " + registerRequest.getAvatarInfo());

        // 1. Validation de base
        validateRegistrationRequest(registerRequest);

        // 2. Vérifier si l'email existe déjà
        if (userRepository.existsByEmail(registerRequest.getEmail())) {
            throw new RuntimeException("Un utilisateur avec cet email existe déjà");
        }

        // 3. Traitement spécial pour les SELLERS avec avatar
        if (registerRequest.getRole() == UserRole.SELLER && registerRequest.hasAvatar()) {
            return registerSellerWithAvatarFixed(registerRequest);
        } else {
            // 4. Registration normale sans avatar
            return registerUserWithoutAvatar(registerRequest);
        }
    }

    private void validateRegistrationRequest(UserRequestDTO request) {
        if (request.hasAvatar()) {
            if (!request.canHaveAvatar()) {
                throw new RuntimeException("Seuls les vendeurs peuvent avoir un avatar");
            }
            if (request.isAValidAvatar()) {
                throw new RuntimeException("Avatar invalide (taille max 1MB, formats: JPEG, PNG, GIF, WEBP)");
            }
        }
    }

    private AuthResponseDTO registerSellerWithAvatarFixed(UserRequestDTO registerRequest) {
        String tempUserId = UUID.randomUUID().toString();

        System.out.println("📸 Processing SELLER registration with avatar...");
        System.out.println("Temp User ID: " + tempUserId);

        try {
            // ÉTAPE 1 : CRÉER L'UTILISATEUR D'ABORD (sans avatar)
            User user = createUserEntity(registerRequest);
            User savedUser = userRepository.save(user);

            System.out.println(" User created in database first: " + savedUser.getEmail() + " (ID: " + savedUser.getId() + ")");

            //  ÉTAPE 2 : MAINTENANT traiter l'avatar via Kafka
            AvatarEventService.AvatarResult avatarResult = avatarEventService.processAvatar(
                    tempUserId,
                    registerRequest.getEmail(),
                    registerRequest.getAvatarFile()
            );

            if (avatarResult.isSuccess()) {
                // ÉTAPE 3 : Avatar traité avec succès
                System.out.println("✅ Avatar processed successfully: " + avatarResult.getAvatarUrl());

                //  ÉTAPE 4 : Relire l'utilisateur depuis la base pour récupérer l'avatarMediaId mis à jour
                User updatedUser = userRepository.findByEmail(savedUser.getEmail()).orElse(savedUser);

                System.out.println("✅ SELLER created successfully with avatar: " + updatedUser.getEmail());
                System.out.println("Avatar Media ID: " + updatedUser.getAvatarMediaId());

                return generateTokenResponse(updatedUser);

            } else {
                //  ÉTAPE 5 : Échec du traitement d'avatar - GARDER L'UTILISATEUR, mais sans avatar
                System.err.println("⚠️ Avatar processing failed, but user was created: " + avatarResult.getErrorMessage());
                System.out.println("✅ User registration completed without avatar");

                return generateTokenResponse(savedUser);
            }

        } catch (Exception e) {
            System.err.println("❌ Registration with avatar failed: " + e.getMessage());
            throw new RuntimeException("Échec de l'inscription avec avatar: " + e.getMessage());
        }
    }

    private AuthResponseDTO registerUserWithoutAvatar(UserRequestDTO registerRequest) {
        System.out.println("👤 Processing normal registration without avatar...");

        User user = createUserEntity(registerRequest);
        User savedUser = userRepository.save(user);

        System.out.println("✅ User created successfully: " + savedUser.getEmail());
        return generateTokenResponse(savedUser);
    }

    private User createUserEntity(UserRequestDTO request) {
        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());

        user.setCreatedAt(java.time.LocalDateTime.now());
        user.setUpdatedAt(java.time.LocalDateTime.now());

        return user;
    }

    /**
     *  Génère une réponse d'authentification - Gère les deux cas (avec/sans avatar)
     */
    private AuthResponseDTO generateTokenResponse(User user) {
        try {
            String accessToken = jwtService.generateAccessToken(user);

            // ✅ Récupérer l'URL d'avatar via MediaService si l'utilisateur en a un
            String avatarUrl = null;
            if (user.hasAvatar()) {
                try {
                    avatarUrl = mediaServiceClient.buildAvatarUrl(user.getAvatarMediaId());
                    System.out.println("🖼️ Built avatar URL for response: " + avatarUrl);
                } catch (Exception e) {
                    System.err.println("⚠️ Error building avatar URL during token generation: " + e.getMessage());
                }
            }

            return new AuthResponseDTO(
                    accessToken,
                    jwtService.getAccessTokenExpiration(),
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole(),
                    avatarUrl
            );
        } catch (Exception e) {
            System.err.println("❌ Error generating token: " + e.getMessage());
            throw new RuntimeException("Erreur lors de la génération du token", e);
        }
    }

    public boolean validateAccessToken(String token, String email) {
        return jwtService.validateToken(token, email);
    }

    public String extractUserIdFromToken(String token) {
        return jwtService.extractUserId(token);
    }
}