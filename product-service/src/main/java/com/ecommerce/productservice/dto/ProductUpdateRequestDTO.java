package com.ecommerce.productservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * DTO pour les requêtes de mise à jour de produit
 * Gère la mise à jour partielle avec gestion avancée des images
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductUpdateRequestDTO {

    // Champs de base du produit (tous optionnels)
    private String name;
    private String description;
    private Double price;
    private Integer quantity;

    // Gestion avancée des images
    private List<String> keepImageIds;
    private List<MultipartFile> newImages;
    private List<String> imageOrder;

    /**
     * Vérifie si des nouvelles images sont fournies
     */
    public boolean hasNewImages() {
        return newImages != null && !newImages.isEmpty() &&
                newImages.stream().anyMatch(file -> file != null && !file.isEmpty());
    }

    /**
     * Vérifie si des images doivent être conservées
     */
    public boolean hasKeepImages() {
        return keepImageIds != null && !keepImageIds.isEmpty();
    }

    /**
     * Vérifie si un ordre d'images est spécifié
     */
    public boolean hasImageOrder() {
        return imageOrder != null && !imageOrder.isEmpty();
    }

    /**
     * Vérifie si des changements d'images sont demandés
     */
    public boolean hasImageChanges() {
        return hasNewImages() || hasKeepImages() || hasImageOrder();
    }

    /**
     * Vérifie si des champs de base sont modifiés
     */
    public boolean hasBasicFieldChanges() {
        return name != null || description != null || price != null || quantity != null;
    }

    /**
     * Vérifie si la requête contient des modifications
     */
    public boolean hasAnyChanges() {
        return hasBasicFieldChanges() || hasImageChanges();
    }

    /**
     * Obtient le nombre total d'images après mise à jour
     */
    public int getTotalImageCount() {
        int keepCount = keepImageIds != null ? keepImageIds.size() : 0;
        int newCount = hasNewImages() ? (int) newImages.stream().filter(f -> f != null && !f.isEmpty()).count() : 0;
        return keepCount + newCount;
    }

    /**
     * Obtient des informations sur les nouvelles images pour les logs
     */
    public String getNewImagesInfo() {
        if (!hasNewImages()) return "Aucune nouvelle image";

        StringBuilder info = new StringBuilder();
        info.append(newImages.size()).append(" nouvelle(s) image(s): ");

        newImages.stream()
                .filter(file -> file != null && !file.isEmpty())
                .forEach(file -> {
                    info.append(String.format("[%s - %d bytes] ",
                            file.getOriginalFilename(),
                            file.getSize()));
                });

        return info.toString();
    }

    /**
     * Obtient un résumé des changements pour les logs
     */
    public String getChangesSummary() {
        StringBuilder summary = new StringBuilder();

        if (name != null) summary.append("name, ");
        if (description != null) summary.append("description, ");
        if (price != null) summary.append("price, ");
        if (quantity != null) summary.append("quantity, ");
        if (hasImageChanges()) summary.append("images, ");

        String result = summary.toString();
        return result.isEmpty() ? "Aucune modification" :
                "Modifications: " + result.substring(0, result.length() - 2);
    }
}