package com.ecommerce.productservice.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

/**
 * Entité Product représentant un produit.
 * Stockée dans la collection "products" de la base "ecommerce_products"
 */
@Document(collection = "products")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    private String id;

    @Field("name")
    @Indexed
    private String name;

    @Field("description")
    private String description;

    @Field("price")
    @Indexed
    private Double price;

    @Field("quantity")
    private Integer quantity;

    @Field("user_id")
    @Indexed
    private String userId;

    @Field("media_ids")
    @Builder.Default
    private List<String> mediaIds = new ArrayList<>();

    @Field("created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Field("updated_at")
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    /**
     * Constructeur personnalisé pour créer un Product avec timestamps automatiques
     */
    public Product(String name, String description, Double price, Integer quantity, String userId) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.quantity = quantity;
        this.userId = userId;
        this.mediaIds = new ArrayList<>();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Méthodes personnalisées pour mettre à jour updatedAt automatiquement
    public void setName(String name) {
        this.name = name;
        this.updatedAt = LocalDateTime.now();
    }

    public void setDescription(String description) {
        this.description = description;
        this.updatedAt = LocalDateTime.now();
    }

    public void setPrice(Double price) {
        this.price = price;
        this.updatedAt = LocalDateTime.now();
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
        this.updatedAt = LocalDateTime.now();
    }

    public void setUserId(String userId) {
        this.userId = userId;
        this.updatedAt = LocalDateTime.now();
    }

    public void setMediaIds(List<String> mediaIds) {
        this.mediaIds = mediaIds;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si le produit appartient à l'utilisateur spécifié
     */
    public boolean belongsToAUser(String userId) {
        return this.userId == null || !this.userId.equals(userId);
    }

    /**
     * Vérifie si le produit est en stock
     */
    public boolean isInStock() {
        return quantity != null && quantity > 0;
    }

    /**
     * Obtient le nombre d'images associées
     */
    public int getImageCount() {
        return mediaIds != null ? mediaIds.size() : 0;
    }
}