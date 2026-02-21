package com.ecommerce.mediaservice.controller;

import com.ecommerce.mediaservice.model.Media;
import com.ecommerce.mediaservice.repository.MediaRepository;
import lombok.Getter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Optional;

/**
 * Controller pour récupérer les informations des médias
 * Permet aux autres services de récupérer les métadonnées sans télécharger le fichier
 */
@RestController
@CrossOrigin(origins = "*")
@Tag(name = "ℹ️ Informations médias", description = "Récupération des métadonnées des fichiers multimédias")
@SecurityRequirement(name = "Gateway Authentication")
public class MediaInfoController {

    private final MediaRepository mediaRepository;

    public MediaInfoController(MediaRepository mediaRepository) {
        this.mediaRepository = mediaRepository;
    }

    /**
     * DTO pour les informations de média (sans données sensibles)
     */
    @Getter
    public static class MediaInfoDTO {
        // Getters
        private final String id;
        private final String originalFilename;
        private final String contentType;
        private final Long fileSize;
        private final String imagePath;  // Filename seulement

        public MediaInfoDTO(Media media) {
            this.id = media.getId();
            this.originalFilename = media.getOriginalFilename();
            this.contentType = media.getContentType();
            this.fileSize = media.getFileSize();
            // Extraire seulement le filename du chemin complet
            this.imagePath = extractFilename(media.getImagePath());
        }

        private String extractFilename(String fullPath) {
            if (fullPath == null) return null;

            // Si c'est déjà un filename simple, le retourner
            if (!fullPath.contains("/") && !fullPath.contains("\\")) {
                return fullPath;
            }

            // Sinon extraire le filename du chemin complet
            int lastSlash = Math.max(fullPath.lastIndexOf('/'), fullPath.lastIndexOf('\\'));
            if (lastSlash >= 0 && lastSlash < fullPath.length() - 1) {
                return fullPath.substring(lastSlash + 1);
            }

            return fullPath;
        }

    }

    /**
     * GET /media/info/{mediaId} - Récupérer les informations d'un média
     */
    @Operation(
            summary = "Récupérer les métadonnées d'un média",
            description = """
                    Récupère les informations détaillées d'un fichier multimédia par son ID.
                    
                    🔹 **Usage principal** : Appelé par le User Service pour construire les URLs d'avatars
                    🔹 **Données retournées** : Métadonnées uniquement (pas le fichier binaire)
                    🔹 **Sécurité** : Accès réservé aux microservices via Gateway
                    
                    **Cas d'usage typique** :
                    1. Le User Service a un `avatarMediaId`
                    2. Il appelle cette API pour récupérer le `imagePath`
                    3. Il construit l'URL finale : `/media/avatars/{imagePath}`
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Informations récupérées avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = MediaInfoDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Média non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Media not found",
                                      "mediaId": "64f1a2b3c4d5e6f7a8b9c0d1"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "❌ Erreur serveur",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Internal server error"
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/media/info/{mediaId}")
    public ResponseEntity<?> getMediaInfo(
            @Parameter(
                    description = "Identifiant unique du média à interroger",
                    required = true,
                    example = "64f1a2b3c4d5e6f7a8b9c0d1"
            )
            @PathVariable String mediaId) {

        try {
            Optional<Media> mediaOpt = mediaRepository.findById(mediaId);

            if (mediaOpt.isEmpty()) {
                System.out.println("❌ Media not found: " + mediaId);
                return ResponseEntity.notFound().build();
            }

            Media media = mediaOpt.get();
            MediaInfoDTO mediaInfo = new MediaInfoDTO(media);

            System.out.println("✅ Returning media info: " + media.getOriginalFilename());

            return ResponseEntity.ok(mediaInfo);

        } catch (Exception e) {
            System.err.println("❌ Error retrieving media info: " + e.getMessage());

            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * GET /media/exists/{mediaId} - Vérifier si un média existe
     */
    @Operation(
            summary = "Vérifier l'existence d'un média",
            description = """
                    Vérifie rapidement si un média existe en base de données sans récupérer ses informations complètes.
                    
                    🔹 **Performance** : Requête légère (existence uniquement)
                    🔹 **Usage** : Validation avant traitement ou cleanup
                    🔹 **Réponse** : Boolean simple avec l'ID du média
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Vérification effectuée",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "exists": true,
                                      "mediaId": "64f1a2b3c4d5e6f7a8b9c0d1"
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/media/exists/{mediaId}")
    public ResponseEntity<?> checkMediaExists(
            @Parameter(
                    description = "Identifiant du média à vérifier",
                    required = true,
                    example = "64f1a2b3c4d5e6f7a8b9c0d1"
            )
            @PathVariable String mediaId) {
        boolean exists = mediaRepository.existsById(mediaId);
        return ResponseEntity.ok(java.util.Map.of("exists", exists, "mediaId", mediaId));
    }
}