package com.ecommerce.productservice.controller;

import com.ecommerce.productservice.dto.ProductRequestDTO;
import com.ecommerce.productservice.dto.ProductResponseDTO;
import com.ecommerce.productservice.dto.ProductUpdateRequestDTO;
import com.ecommerce.productservice.exception.ProductNotFoundException;
import com.ecommerce.productservice.exception.UnauthorizedProductAccessException;
import com.ecommerce.productservice.service.ProductService;
import com.ecommerce.productservice.service.UserServiceClient;
import com.ecommerce.productservice.util.HeaderUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Controller REST pour la gestion des produits
 * Gère la création (SELLERS uniquement) et la consultation (public) des produits
 */
@RestController
@CrossOrigin(origins = "*")
@Tag(name = "🛍️ Gestion des produits", description = "API de gestion des produits e-commerce")
public class ProductController {

    private final ProductService productService;
    private final HeaderUtil headerUtil;
    private final UserServiceClient userServiceClient;

    public ProductController(ProductService productService, HeaderUtil headerUtil, UserServiceClient userServiceClient) {
        this.productService = productService;
        this.headerUtil = headerUtil;
        this.userServiceClient = userServiceClient;
    }

    /**
     * POST /products - Créer un nouveau produit (SELLERS uniquement)
     */
    @Operation(
            summary = "Créer un nouveau produit",
            description = """
                    Crée un nouveau produit avec images optionnelles. **Réservé aux vendeurs (SELLERS)**.
                    
                    🔹 **Authentification requise** : JWT token de vendeur (SELLER)
                    🔹 **Images** : Jusqu'à 5 images (2MB max chacune)
                    🔹 **Formats supportés** : JPEG, PNG, GIF, WEBP
                    🔹 **Stockage** : Images sauvées dans `uploads/produits/`
                    
                    **Processus** :
                    1. Validation des données et permissions
                    2. Création du produit en base
                    3. Upload des images via Media Service
                    4. Mise à jour du produit avec les URLs d'images
                    """,
            security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "✅ Produit créé avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProductResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "❌ Données invalides",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Le nom du produit est obligatoire"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "❌ Authentification requise",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Token d'authentification requis"
                                    }
                                    """)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "❌ Accès refusé - Seuls les vendeurs peuvent créer des produits",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Seuls les vendeurs peuvent créer des produits"
                                    }
                                    """)
                    )
            )
    })
    @PostMapping(value = "/products", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createProduct(
            @Parameter(description = "Nom du produit", required = true, example = "iPhone 15 Pro")
            @RequestParam("name") String name,

            @Parameter(description = "Description détaillée", required = true, example = "Smartphone Apple dernière génération avec appareil photo professionnel")
            @RequestParam("description") String description,

            @Parameter(description = "Prix en euros", required = true, example = "1199.99")
            @RequestParam("price") Double price,

            @Parameter(description = "Quantité en stock", required = true, example = "50")
            @RequestParam("quantity") Integer quantity,

            @Parameter(description = "Images du produit (max 5, 2MB chacune)")
            @RequestParam(value = "images", required = false) List<MultipartFile> images,

            HttpServletRequest request) {

        try {
            // 1. Vérifier l'authentification
            if (!headerUtil.isUserAuthenticated(request)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Token d'authentification requis"));
            }

            // 2. Vérifier les permissions (SELLER uniquement)
            if (!headerUtil.canCreateProducts(request)) {
                String userRole = headerUtil.extractUserRole(request);
                System.err.println("❌ Non-SELLER attempting to create product: " +
                        headerUtil.getUserSummary(request));

                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Seuls les vendeurs peuvent créer des produits",
                                "currentRole", userRole));
            }

            String userId = headerUtil.extractUserId(request);
            String userEmail = headerUtil.extractUserEmail(request);

            System.out.println("🛍️ Product creation request from: " + userEmail + " (ID: " + userId + ")");

            // 3. Créer le DTO de requête
            ProductRequestDTO productRequest = new ProductRequestDTO();
            productRequest.setName(name);
            productRequest.setDescription(description);
            productRequest.setPrice(price);
            productRequest.setQuantity(quantity);
            productRequest.setImages(images);

            // 4. Validation manuelle des champs requis
            String validationError = validateProductRequest(productRequest);
            if (validationError != null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", validationError));
            }

            // 6. Créer le produit
            ProductResponseDTO response = productService.createProduct(productRequest, userId, userEmail);

            System.out.println("✅ Product created successfully: " + response.getSummary());

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (RuntimeException e) {
            System.err.println("❌ Product creation failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Création du produit échouée", "message", e.getMessage()));

        } catch (Exception e) {
            System.err.println("❌ Unexpected error during product creation: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur interne du serveur"));
        }
    }

    /**
     * GET /products - Récupérer tous les produits avec pagination (PUBLIC)
     */
    @Operation(
            summary = "Lister tous les produits",
            description = """
                    Récupère la liste de tous les produits avec pagination et tri. **Accès public**.
                    
                    🔹 **Pagination** : Utilise les paramètres `page` et `size`
                    🔹 **Tri** : Par défaut par date de création (plus récents en premier)
                    🔹 **Informations incluses** : Détails produit + info vendeur + URLs images
                    🔹 **Performance** : Optimisé pour l'affichage en catalogue
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Liste des produits récupérée",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "content": [...],
                                      "pageable": {...},
                                      "totalElements": 150,
                                      "totalPages": 15,
                                      "size": 10,
                                      "number": 0
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/products")
    public ResponseEntity<Page<ProductResponseDTO>> getAllProducts(
            @Parameter(description = "Numéro de page (commence à 0)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Nombre d'éléments par page", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Champ de tri", example = "createdAt")
            @RequestParam(defaultValue = "createdAt") String sortBy,

            @Parameter(description = "Direction du tri", example = "desc")
            @RequestParam(defaultValue = "desc") String sortDir) {

        try {
            // Créer la configuration de pagination
            Sort.Direction direction = sortDir.equalsIgnoreCase("desc") ?
                    Sort.Direction.DESC : Sort.Direction.ASC;

            Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

            Page<ProductResponseDTO> products = productService.getAllProducts(pageable);

            return ResponseEntity.ok(products);

        } catch (Exception e) {
            System.err.println("❌ Error fetching products: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    /**
     * GET /products/seller - Récupérer les produits du vendeur connecté (SELLERS uniquement)
     */
    @Operation(
            summary = "Récupérer mes produits",
            description = """
                Récupère tous les produits du vendeur connecté avec statistiques. **Réservé aux vendeurs (SELLERS)**.
                
                🔹 **Authentification requise** : JWT token de vendeur (SELLER)
                🔹 **Données personnelles** : Seuls les produits du vendeur connecté
                🔹 **Statistiques incluses** :
                   • Nombre total de produits
                   • Nombre total d'images
                   • Produits en stock / rupture
                🔹 **Gestion complète** : Permet visualisation avant modification/suppression
                """,
            security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Produits du vendeur récupérés",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """ 
                                {
                                  "products": [...],
                                  "statistics": {
                                    "totalProducts": 15,
                                    "totalImages": 42,
                                    "productsInStock": 12,
                                    "productsOutOfStock": 3
                                  }
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "❌ Accès refusé - Seuls les vendeurs peuvent accéder à cette fonction",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Seuls les vendeurs peuvent accéder à leurs produits"
                                }
                                """)
                    )
            )
    })
    @GetMapping("/products/seller")
    public ResponseEntity<?> getMyProducts(HttpServletRequest request) {

        try {
            // 1. Vérifier l'authentification
            if (!headerUtil.isUserAuthenticated(request)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Token d'authentification requis"));
            }

            // 2. Vérifier que c'est un SELLER
            if (!headerUtil.canCreateProducts(request)) {
                String userRole = headerUtil.extractUserRole(request);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Seuls les vendeurs peuvent accéder à leurs produits",
                                "currentRole", userRole));
            }

            String userId = headerUtil.extractUserId(request);
            String userEmail = headerUtil.extractUserEmail(request);

            System.out.println("📋 Fetching products for seller: " + userEmail + " (ID: " + userId + ")");

            // 3. Récupérer les produits avec statistiques
            Map<String, Object> result = productService.getSellerProducts(userId);

            System.out.println("✅ Retrieved seller products successfully");

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            System.err.println("❌ Error fetching seller products: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur lors de la récupération des produits"));
        }
    }

    /**
     * GET /products/seller/{sellerId} - Récupérer les produits d'un vendeur spécifique (PUBLIC)
     */
    @Operation(
            summary = "Récupérer les produits d'un vendeur",
            description = """
                Récupère tous les produits d'un vendeur spécifique. **Accès public**.
                
                🔹 **Accès public** : Consultation libre des produits d'un vendeur
                🔹 **Informations vendeur** : Inclut les détails du vendeur
                🔹 **Filtrage automatique** : Seuls les produits en stock sont affichés
                🔹 **Usage** : Pages profil vendeur, catalogue par vendeur
                """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Produits du vendeur récupérés",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "products": [...],
                                  "seller": {
                                    "id": "64f1a2b3c4d5e6f7a8b9c0d1",
                                    "name": "Boutique Tech",
                                    "email": "boutique@example.com"
                                  },
                                  "statistics": {
                                    "totalProducts": 12,
                                    "productsInStock": 12
                                  }
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Vendeur non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Vendeur non trouvé"
                                }
                                """)
                    )
            )
    })
    @GetMapping("/products/seller/{sellerId}")
    public ResponseEntity<?> getProductsBySeller(
            @Parameter(description = "ID du vendeur", required = true, example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String sellerId) {

        try {
            System.out.println("🔍 Fetching products for seller ID: " + sellerId);

            // Récupérer les produits du vendeur
            List<ProductResponseDTO> products = productService.getProductsByUserId(sellerId);

            if (products.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Aucun produit trouvé pour ce vendeur", "sellerId", sellerId));
            }

            // Récupérer les informations du vendeur (optionnel)
            UserServiceClient.UserInfo sellerInfo = userServiceClient.getUserInfo(sellerId);

            // Construire la réponse
            Map<String, Object> response = new HashMap<>();
            response.put("products", products);

            if (sellerInfo != null) {
                response.put("seller", Map.of(
                        "id", sellerId,
                        "name", sellerInfo.getName() != null ? sellerInfo.getName() : "Vendeur",
                        "email", sellerInfo.getEmail() != null ? sellerInfo.getEmail() : "Non disponible"
                ));
            }

            response.put("statistics", Map.of(
                    "totalProducts", products.size(),
                    "productsInStock", products.stream().mapToInt(p -> p.isInStock() ? 1 : 0).sum()
            ));

            System.out.println("✅ Found " + products.size() + " products for seller: " + sellerId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            System.err.println("❌ Error fetching products for seller " + sellerId + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur lors de la récupération des produits"));
        }
    }

    /**
     * GET /products/{id} - Récupérer un produit par son ID (PUBLIC)
     */
    @Operation(
            summary = "Récupérer un produit",
            description = """
                    Récupère les détails complets d'un produit par son ID. **Accès public**.
                    
                    🔹 **Informations complètes** : Toutes les données du produit
                    🔹 **Images** : URLs complètes de toutes les images
                    🔹 **Vendeur** : Informations du vendeur (nom, email)
                    🔹 **Stock** : Statut de disponibilité en temps réel
                    """
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Produit trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProductResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Produit non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                    {
                                      "error": "Produit non trouvé",
                                      "productId": "64f1a2b3c4d5e6f7a8b9c0d1"
                                    }
                                    """)
                    )
            )
    })
    @GetMapping("/products/{id}")
    public ResponseEntity<?> getProductById(
            @Parameter(description = "ID du produit", required = true, example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id) {

        try {
            Optional<ProductResponseDTO> product = productService.getProductById(id);

            if (product.isPresent()) {
                ProductResponseDTO response = product.get();
                return ResponseEntity.ok(response);
            } else {
                System.out.println("❌ Product not found: " + id);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Produit non trouvé", "productId", id));
            }

        } catch (Exception e) {
            System.err.println("❌ Error fetching product " + id + ": " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur lors de la récupération du produit"));
        }
    }

    /**
     * Validation manuelle des champs de produit
     */
    private String validateProductRequest(ProductRequestDTO request) {
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            return "Le nom du produit est obligatoire";
        }
        if (request.getName().trim().length() < 2 || request.getName().trim().length() > 100) {
            return "Le nom doit contenir entre 2 et 100 caractères";
        }
        if (request.getDescription() == null || request.getDescription().trim().isEmpty()) {
            return "La description est obligatoire";
        }
        if (request.getDescription().trim().length() < 10 || request.getDescription().trim().length() > 1000) {
            return "La description doit contenir entre 10 et 1000 caractères";
        }
        if (request.getPrice() == null || request.getPrice() <= 0) {
            return "Le prix doit être supérieur à 0";
        }
        if (request.getPrice() > 999999.99) {
            return "Le prix ne peut pas dépasser 999 999,99FCFA";
        }
        if (request.getQuantity() == null || request.getQuantity() < 0) {
            return "La quantité ne peut pas être négative";
        }
        if (request.getQuantity() > 999999) {
            return "La quantité ne peut pas dépasser 999 999";
        }
        if (request.hasImages() && !request.areImagesValid()) {
            return "Images invalides (max 5 images, 2MB chacune, formats: JPEG, PNG, GIF, WEBP)";
        }
        return null;
    }







    /**
     * PUT /products/{id} - Mettre à jour un produit existant (SELLERS uniquement)
     */
    @Operation(
            summary = "Mettre à jour un produit",
            description = """
                Met à jour un produit existant avec gestion complète des images. **Réservé aux vendeurs (SELLERS)**.
                
                🔹 **Authentification requise** : JWT token de vendeur (SELLER)
                🔹 **Propriétaire uniquement** : Seul le vendeur qui a créé le produit peut le modifier
                🔹 **Gestion d'images avancée** :
                   • Conserver des images existantes
                   • Ajouter de nouvelles images
                   • Supprimer des images spécifiques
                   • Réorganiser l'ordre des images
                🔹 **Limites** : Max 5 images, 2MB chacune
                
                **Processus** :
                1. Validation des permissions (propriétaire)
                2. Mise à jour des données de base
                3. Traitement des images (ajout/suppression/réorganisation)
                4. Nettoyage des images orphelines
                """,
            security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Produit mis à jour avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ProductResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "❌ Données invalides",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Le nom du produit est obligatoire"
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "❌ Accès refusé - Seul le propriétaire peut modifier le produit",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Vous ne pouvez modifier que vos propres produits"
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Produit non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Produit non trouvé"
                                }
                                """)
                    )
            )
    })
    @PutMapping(value = "/products/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateProduct(
            @Parameter(description = "ID du produit à modifier", required = true, example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,

            @Parameter(description = "Nom du produit", example = "iPhone 15 Pro Max")
            @RequestParam(value = "name", required = false) String name,

            @Parameter(description = "Description détaillée", example = "Smartphone Apple dernière génération")
            @RequestParam(value = "description", required = false) String description,

            @Parameter(description = "Prix en FCFA", example = "1299.99")
            @RequestParam(value = "price", required = false) Double price,

            @Parameter(description = "Quantité en stock", example = "50")
            @RequestParam(value = "quantity", required = false) Integer quantity,

            @Parameter(description = "IDs des images à conserver (séparés par virgule)", example = "id1,id3,id5")
            @RequestParam(value = "keepImageIds", required = false) String keepImageIds,

            @Parameter(description = "Nouvelles images à ajouter (max 5 au total)")
            @RequestParam(value = "newImages", required = false) List<MultipartFile> newImages,

            @Parameter(description = "Ordre final des images (IDs + 'newImageX' pour les nouvelles)", example = "id1,newImage1,id3,newImage2")
            @RequestParam(value = "imageOrder", required = false) String imageOrder,

            HttpServletRequest request) {

        try {
            // 1. Vérifier l'authentification
            if (!headerUtil.isUserAuthenticated(request)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Token d'authentification requis"));
            }

            // 2. Vérifier que c'est un SELLER
            if (!headerUtil.canCreateProducts(request)) {
                String userRole = headerUtil.extractUserRole(request);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Seuls les vendeurs peuvent modifier des produits",
                                "currentRole", userRole));
            }

            String userId = headerUtil.extractUserId(request);
            String userEmail = headerUtil.extractUserEmail(request);

            System.out.println("🔄 Product update request from: " + userEmail + " (Product ID: " + id + ")");

            // 3. Créer le DTO de mise à jour
            ProductUpdateRequestDTO updateRequest = new ProductUpdateRequestDTO();
            updateRequest.setName(name);
            updateRequest.setDescription(description);
            updateRequest.setPrice(price);
            updateRequest.setQuantity(quantity);
            updateRequest.setKeepImageIds(parseImageIds(keepImageIds));
            updateRequest.setNewImages(newImages);
            updateRequest.setImageOrder(parseImageOrder(imageOrder));

            // 4. Validation des données
            String validationError = validateProductUpdateRequest(updateRequest);
            if (validationError != null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", validationError));
            }

            // 5. Mettre à jour le produit
            ProductResponseDTO response = productService.updateProduct(id, updateRequest, userId, userEmail);

            System.out.println("✅ Product updated successfully: " + response.getSummary());

            return ResponseEntity.ok(response);

        } catch (ProductNotFoundException e) {
            System.err.println("❌ Product not found: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Produit non trouvé", "productId", id));

        } catch (UnauthorizedProductAccessException e) {
            System.err.println("❌ Unauthorized access: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Vous ne pouvez modifier que vos propres produits"));

        } catch (RuntimeException e) {
            System.err.println("❌ Product update failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Mise à jour du produit échouée", "message", e.getMessage()));

        } catch (Exception e) {
            System.err.println("❌ Unexpected error during product update: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur interne du serveur"));
        }
    }

    /**
     * Méthodes utilitaires pour le parsing des paramètres
     */
    private List<String> parseImageIds(String imageIds) {
        if (imageIds == null || imageIds.trim().isEmpty()) {
            return List.of();
        }
        return Stream.of(imageIds.split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .collect(Collectors.toList());
    }

    private List<String> parseImageOrder(String imageOrder) {
        if (imageOrder == null || imageOrder.trim().isEmpty()) {
            return List.of();
        }
        return Stream.of(imageOrder.split(","))
                .map(String::trim)
                .filter(order -> !order.isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * Validation des données de mise à jour
     */
    private String validateProductUpdateRequest(ProductUpdateRequestDTO request) {
        // Validation du nom si fourni
        if (request.getName() != null) {
            if (request.getName().trim().isEmpty()) {
                return "Le nom du produit ne peut pas être vide";
            }
            if (request.getName().trim().length() < 2 || request.getName().trim().length() > 100) {
                return "Le nom doit contenir entre 2 et 100 caractères";
            }
        }

        // Validation de la description si fournie
        if (request.getDescription() != null) {
            if (request.getDescription().trim().isEmpty()) {
                return "La description ne peut pas être vide";
            }
            if (request.getDescription().trim().length() < 10 || request.getDescription().trim().length() > 1000) {
                return "La description doit contenir entre 10 et 1000 caractères";
            }
        }

        // Validation du prix si fourni
        if (request.getPrice() != null) {
            if (request.getPrice() <= 0) {
                return "Le prix doit être supérieur à 0";
            }
            if (request.getPrice() > 999999.99) {
                return "Le prix ne peut pas dépasser 999 999,99 FCFA";
            }
        }

        // Validation de la quantité si fournie
        if (request.getQuantity() != null) {
            if (request.getQuantity() < 0) {
                return "La quantité ne peut pas être négative";
            }
            if (request.getQuantity() > 999999) {
                return "La quantité ne peut pas dépasser 999 999";
            }
        }

        // Validation des nouvelles images si fournies
        if (request.hasNewImages()) {
            if (request.getNewImages().size() > 5) {
                return "Maximum 5 nouvelles images autorisées";
            }

            for (MultipartFile image : request.getNewImages()) {
                if (image.getSize() > 2 * 1024 * 1024) {
                    return "Chaque image ne peut pas dépasser 2MB";
                }

                String contentType = image.getContentType();
                if (contentType == null || !isValidImageType(contentType)) {
                    return "Formats d'images autorisés : JPEG, PNG, GIF, WEBP";
                }
            }
        }

        // Validation du nombre total d'images (existantes + nouvelles)
        int totalImages = request.getKeepImageIds().size() +
                (request.hasNewImages() ? request.getNewImages().size() : 0);
        if (totalImages > 5) {
            return "Maximum 5 images au total autorisées par produit";
        }

        return null;
    }

    private boolean isValidImageType(String contentType) {
        return contentType.equals("image/jpeg") ||
                contentType.equals("image/jpg") ||
                contentType.equals("image/png") ||
                contentType.equals("image/gif") ||
                contentType.equals("image/webp");
    }


    /**
     * DELETE /products/{id} - Supprimer un produit existant (SELLERS uniquement)
     */
    @Operation(
            summary = "Supprimer un produit",
            description = """
                Supprime un produit existant avec toutes ses images associées. **Réservé aux vendeurs (SELLERS)**.
                
                🔹 **Authentification requise** : JWT token de vendeur (SELLER)
                🔹 **Propriétaire uniquement** : Seul le vendeur qui a créé le produit peut le supprimer
                🔹 **Suppression complète** :
                   • Suppression du produit en base de données
                   • Suppression de toutes les images associées (fichiers + base média)
                   • Nettoyage automatique des ressources
                🔹 **Action irréversible** : La suppression ne peut pas être annulée
                
                **Processus** :
                1. Validation des permissions (propriétaire)
                2. Récupération des IDs des images associées
                3. Suppression du produit en base
                4. Suppression asynchrone des images via Kafka
                5. Confirmation de la suppression
                """,
            security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "✅ Produit supprimé avec succès",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "message": "Produit supprimé avec succès",
                                  "productId": "64f1a2b3c4d5e6f7a8b9c0d1",
                                  "productName": "iPhone 15 Pro",
                                  "imagesDeleted": 3,
                                  "deletedAt": "2024-01-15T10:30:00"
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "❌ Accès refusé - Seul le propriétaire peut supprimer le produit",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Vous ne pouvez supprimer que vos propres produits"
                                }
                                """)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "❌ Produit non trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(example = """
                                {
                                  "error": "Produit non trouvé"
                                }
                                """)
                    )
            )
    })
    @DeleteMapping("/products/{id}")
    public ResponseEntity<?> deleteProduct(
            @Parameter(description = "ID du produit à supprimer", required = true, example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            HttpServletRequest request) {

        try {
            // 1. Vérifier l'authentification
            if (!headerUtil.isUserAuthenticated(request)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Token d'authentification requis"));
            }

            // 2. Vérifier que c'est un SELLER
            if (!headerUtil.canCreateProducts(request)) {
                String userRole = headerUtil.extractUserRole(request);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Seuls les vendeurs peuvent supprimer des produits",
                                "currentRole", userRole));
            }

            String userId = headerUtil.extractUserId(request);
            String userEmail = headerUtil.extractUserEmail(request);

            System.out.println("🗑️ Product deletion request from: " + userEmail + " (Product ID: " + id + ")");

            // 3. Supprimer le produit
            Map<String, Object> result = productService.deleteProduct(id, userId, userEmail);

            System.out.println("✅ Product deleted successfully: " + result.get("productName"));

            return ResponseEntity.ok(result);

        } catch (ProductNotFoundException e) {
            System.err.println("❌ Product not found: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Produit non trouvé", "productId", id));

        } catch (UnauthorizedProductAccessException e) {
            System.err.println("❌ Unauthorized deletion attempt: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Vous ne pouvez supprimer que vos propres produits"));

        } catch (RuntimeException e) {
            System.err.println("❌ Product deletion failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Suppression du produit échouée", "message", e.getMessage()));

        } catch (Exception e) {
            System.err.println("❌ Unexpected error during product deletion: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Erreur interne du serveur"));
        }
    }
}