package com.ecommerce.productservice.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * DTO pour les requêtes de création et modification de produit
 * Support pour les images via multipart/form-data
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequestDTO {

    @NotBlank(message = "Le nom du produit est obligatoire")
    @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
    private String name;

    @NotBlank(message = "La description est obligatoire")
    @Size(min = 10, max = 1000, message = "La description doit contenir entre 10 et 1000 caractères")
    private String description;

    @NotNull(message = "Le prix est obligatoire")
    @DecimalMin(value = "0.01", message = "Le prix doit être supérieur à 0")
    @DecimalMax(value = "999999.99", message = "Le prix ne peut pas dépasser 999 999,99")
    private Double price;

    @NotNull(message = "La quantité est obligatoire")
    @Min(value = 0, message = "La quantité ne peut pas être négative")
    @Max(value = 999999, message = "La quantité ne peut pas dépasser 999 999")
    private Integer quantity;

    // Images du produit (max 5)
    private List<MultipartFile> images;

    /**
     * Constructeur pour création sans images
     */
    public ProductRequestDTO(String name, String description, Double price, Integer quantity) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.quantity = quantity;
    }

    /**
     * Vérifie si des images ont été fournies
     */
    public boolean hasImages() {
        return images != null && !images.isEmpty() &&
                images.stream().anyMatch(file -> file != null && !file.isEmpty());
    }

    /**
     * Obtient le nombre d'images valides
     */
    public int getValidImageCount() {
        if (!hasImages()) return 0;
        return (int) images.stream()
                .filter(file -> file != null && !file.isEmpty())
                .count();
    }

    /**
     * Valide les images (format et taille)
     */
    public boolean areImagesValid() {
        if (!hasImages()) return true; // Pas d'images = valide

        // Vérifier le nombre max d'images
        if (getValidImageCount() > 5) {
            return false;
        }

        // Vérifier chaque image
        return images.stream()
                .filter(file -> file != null && !file.isEmpty())
                .allMatch(this::isValidImageFile);
    }

    /**
     * Valide un fichier image individuel
     */
    private boolean isValidImageFile(MultipartFile file) {
        // Vérifier la taille (2MB max)
        if (file.getSize() > 2 * 1024 * 1024) {
            return false;
        }

        // Vérifier le type de fichier
        String contentType = file.getContentType();
        return contentType != null && (
                contentType.equals("image/jpeg") ||
                        contentType.equals("image/jpg") ||
                        contentType.equals("image/png") ||
                        contentType.equals("image/gif") ||
                        contentType.equals("image/webp")
        );
    }

    /**
     * Obtient des informations sur les images pour les logs
     */
    public String getImagesInfo() {
        if (!hasImages()) return "Aucune image";

        StringBuilder info = new StringBuilder();
        info.append(getValidImageCount()).append(" image(s): ");

        images.stream()
                .filter(file -> file != null && !file.isEmpty())
                .forEach(file -> {
                    info.append(String.format("[%s - %d bytes] ",
                            file.getOriginalFilename(),
                            file.getSize()));
                });

        return info.toString();
    }

    /**
     * Obtient la taille totale des images en bytes
     */
    public long getTotalImagesSize() {
        if (!hasImages()) return 0;

        return images.stream()
                .filter(file -> file != null && !file.isEmpty())
                .mapToLong(MultipartFile::getSize)
                .sum();
    }

    /**
     * Vérifie si le produit est valide pour la création
     */
    public boolean isValidForCreation() {
        return name != null && !name.trim().isEmpty() &&
                description != null && !description.trim().isEmpty() &&
                price != null && price > 0 &&
                quantity != null && quantity >= 0 &&
                areImagesValid();
    }
}