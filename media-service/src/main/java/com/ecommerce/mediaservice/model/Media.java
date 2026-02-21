package com.ecommerce.mediaservice.model;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.LocalDateTime;

/**
 * Entité Media représentant un fichier média (image)
 */
@Document(collection = "media")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Media {

    @Id
    private String id;

    @Field("image_path")
    private String imagePath;

    @Field("product_id")
    @Indexed
    private String productId;

    @Field("original_filename")
    private String originalFilename;

    @Field("file_size")
    private Long fileSize;

    @Field("content_type")
    private String contentType;

    @Field("uploaded_by")
    @Indexed
    private String uploadedBy;

    @Field("created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Constructeur personnalisé pour créer un Média avec timestamp automatique
     */
    public Media(String imagePath, String productId, String originalFilename,
                 Long fileSize, String contentType, String uploadedBy) {
        this.imagePath = imagePath;
        this.productId = productId;
        this.originalFilename = originalFilename;
        this.fileSize = fileSize;
        this.contentType = contentType;
        this.uploadedBy = uploadedBy;
        this.createdAt = LocalDateTime.now();
    }

}