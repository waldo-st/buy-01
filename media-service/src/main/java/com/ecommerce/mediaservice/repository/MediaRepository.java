package com.ecommerce.mediaservice.repository;

import com.ecommerce.mediaservice.model.Media;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository pour l'entité Media
 */
@Repository
public interface MediaRepository extends MongoRepository<Media, String> {

    /**
     * Trouve une entité multimédia par son chemin d'accès à l'image.
     *
     * @param imagePath le chemin de l'image à rechercher
     * @return Un Optional contenant l'entité média si trouvée, ou un Optional vide si non trouvée.
     */
    Optional<Media> findByImagePath(String imagePath);

}