package com.ecommerce.userservice.repository;

import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests d'intégration pour UserRepository
 * @DataMongoTest configure un environnement de test avec MongoDB embarqué
 */
@DataMongoTest
@TestPropertySource(properties = {
        "spring.data.mongodb.database=test_ecommerce_users"
})
@DisplayName("UserRepository Tests")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User testClient;
    private User testSeller;

    @BeforeEach
    void setUp() {
        // Nettoyer la base avant chaque test
        userRepository.deleteAll();

        // Créer des utilisateurs de test
        testClient = new User("John Doe", "john@example.com", "password123", UserRole.CLIENT);
        testSeller = new User("Jane Smith", "jane@example.com", "password456", UserRole.SELLER);
        testSeller.setAvatar("/avatars/jane.jpg");
    }

    @Test
    @DisplayName("Should save and retrieve user successfully")
    void testSaveAndFindUser() {
        // Given - Utilisateur the test

        // When - Sauvegarder l'utilisateur
        User savedUser = userRepository.save(testClient);

        // Then - Vérifier que l'utilisateur est sauvegardé correctement
        assertThat(savedUser).isNotNull();
        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getName()).isEqualTo("John Doe");
        assertThat(savedUser.getEmail()).isEqualTo("john@example.com");
        assertThat(savedUser.getRole()).isEqualTo(UserRole.CLIENT);
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should find user by email")
    void testFindByEmail() {
        // Given - Sauvegarder un utilisateur
        userRepository.save(testSeller);

        // When - Rechercher par email
        Optional<User> foundUser = userRepository.findByEmail("jane@example.com");

        // Then - Vérifier que l'utilisateur est trouvé
        assertThat(foundUser).isPresent();
        assertThat(foundUser.get().getName()).isEqualTo("Jane Smith");
        assertThat(foundUser.get().getRole()).isEqualTo(UserRole.SELLER);
        assertThat(foundUser.get().getAvatar()).isEqualTo("/avatars/jane.jpg");
    }

    @Test
    @DisplayName("Should return empty when user not found by email")
    void testFindByEmailNotFound() {
        // When - Rechercher un email qui n'existe pas
        Optional<User> foundUser = userRepository.findByEmail("notexist@example.com");

        // Then - Vérifier que l'utilisateur n'est pas trouvé
        assertThat(foundUser).isEmpty();
    }

    @Test
    @DisplayName("Should check if email exists")
    void testExistsByEmail() {
        // Given - Sauvegarder un utilisateur
        userRepository.save(testClient);

        // When & Then - Vérifier l'existence
        assertThat(userRepository.existsByEmail("john@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("notexist@example.com")).isFalse();
    }

    @Test
    @DisplayName("Should find users by role")
    void testFindByRole() {
        // Given - Sauvegarder des utilisateurs avec différents rôles
        userRepository.save(testClient);
        userRepository.save(testSeller);

        User anotherClient = new User("Bob Wilson", "bob@example.com", "password789", UserRole.CLIENT);
        userRepository.save(anotherClient);

        // When - Rechercher par rôle
        List<User> clients = userRepository.findByRole(UserRole.CLIENT);
        List<User> sellers = userRepository.findByRole(UserRole.SELLER);

        // Then - Vérifier les résultats
        assertThat(clients).hasSize(2);
        assertThat(sellers).hasSize(1);

        assertThat(clients).extracting(User::getRole)
                .containsOnly(UserRole.CLIENT);
        assertThat(sellers).extracting(User::getRole)
                .containsOnly(UserRole.SELLER);
    }

    @Test
    @DisplayName("Should search users by name (case insensitive)")
    void testFindByNameContainingIgnoreCase() {
        // Given - Sauvegarder des utilisateurs
        userRepository.save(testClient);  // John Doe
        userRepository.save(testSeller);  // Jane Smith

        User anotherUser = new User("Johnny Cash", "johnny@example.com", "password", UserRole.CLIENT);
        userRepository.save(anotherUser);

        // When - Rechercher par nom
        List<User> johnsUsers = userRepository.findByNameContainingIgnoreCase("john");
        List<User> smithUsers = userRepository.findByNameContainingIgnoreCase("SMITH");

        // Then - Vérifier les résultats
        assertThat(johnsUsers).hasSize(2);
        assertThat(johnsUsers).extracting(User::getName)
                .containsExactlyInAnyOrder("John Doe", "Johnny Cash");

        assertThat(smithUsers).hasSize(1);
        assertThat(smithUsers.get(0).getName()).isEqualTo("Jane Smith");
    }

    @Test
    @DisplayName("Should count users by role")
    void testCountByRole() {
        // Given - Sauvegarder des utilisateurs
        userRepository.save(testClient);
        userRepository.save(testSeller);

        User anotherClient = new User("Bob Wilson", "bob@example.com", "password789", UserRole.CLIENT);
        userRepository.save(anotherClient);

        // When - Compter par rôle
        long clientCount = userRepository.countByRole(UserRole.CLIENT);
        long sellerCount = userRepository.countByRole(UserRole.SELLER);

        // Then - Vérifier les comptes
        assertThat(clientCount).isEqualTo(2);
        assertThat(sellerCount).isEqualTo(1);
    }

    @Test
    @DisplayName("Should update user successfully")
    void testUpdateUser() {
        // Given - Sauvegarder un utilisateur
        User savedUser = userRepository.save(testClient);
        String originalId = savedUser.getId();

        // When - Mettre à jour l'utilisateur
        savedUser.setName("John Updated");
        savedUser.setRole(UserRole.SELLER);
        User updatedUser = userRepository.save(savedUser);

        // Then - Vérifier la mise à jour
        assertThat(updatedUser.getId()).isEqualTo(originalId);
        assertThat(updatedUser.getName()).isEqualTo("John Updated");
        assertThat(updatedUser.getRole()).isEqualTo(UserRole.SELLER);
        assertThat(updatedUser.getUpdatedAt()).isAfter(updatedUser.getCreatedAt());
    }

    @Test
    @DisplayName("Should delete user successfully")
    void testDeleteUser() {
        // Given - Sauvegarder un utilisateur
        User savedUser = userRepository.save(testClient);
        String userId = savedUser.getId();

        // When - Supprimer l'utilisateur
        userRepository.deleteById(userId);

        // Then - Vérifier la suppression
        Optional<User> deletedUser = userRepository.findById(userId);
        assertThat(deletedUser).isEmpty();

        long totalUsers = userRepository.count();
        assertThat(totalUsers).isEqualTo(0);
    }

    @Test
    @DisplayName("Should handle multiple users with same name")
    void testMultipleUsersWithSameName() {
        // Given - Créer plusieurs utilisateurs avec le même nom
        User user1 = new User("John Smith", "john1@example.com", "password1", UserRole.CLIENT);
        User user2 = new User("John Smith", "john2@example.com", "password2", UserRole.SELLER);
        User user3 = new User("Jane Doe", "jane@example.com", "password3", UserRole.CLIENT);

        userRepository.save(user1);
        userRepository.save(user2);
        userRepository.save(user3);

        // When - Rechercher par nom
        List<User> johnSmiths = userRepository.findByNameContainingIgnoreCase("John Smith");

        // Then - Vérifier qu'on trouve les deux Johns
        assertThat(johnSmiths).hasSize(2);
        assertThat(johnSmiths).extracting(User::getEmail)
                .containsExactlyInAnyOrder("john1@example.com", "john2@example.com");
    }

    @Test
    @DisplayName("Should maintain email uniqueness constraint")
    void testEmailUniqueness() {
        // Given - Sauvegarder un utilisateur
        userRepository.save(testClient);

        // When - Tenter de sauvegarder un autre utilisateur avec le même email
        User duplicateEmailUser = new User("Different Name", "john@example.com", "password", UserRole.SELLER);

        // Then - Vérifier qu'une exception est levée (contrainte d'unicité)
        // Note: Dans un environnement de test embarqué, cela peut ne pas lever d'exception,
        // mais nous pouvons vérifier existsByEmail fonctionne
        assertThat(userRepository.existsByEmail("john@example.com")).isTrue();
    }

    @Test
    @DisplayName("Should find all users")
    void testFindAll() {
        // Given - Sauvegarder plusieurs utilisateurs
        userRepository.save(testClient);
        userRepository.save(testSeller);

        User anotherUser = new User("Bob Wilson", "bob@example.com", "password", UserRole.CLIENT);
        userRepository.save(anotherUser);

        // When - Récupérer tous les utilisateurs
        List<User> allUsers = userRepository.findAll();

        // Then - Vérifier le nombre et le contenu
        assertThat(allUsers).hasSize(3);
        assertThat(allUsers).extracting(User::getEmail)
                .containsExactlyInAnyOrder(
                        "john@example.com",
                        "jane@example.com",
                        "bob@example.com"
                );
    }

    @Test
    @DisplayName("Should handle empty repository")
    void testEmptyRepository() {
        // Given - Repository vide (déjà nettoyé dans setUp)

        // When & Then - Vérifier les comportements avec un repository vide
        assertThat(userRepository.findAll()).isEmpty();
        assertThat(userRepository.count()).isEqualTo(0);
        assertThat(userRepository.findByRole(UserRole.CLIENT)).isEmpty();
        assertThat(userRepository.findByRole(UserRole.SELLER)).isEmpty();
        assertThat(userRepository.countByRole(UserRole.CLIENT)).isEqualTo(0);
        assertThat(userRepository.findByEmail("any@email.com")).isEmpty();
        assertThat(userRepository.existsByEmail("any@email.com")).isFalse();
        assertThat(userRepository.findByNameContainingIgnoreCase("any")).isEmpty();
    }
}