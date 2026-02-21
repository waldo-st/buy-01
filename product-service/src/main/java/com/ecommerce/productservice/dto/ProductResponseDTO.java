package com.ecommerce.productservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO pour les réponses de produit
 * Inclut les URLs des images construites via le Media Service
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponseDTO {

    private String id;
    private String name;
    private String description;
    private Double price;
    private Integer quantity;
    private String userId;
    private String sellerName;
    private String sellerEmail;
    private List<String> imageUrls;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Informations calculées
    private boolean inStock;
    private String formattedPrice;
    private int imageCount;

    /**
     * Constructeur pour création rapide avec informations de base
     */
    public ProductResponseDTO(String id, String name, String description, Double price,
                              Integer quantity, String userId, LocalDateTime createdAt,
                              LocalDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.quantity = quantity;
        this.userId = userId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;

        // Calculer les champs dérivés
        this.inStock = quantity != null && quantity > 0;
        this.formattedPrice = price != null ? String.format("%.2f FCFA", price) : "Prix non défini";
        this.imageCount = imageUrls != null ? imageUrls.size() : 0;
    }

    /**
     * Met à jour les informations calculées
     */
    public void updateCalculatedFields() {
        this.inStock = quantity != null && quantity > 0;
        this.formattedPrice = price != null ? String.format("%.2f FCFA", price) : "Prix non défini";
        this.imageCount = imageUrls != null ? imageUrls.size() : 0;
    }

    /**
     * Définit les URLs d'images et met à jour le compteur
     */
    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls;
        this.imageCount = imageUrls != null ? imageUrls.size() : 0;
    }

    /**
     * Définit la quantité et met à jour le statut stock
     */
    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
        this.inStock = quantity != null && quantity > 0;
    }

    /**
     * Définit le prix et met à jour le prix formaté
     */
    public void setPrice(Double price) {
        this.price = price;
        this.formattedPrice = price != null ? String.format("%.2f FCFA", price) : "Prix non défini";
    }

    /**
     * Vérifie si le produit a des images
     */
    public boolean hasImages() {
        return imageUrls != null && !imageUrls.isEmpty();
    }

    /**
     * Obtient l'URL de la première image (image principale)
     */
    public String getPrimaryImageUrl() {
        return hasImages() ? imageUrls.get(0) : null;
    }

    /**
     * Obtient les URLs des images secondaires (sans la première)
     */
    public List<String> getSecondaryImageUrls() {
        if (!hasImages() || imageUrls.size() <= 1) {
            return List.of();
        }
        return imageUrls.subList(1, imageUrls.size());
    }

    /**
     * Vérifie si le produit appartient au vendeur spécifié
     */
    public boolean belongsToSeller(String sellerId) {
        return userId != null && userId.equals(sellerId);
    }

    /**
     * Obtient un résumé du produit pour les logs
     */
    public String getSummary() {
        return String.format("Product[id=%s, name='%s', price=%.2fFCFA, quantity=%d, images=%d]",
                id, name, price, quantity, imageCount);
    }

    /**
     * Obtient les informations du vendeur formatées
     */
    public String getSellerInfo() {
        if (sellerName != null && sellerEmail != null) {
            return String.format("%s (%s)", sellerName, sellerEmail);
        } else if (sellerName != null) {
            return sellerName;
        } else if (sellerEmail != null) {
            return sellerEmail;
        } else {
            return "Vendeur inconnu";
        }
    }

    /**
     * Obtient le statut du stock formaté
     */
    public String getStockStatus() {
        if (quantity == null) {
            return "Quantité non définie";
        } else if (quantity == 0) {
            return "Rupture de stock";
        } else if (quantity <= 5) {
            return "Stock faible (" + quantity + " restant" + (quantity > 1 ? "s" : "") + ")";
        } else {
            return "En stock (" + quantity + " disponible" + (quantity > 1 ? "s" : "") + ")";
        }
    }
}