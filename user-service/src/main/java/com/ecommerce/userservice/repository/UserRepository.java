package com.ecommerce.userservice.repository;

import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * ✅ Repository pour l'entité User
 */
@Repository
public interface UserRepository extends MongoRepository<User, String> {

    /**
     * Recherche un utilisateur par email (utilisé pour l'authentification)
     * @param email L'email à rechercher
     * @return Optional<User> - présent si trouvé, vide sinon
     */
    Optional<User> findByEmail(String email);

    /**
     * Vérifie si un email existe déjà (pour éviter les doublons)
     * @param email L'email à vérifier
     * @return true si l'email existe, false sinon
     */
    boolean existsByEmail(String email);

    /**
     * Recherche des utilisateurs par rôle
     * @param role Le rôle à rechercher (CLIENT ou SELLER)
     * @return Liste des utilisateurs ayant ce rôle
     */
    List<User> findByRole(UserRole role);

    /**
     * Recherche des utilisateurs par nom (insensible à la casse)
     * @param name Le nom à rechercher
     * @return Liste des utilisateurs dont le nom contient la chaîne
     */
    @Query("{'name': {$regex: ?0, $options: 'i'}}")
    List<User> findByNameContainingIgnoreCase(String name);

    /**
     * Compte le nombre d'utilisateurs par rôle
     * @param role Le rôle à compter
     * @return Le nombre d'utilisateurs ayant ce rôle
     */
    long countByRole(UserRole role);

}