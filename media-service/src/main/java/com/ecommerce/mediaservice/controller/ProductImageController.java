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
import java.util.Map;
import java.util.Optional;

/**
 * Controller pour servir les images produits
 * Permet l'accès public aux images produits stockées sur le serveur
 */
@RestController
@CrossOrigin(origins = "*")
@Tag(name = "🛍️ Images Produits", description = "Diffusion et récupération des images produits")
@SecurityRequirement(name = "Gateway Authentication")
public class ProductImageController {

    private final MediaRepository mediaRepository;

    // Configuration externalisée pour le stockage des images produits
    @Value("${app.storage.products.path:uploads/produits/}")
    private String productStoragePath;

    public ProductImageController(MediaRepository mediaRepository) {
        this.mediaRepository = mediaRepository;
    }

    /**
     * GET /media/produits/{filename} - Servir une image produit
     * Endpoint public pour la consultation des images produits
     */
    @Operation(
            summary = "Récupérer une image produit",
            description = """
                    Récupère et diffuse un fichier image produit par son nom de fichier.
                    
                    🔹 **Accès public** : Pas d'authentification JWT requise
                    🔹 **Formats supportés** : JPEG, PNG, GIF, WEBP
                    🔹 **Optimisation** : Headers de cache appropriés pour performance
                    🔹 **Sécurité** : Vérification de l'existence en base de données
                    🔹 **Performance** : Diffusion directe depuis le système de fichiers
                    
                    **Usage typique** : Affichage des images dans le catalogue produits, 
                    pages de détails produits, etc.
                    
                    **Note** : Cette API est accessible publiquement pour permettre 
                    l'affichage des images sans authentification.
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Image produit récupérée avec succès",
                    content = @Content(
                            mediaType = "image/*",
                            schema = @Schema(
                                    type = "string",
                                    format = "binary",
                                    description = "Fichier image du produit"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Image produit non trouvée",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Product image not found",
                                      "filename": "product_123_image.jpg",
                                      "message": "L'image demandée n'existe pas"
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
                                      "error": "Internal server error",
                                      "message": "Erreur lors de la lecture du fichier"
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/media/produits/{filename}")
    public ResponseEntity<Resource> getProductImage(
            @Parameter(
                    description = "Nom du fichier image produit à récupérer",
                    required = true,
                    example = "product_64f1a2b3c4d5e6f7a8b9c0d1_iphone_1234567890_abc123.jpg"
            )
            @PathVariable String filename) {

        try {
            System.out.println("🛍️ Serving product image: " + filename);

            // 1. Validation du nom de fichier (sécurité basique)
            if (filename == null || filename.trim().isEmpty()) {
                System.err.println("❌ Invalid filename provided");
                return ResponseEntity.badRequest().build();
            }

            // Empêcher la traversée de répertoires
            if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
                System.err.println("❌ Security: Invalid filename with path traversal attempt: " + filename);
                return ResponseEntity.badRequest().build();
            }

            // 2. Chercher le media par nom de fichier en base de données
            Optional<Media> mediaOpt = mediaRepository.findByImagePath(filename);
            if (mediaOpt.isEmpty()) {
                System.err.println("❌ Product image record not found in database for filename: " + filename);
                return ResponseEntity.notFound().build();
            }

            Media media = mediaOpt.get();
            System.out.println("✅ Found media record in database:");
            System.out.println("   ID: " + media.getId());
            System.out.println("   Original filename: " + media.getOriginalFilename());
            System.out.println("   Product ID: " + media.getProductId());
            System.out.println("   Content type: " + media.getContentType());
            System.out.println("   File size: " + media.getFileSize() + " bytes");

            // 3. Construire le chemin physique du fichier
            File file = Paths.get(productStoragePath + filename).toAbsolutePath().toFile();

            System.out.println("📁 Looking for file at: " + file.getAbsolutePath());

            if (!file.exists()) {
                System.err.println("❌ Product image file not found on disk: " + file.getAbsolutePath());
                return ResponseEntity.notFound().build();
            }

            if (!file.isFile()) {
                System.err.println("❌ Path exists but is not a file: " + file.getAbsolutePath());
                return ResponseEntity.notFound().build();
            }

            if (!file.canRead()) {
                System.err.println("❌ File exists but cannot be read: " + file.getAbsolutePath());
                return ResponseEntity.status(500).build();
            }

            // 4. Créer la ressource
            Resource resource = new FileSystemResource(file);

            // 5. Déterminer le content type
            String contentType = media.getContentType();
            if (contentType == null || contentType.isEmpty()) {
                // Fallback basé sur l'extension
                if (filename.toLowerCase().endsWith(".png")) {
                    contentType = "image/png";
                } else if (filename.toLowerCase().endsWith(".gif")) {
                    contentType = "image/gif";
                } else if (filename.toLowerCase().endsWith(".webp")) {
                    contentType = "image/webp";
                } else {
                    contentType = "image/jpeg"; // Default
                }
            }

            System.out.println("✅ Serving product image successfully:");
            System.out.println("   Filename: " + filename);
            System.out.println("   Content-Type: " + contentType);
            System.out.println("   File size: " + file.length() + " bytes");
            System.out.println("   Original name: " + media.getOriginalFilename());

            // 6. Retourner la ressource avec headers optimisés
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "inline; filename=\"" + media.getOriginalFilename() + "\"")
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000") // Cache 1 an
                    .header(HttpHeaders.ETAG, "\"" + media.getId() + "\"") // ETag pour cache
                    .body(resource);

        } catch (Exception e) {
            System.err.println("❌ Error serving product image '" + filename + "': " + e.getMessage());
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * GET /media/test - Endpoint de test pour vérifier l'accès au Media Service
     */
    @Operation(
            summary = "Test d'accès au Media Service",
            description = "Endpoint simple pour vérifier que le Media Service est accessible"
    )
    @GetMapping("/media/test")
    public ResponseEntity<?> testAccess() {
        try {
            System.out.println("🧪 Test endpoint accessed");

            return ResponseEntity.ok(Map.of(
                    "message", "Media Service accessible",
                    "timestamp", java.time.LocalDateTime.now().toString(),
                    "service", "media-service",
                    "status", "OK",
                    "productStoragePath", productStoragePath
            ));
        } catch (Exception e) {
            System.err.println("❌ Error in test endpoint: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of(
                    "error", "Test endpoint failed",
                    "message", e.getMessage()
            ));
        }
    }

    /**
     * GET /media/test/image/{filename} - Test spécifique pour une image
     */
    @Operation(
            summary = "Test d'accès à une image spécifique",
            description = "Endpoint de diagnostic pour vérifier l'accès à une image produit"
    )
    @GetMapping("/media/test/image/{filename}")
    public ResponseEntity<?> testImageAccess(@PathVariable String filename) {
        try {
            System.out.println("🧪 Testing image access for: " + filename);

            // Vérifier en base
            Optional<Media> mediaOpt = mediaRepository.findByImagePath(filename);
            boolean existsInDb = mediaOpt.isPresent();

            // Vérifier sur disque
            File file = Paths.get(productStoragePath + filename).toAbsolutePath().toFile();
            boolean existsOnDisk = file.exists() && file.isFile();

            return ResponseEntity.ok(Map.of(
                    "filename", filename,
                    "existsInDatabase", existsInDb,
                    "existsOnDisk", existsOnDisk,
                    "fullPath", file.getAbsolutePath(),
                    "mediaInfo", existsInDb ? mediaOpt.get() : "Not found",
                    "imageUrl", "https://localhost:8443/api/media/produits/" + filename,
                    "status", (existsInDb && existsOnDisk) ? "OK" : "PROBLEM"
            ));
        } catch (Exception e) {
            System.err.println("❌ Error testing image access: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of(
                    "error", "Test failed",
                    "message", e.getMessage()
            ));
        }
    }
}