package com.ecommerce.mediaservice.controller;

import com.ecommerce.mediaservice.model.Media;
import com.ecommerce.mediaservice.repository.MediaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

import java.io.File;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * La classe AvatarController fournit des points de terminaison pour gérer et récupérer les fichiers multimédias des avatars.
 * Elle sert les avatars stockés sur le serveur en gérant les requêtes HTTP et en les renvoyant
 * comme ressources au client.
 */
@RestController
@CrossOrigin(origins = "*")
@Tag(name = "🖼️ Avatars", description = "Diffusion et récupération des fichiers d'avatars utilisateurs")
@SecurityRequirement(name = "Gateway Authentication")
public class AvatarController {

    private final MediaRepository mediaRepository;

    // Configuration externalisée
    @Value("${app.storage.avatars.path:uploads/avatars/}")
    private String avatarStoragePath;

    public AvatarController(MediaRepository mediaRepository) {
        this.mediaRepository = mediaRepository;
    }

    /**
     * GET /media/avatars/{filename} - Servir un avatar
     */
    @Operation(
            summary = "Récupérer un avatar",
            description = """
                    Récupère et diffuse un fichier d'avatar par son nom de fichier.
                    
                    🔹 **Formats supportés** : JPEG, PNG, GIF, WEBP
                    🔹 **Optimisation** : Headers de cache appropriés
                    🔹 **Sécurité** : Vérification de l'existence en base de données
                    🔹 **Performance** : Diffusion directe depuis le système de fichiers
                    
                    **Note** : Cette API est généralement appelée via l'URL construite par le User Service.
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Avatar récupéré avec succès",
                    content = @Content(
                            mediaType = "image/*",
                            schema = @Schema(type = "string", format = "binary", description = "Fichier image de l'avatar")
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Avatar non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Avatar not found",
                                      "filename": "avatar_123.jpg"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "❌ Erreur serveur lors de la récupération",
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
    @GetMapping("/media/avatars/{filename}")
    public ResponseEntity<Resource> getAvatar(
            @Parameter(
                    description = "Nom du fichier avatar à récupérer",
                    required = true,
                    example = "avatar_64f1a2b3c4d5e6f7a8b9c0d1.jpg"
            )
            @PathVariable String filename) {

        try {
            //  1. Chercher le media par nom de fichier en base
            Optional<Media> mediaOpt = mediaRepository.findByImagePath(filename);
            if (mediaOpt.isEmpty()) {
                System.err.println("❌ Media record not found for filename: " + filename);
                return ResponseEntity.notFound().build();
            }

            Media media = mediaOpt.get();

            // 2. Construire le chemin physique du fichier
            File file = Paths.get(avatarStoragePath + filename).toAbsolutePath().toFile();

            if (!file.exists() || !file.isFile()) {
                System.err.println("❌ Avatar file not found on disk: " + file.getAbsolutePath());
                return ResponseEntity.notFound().build();
            }

            // 3. Créer la ressource
            Resource resource = new FileSystemResource(file);

            // 4. Déterminer le content type
            String contentType = media.getContentType();
            if (contentType == null) {
                contentType = "image/jpeg";
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + media.getOriginalFilename() + "\"")
                    .body(resource);

        } catch (Exception e) {
            System.err.println("❌ Error serving avatar: " + e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
}