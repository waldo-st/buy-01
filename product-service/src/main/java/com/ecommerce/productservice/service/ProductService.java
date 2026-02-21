package com.ecommerce.productservice.service;

import com.ecommerce.productservice.dto.ProductRequestDTO;
import com.ecommerce.productservice.dto.ProductResponseDTO;
import com.ecommerce.productservice.dto.ProductUpdateRequestDTO;
import com.ecommerce.productservice.event.ProductImageEvents;
import com.ecommerce.productservice.exception.ProductNotFoundException;
import com.ecommerce.productservice.exception.UnauthorizedProductAccessException;
import com.ecommerce.productservice.model.Product;
import com.ecommerce.productservice.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service pour la gestion des produits
 * Gère la création, lecture, mise à jour et suppression des produits
 */
@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductImageEventService productImageEventService; // Kafka pour upload
    private final MediaServiceClient mediaServiceClient; // HTTP pour récupérer URLs
    private final UserServiceClient userServiceClient;
    private final ProductImageDeleteService productImageDeleteService;

    public ProductService(ProductRepository productRepository,
                          ProductImageEventService productImageEventService,
                          MediaServiceClient mediaServiceClient, // GARDER pour les URLs
                          UserServiceClient userServiceClient,
                          ProductImageDeleteService productImageDeleteService) {
        this.productRepository = productRepository;
        this.productImageEventService = productImageEventService;
        this.mediaServiceClient = mediaServiceClient; // GARDER
        this.userServiceClient = userServiceClient;
        this.productImageDeleteService =productImageDeleteService;
    }

    /**
     * Crée un nouveau produit avec images optionnelles
     */
    @Transactional
    public ProductResponseDTO createProduct(ProductRequestDTO request, String userId, String userEmail) {
        System.out.println("🛍️ Creating product for user: " + userId);
        System.out.println("📋 Product info: " + request.getName() + " - " + request.getPrice() + "FCFA"); // FIX: getPrice() au lieu de getFormattedPrice()
        System.out.println("📸 Images: " + request.getImagesInfo());

        try {
            // 1. Validation des données
            validateProductRequest(request);

            // 2. Créer l'entité Product
            Product product = createProductEntity(request, userId);
            Product savedProduct = productRepository.save(product);

            System.out.println("✅ Product created in database: " + savedProduct.getId());

            // 3. Traiter les images si présentes
            List<String> mediaIds = new ArrayList<>();
            if (request.hasImages()) {
                // FIX: Ajouter userEmail comme 4ème paramètre
                mediaIds = processProductImages(request, savedProduct.getId(), userId, userEmail);

                if (!mediaIds.isEmpty()) {
                    // Mettre à jour le produit avec les IDs des médias
                    savedProduct.setMediaIds(mediaIds);
                    savedProduct = productRepository.save(savedProduct);
                    System.out.println("📸 Product updated with " + mediaIds.size() + " images");
                }
            }

            // 4. Convertir en DTO de réponse
            ProductResponseDTO response = convertToResponseDTO(savedProduct);

            System.out.println("✅ Product creation completed: " + response.getSummary());
            return response;

        } catch (Exception e) {
            System.err.println("❌ Product creation failed: " + e.getMessage());
            throw new RuntimeException("Échec de la création du produit: " + e.getMessage());
        }
    }

    /**
     * Récupère tous les produits avec pagination
     */
    public Page<ProductResponseDTO> getAllProducts(Pageable pageable) {
        System.out.println("📖 Fetching products with pagination: " + pageable);

        Page<Product> products = productRepository.findAll(pageable);

        return products.map(this::convertToResponseDTO);
    }

    /**
     * Récupère un produit par son ID
     */
    public Optional<ProductResponseDTO> getProductById(String id) {
        System.out.println("🔍 Fetching product by ID: " + id);

        Optional<Product> product = productRepository.findById(id);

        if (product.isPresent()) {
            ProductResponseDTO response = convertToResponseDTO(product.get());
            System.out.println("✅ Product found: " + response.getSummary());
            return Optional.of(response);
        } else {
            System.out.println("❌ Product not found: " + id);
            return Optional.empty();
        }
    }

    /**
     * Récupère les produits d'un vendeur spécifique
     */
    public List<ProductResponseDTO> getProductsByUserId(String userId) {
        System.out.println("🔍 Fetching products for seller: " + userId);

        List<Product> products = productRepository.findByUserId(userId);

        List<ProductResponseDTO> responses = products.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());

        System.out.println("✅ Found " + responses.size() + " products for seller: " + userId);
        return responses;
    }

    /**
     * Recherche des produits par nom
     */
    public List<ProductResponseDTO> searchProductsByName(String name) {
        System.out.println("🔍 Searching products by name: " + name);

        List<Product> products = productRepository.findByNameContainingIgnoreCase(name);

        List<ProductResponseDTO> responses = products.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());

        System.out.println("✅ Found " + responses.size() + " products matching: " + name);
        return responses;
    }

    /**
     * Recherche des produits dans une fourchette de prix
     */
    public List<ProductResponseDTO> getProductsByPriceRange(Double minPrice, Double maxPrice) {
        System.out.println("🔍 Searching products by price range: " + minPrice + " - " + maxPrice);

        List<Product> products = productRepository.findByPriceBetween(minPrice, maxPrice);

        List<ProductResponseDTO> responses = products.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());

        System.out.println("✅ Found " + responses.size() + " products in price range");
        return responses;
    }

    /**
     * Récupère les produits en stock
     */
    public List<ProductResponseDTO> getProductsInStock() {
        System.out.println("🔍 Fetching products in stock");

        List<Product> products = productRepository.findByQuantityGreaterThan(0);

        List<ProductResponseDTO> responses = products.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());

        System.out.println("✅ Found " + responses.size() + " products in stock");
        return responses;
    }

    /**
     * Valide les données de la requête produit
     */
    private void validateProductRequest(ProductRequestDTO request) {
        if (!request.isValidForCreation()) {
            throw new RuntimeException("Données de produit invalides");
        }

        if (request.hasImages() && !request.areImagesValid()) {
            throw new RuntimeException("Images invalides (max 5 images, 2MB chacune, formats: JPEG, PNG, GIF, WEBP)");
        }
    }

    /**
     * Crée une entité Product à partir du DTO
     */
    private Product createProductEntity(ProductRequestDTO request, String userId) {
        return Product.builder()
                .name(request.getName().trim())
                .description(request.getDescription().trim())
                .price(request.getPrice())
                .quantity(request.getQuantity())
                .userId(userId)
                .mediaIds(new ArrayList<>())
                .build();
    }

    /**
     * Traite les images du produit via Media Service (VERSION KAFKA)
     */
    private List<String> processProductImages(ProductRequestDTO request, String productId, String userId, String userEmail) {
        List<String> mediaIds = new ArrayList<>();

        try {
            System.out.println("📸 Processing " + request.getValidImageCount() + " images for product: " + productId);

            // Utiliser Kafka au lieu d'HTTP direct
            ProductImageEventService.ProductImageResult result =
                    productImageEventService.processProductImages(request.getImages(), productId, userId, userEmail);

            if (result.isSuccess() && result.getProcessedImages() != null) {
                for (ProductImageEvents.ProcessedImage processedImage : result.getProcessedImages()) {
                    mediaIds.add(processedImage.getMediaId());
                    System.out.println("✅ Image processed via Kafka: " + processedImage.getOriginalFilename() +
                            " -> " + processedImage.getMediaId());
                }

                System.out.println("📸 Successfully processed " + mediaIds.size() + " images via Kafka");
            } else {
                System.err.println("❌ Kafka image processing failed: " + result.getErrorMessage());
            }

        } catch (Exception e) {
            System.err.println("❌ Error processing images via Kafka: " + e.getMessage());
            // Ne pas faire échouer la création du produit pour un problème d'images
        }

        return mediaIds;
    }

    /**
     * Convertit un Product en ProductResponseDTO
     */
    private ProductResponseDTO convertToResponseDTO(Product product) {
        // Construire les URLs des images via MediaServiceClient (HTTP)
        List<String> imageUrls = mediaServiceClient.buildProductImageUrls(product.getMediaIds());

        // Récupérer les informations du vendeur
        UserServiceClient.UserInfo sellerInfo = userServiceClient.getUserInfo(product.getUserId());

        ProductResponseDTO dto = new ProductResponseDTO(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getQuantity(),
                product.getUserId(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );

        // Ajouter les informations supplémentaires
        dto.setImageUrls(imageUrls);

        if (sellerInfo != null) {
            dto.setSellerName(sellerInfo.getName());
            dto.setSellerEmail(sellerInfo.getEmail());
        }

        dto.updateCalculatedFields();

        return dto;
    }



    // À ajouter dans ProductService.java

    /**
     * Met à jour un produit existant avec gestion avancée des images
     */
    @Transactional
    public ProductResponseDTO updateProduct(String productId, ProductUpdateRequestDTO request,
                                            String userId, String userEmail) {

        System.out.println("🔄 Updating product: " + productId + " by user: " + userEmail);
        System.out.println("📋 Changes: " + request.getChangesSummary());
        System.out.println("📸 Images: " + request.getNewImagesInfo());

        try {
            // 1. Récupérer le produit existant
            Product existingProduct = productRepository.findById(productId)
                    .orElseThrow(() -> new ProductNotFoundException(productId, userId));

            // 2. Vérifier les permissions (seul le propriétaire peut modifier)
            if (existingProduct.belongsToAUser(userId)) {
                throw new UnauthorizedProductAccessException(productId, userId, existingProduct.getUserId());
            }

            System.out.println("✅ Product ownership verified: " + existingProduct.getName());

            // 3. Sauvegarder les anciens mediaIds pour cleanup
            List<String> oldMediaIds = new ArrayList<>(existingProduct.getMediaIds());

            // 4. Mettre à jour les champs de base
            updateBasicFields(existingProduct, request);

            // 5. Traiter les changements d'images
            if (request.hasImageChanges()) {
                List<String> newMediaIds = processImageChanges(request, existingProduct, userId, userEmail);
                existingProduct.setMediaIds(newMediaIds);
            }

            // 6. Sauvegarder les modifications
            Product updatedProduct = productRepository.save(existingProduct);

            // 7. Nettoyer les images orphelines en arrière-plan
            cleanupOrphanedImages(updatedProduct.getId(), oldMediaIds, updatedProduct.getMediaIds(),
                    userId, userEmail);

            // 8. Convertir en DTO de réponse
            ProductResponseDTO response = convertToResponseDTO(updatedProduct);

            System.out.println("✅ Product update completed: " + response.getSummary());
            return response;

        } catch (ProductNotFoundException | UnauthorizedProductAccessException e) {
            // Re-lancer les exceptions métier
            throw e;
        } catch (Exception e) {
            System.err.println("❌ Product update failed: " + e.getMessage());
            throw new RuntimeException("Échec de la mise à jour du produit: " + e.getMessage(), e);
        }
    }

    /**
     * Met à jour les champs de base du produit
     */
    private void updateBasicFields(Product product, ProductUpdateRequestDTO request) {
        if (request.getName() != null) {
            product.setName(request.getName().trim());
            System.out.println("📝 Updated name: " + product.getName());
        }

        if (request.getDescription() != null) {
            product.setDescription(request.getDescription().trim());
            System.out.println("📝 Updated description (length: " + product.getDescription().length() + ")");
        }

        if (request.getPrice() != null) {
            product.setPrice(request.getPrice());
            System.out.println("📝 Updated price: " + product.getPrice() + " FCFA");
        }

        if (request.getQuantity() != null) {
            product.setQuantity(request.getQuantity());
            System.out.println("📝 Updated quantity: " + product.getQuantity());
        }
    }

    /**
     * Traite les changements d'images (ajout, suppression, réorganisation)
     */
    private List<String> processImageChanges(ProductUpdateRequestDTO request, Product product,
                                             String userId, String userEmail) {

        System.out.println("📸 Processing image changes for product: " + product.getId());

        // 1. Récupérer les images à conserver
        List<String> keepIds = new ArrayList<>();
        if (request.hasKeepImages()) {
            keepIds = request.getKeepImageIds().stream()
                    .filter(id -> product.getMediaIds().contains(id))
                    .collect(Collectors.toList());
            System.out.println("📷 Keeping existing images: " + keepIds);
        }

        // 2. Uploader les nouvelles images
        List<String> newIds = new ArrayList<>();
        if (request.hasNewImages()) {
            newIds = uploadNewImages(request.getNewImages(), product.getId(), userId, userEmail);
            System.out.println("📷 New images uploaded: " + newIds);
        }

        // 3. Combiner toutes les images disponibles
        Map<String, String> allImages = new HashMap<>();

        // Ajouter les images existantes
        for (String keepId : keepIds) {
            allImages.put(keepId, keepId);
        }

        // Ajouter les nouvelles images avec placeholders
        for (int i = 0; i < newIds.size(); i++) {
            String placeholder = "newImage" + (i + 1);
            allImages.put(placeholder, newIds.get(i));
            System.out.println("   Mapping: " + placeholder + " -> " + newIds.get(i));
        }

        // 4. Appliquer l'ordre si spécifié
        List<String> finalOrder = new ArrayList<>();

        if (request.hasImageOrder()) {
            System.out.println("🔄 Applying custom order: " + request.getImageOrder());

            // Résoudre l'ordre demandé
            for (String orderItem : request.getImageOrder()) {
                String actualId = allImages.get(orderItem);
                if (actualId != null) {
                    finalOrder.add(actualId);
                    System.out.println("   " + orderItem + " -> " + actualId);
                }
            }

            // Ajouter les images non mentionnées dans l'ordre à la fin
            for (String imageId : allImages.values()) {
                if (!finalOrder.contains(imageId)) {
                    finalOrder.add(imageId);
                    System.out.println("   Adding remaining: " + imageId);
                }
            }
        } else {
            // Pas d'ordre spécifié : garder les existantes puis ajouter les nouvelles
            finalOrder.addAll(keepIds);
            finalOrder.addAll(newIds);
            System.out.println("📷 Using default order (existing + new)");
        }

        // 5. Validation
        if (finalOrder.size() > 5) {
            throw new RuntimeException("Maximum 5 images autorisées par produit");
        }

        System.out.println("✅ Final image order: " + finalOrder);
        return finalOrder;
    }

    /**
     * Upload les nouvelles images via Kafka
     */
    private List<String> uploadNewImages(List<MultipartFile> images, String productId, String userId, String userEmail) {
        try {
            System.out.println("📤 Uploading " + images.size() + " new images for product: " + productId);

            ProductImageEventService.ProductImageResult result =
                    productImageEventService.processProductImages(images, productId, userId, userEmail);

            if (result.isSuccess() && result.getProcessedImages() != null) {
                List<String> newMediaIds = result.getProcessedImages().stream()
                        .map(ProductImageEvents.ProcessedImage::getMediaId)
                        .collect(Collectors.toList());

                System.out.println("✅ Successfully uploaded " + newMediaIds.size() + " images");
                return newMediaIds;
            } else {
                System.err.println("❌ Image upload failed: " + result.getErrorMessage());
                throw new RuntimeException("Échec de l'upload des images: " + result.getErrorMessage());
            }

        } catch (Exception e) {
            System.err.println("❌ Error uploading new images: " + e.getMessage());
            throw new RuntimeException("Erreur lors de l'upload des nouvelles images", e);
        }
    }

    /**
     * Applique l'ordre spécifié aux images
     */
    private List<String> applyImageOrder(List<String> mediaIds, List<String> imageOrder) {
        List<String> orderedIds = new ArrayList<>();

        // Créer un map pour mapper les nouvelles images par index
        Map<String, String> newImageMap = new HashMap<>();
        int newImageIndex = 0;

        for (String mediaId : mediaIds) {
            if (!imageOrder.contains(mediaId)) {
                // C'est une nouvelle image, créer un placeholder
                newImageMap.put("newImage" + (newImageIndex + 1), mediaId);
                newImageIndex++;
            }
        }

        // Appliquer l'ordre spécifié
        for (String orderItem : imageOrder) {
            if (orderItem.startsWith("newImage")) {
                // C'est une nouvelle image
                String mediaId = newImageMap.get(orderItem);
                if (mediaId != null) {
                    orderedIds.add(mediaId);
                }
            } else {
                // C'est une image existante
                if (mediaIds.contains(orderItem)) {
                    orderedIds.add(orderItem);
                }
            }
        }

        return orderedIds;
    }

    /**
     * Nettoie les images orphelines en arrière-plan via Kafka
     */
    private void cleanupOrphanedImages(String productId, List<String> oldMediaIds, List<String> newMediaIds,
                                       String userId, String userEmail) {
        try {
            List<String> orphanedIds = oldMediaIds.stream()
                    .filter(id -> !newMediaIds.contains(id))
                    .toList();

            if (!orphanedIds.isEmpty()) {
                System.out.println("🧹 Cleaning up " + orphanedIds.size() + " orphaned images: " + orphanedIds);

                // Utiliser le service de suppression Kafka
                productImageDeleteService.deleteOrphanedImages(
                        productId, userId, userEmail, oldMediaIds, newMediaIds);
            }
        } catch (Exception e) {
            System.err.println("⚠️ Error cleaning up orphaned images: " + e.getMessage());
            // Ne pas faire échouer l'opération principale
        }
    }

    /**
     * Supprime un produit existant avec toutes ses images associées
     */
    @Transactional
    public Map<String, Object> deleteProduct(String productId, String userId, String userEmail) {

        System.out.println("🗑️ Deleting product: " + productId + " by user: " + userEmail);

        try {
            // 1. Récupérer le produit existant
            Product existingProduct = productRepository.findById(productId)
                    .orElseThrow(() -> new ProductNotFoundException(productId, userId));

            // 2. Vérifier les permissions (seul le propriétaire peut supprimer)
            if (existingProduct.belongsToAUser(userId)) {
                throw new UnauthorizedProductAccessException(productId, userId, existingProduct.getUserId());
            }

            System.out.println("✅ Product ownership verified: " + existingProduct.getName());
            System.out.println("📸 Product has " + existingProduct.getImageCount() + " images to delete");

            // 3. Sauvegarder les informations pour la réponse
            String productName = existingProduct.getName();
            List<String> mediaIds = new ArrayList<>(existingProduct.getMediaIds());
            int imageCount = existingProduct.getImageCount();
            LocalDateTime deletedAt = LocalDateTime.now();

            // 4. Supprimer le produit de la base de données
            productRepository.deleteById(productId);

            System.out.println("✅ Product deleted from database: " + productId);

            // 5. Supprimer toutes les images associées en arrière-plan (asynchrone)
            if (!mediaIds.isEmpty()) {
                System.out.println("🧹 Requesting deletion of all product images: " + mediaIds);
                productImageDeleteService.deleteAllProductImages(productId, userId, userEmail, mediaIds);
            } else {
                System.out.println("ℹ️ No images to delete for product: " + productId);
            }

            // 6. Construire la réponse de succès
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Produit supprimé avec succès");
            response.put("productId", productId);
            response.put("productName", productName);
            response.put("imagesDeleted", imageCount);
            response.put("deletedAt", deletedAt.toString());
            response.put("userId", userId);
            response.put("userEmail", userEmail);

            System.out.println("✅ Product deletion completed successfully:");
            System.out.println("   Product: " + productName + " (ID: " + productId + ")");
            System.out.println("   Images to delete: " + imageCount);
            System.out.println("   Deleted by: " + userEmail);

            return response;

        } catch (ProductNotFoundException | UnauthorizedProductAccessException e) {
            // Re-lancer les exceptions métier
            throw e;
        } catch (Exception e) {
            System.err.println("❌ Product deletion failed: " + e.getMessage());
            throw new RuntimeException("Échec de la suppression du produit: " + e.getMessage(), e);
        }
    }

    /**
     * Récupère les produits d'un vendeur avec statistiques
     */
    public Map<String, Object> getSellerProducts(String userId) {
        System.out.println("📊 Fetching products and stats for seller: " + userId);

        List<Product> products = productRepository.findByUserId(userId);

        List<ProductResponseDTO> productDTOs = products.stream()
                .map(this::convertToResponseDTO)
                .collect(Collectors.toList());

        // Calculer les statistiques
        int totalProducts = products.size();
        int totalImages = products.stream()
                .mapToInt(Product::getImageCount)
                .sum();
        int productsInStock = (int) products.stream()
                .filter(Product::isInStock)
                .count();
        int productsOutOfStock = totalProducts - productsInStock;

        Map<String, Object> response = new HashMap<>();
        response.put("products", productDTOs);
        response.put("statistics", Map.of(
                "totalProducts", totalProducts,
                "totalImages", totalImages,
                "productsInStock", productsInStock,
                "productsOutOfStock", productsOutOfStock
        ));

        System.out.println("📊 Seller stats - Products: " + totalProducts + ", Images: " + totalImages);

        return response;
    }
}