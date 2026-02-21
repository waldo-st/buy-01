package com.ecommerce.userservice.service;

import com.ecommerce.userservice.dto.UserRequestDTO;
import com.ecommerce.userservice.dto.UserResponseDTO;
import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires pour UserService
 * Utilise Mockito pour mocker les dépendances
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Tests")
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private UserRequestDTO validUserRequest;
    private User mockUser;

    @BeforeEach
    void setUp() {
        validUserRequest = new UserRequestDTO(
                "John Doe",
                "john@example.com",
                "password123",
                UserRole.CLIENT
        );

        mockUser = new User(
                "John Doe",
                "john@example.com",
                "encodedPassword123",
                UserRole.CLIENT
        );
        mockUser.setId("user123");
        mockUser.setCreatedAt(LocalDateTime.now());
        mockUser.setUpdatedAt(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should create user successfully")
    void testCreateUser_Success() {
        // Given
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword123");
        when(userRepository.save(any(User.class))).thenReturn(mockUser);

        // When
        UserResponseDTO result = userService.createUser(validUserRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("user123");
        assertThat(result.getName()).isEqualTo("John Doe");
        assertThat(result.getEmail()).isEqualTo("john@example.com");
        assertThat(result.getRole()).isEqualTo(UserRole.CLIENT);

        // Vérifier les interactions avec les mocks
        verify(userRepository).existsByEmail("john@example.com");
        verify(passwordEncoder).encode("password123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when email already exists")
    void testCreateUser_EmailAlreadyExists() {
        // Given
        when(userRepository.existsByEmail(anyString())).thenReturn(true);

        // When & Then
        assertThatThrownBy(() -> userService.createUser(validUserRequest))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Un utilisateur avec cet email existe déjà");

        // Vérifier que l'utilisateur n'est pas sauvegardé
        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    @DisplayName("Should get all users successfully")
    void testGetAllUsers() {
        // Given
        User user1 = new User("John Doe", "john@example.com", "pass", UserRole.CLIENT);
        user1.setId("user1");
        user1.setCreatedAt(LocalDateTime.now());
        user1.setUpdatedAt(LocalDateTime.now());

        User user2 = new User("Jane Smith", "jane@example.com", "pass", UserRole.SELLER);
        user2.setId("user2");
        user2.setCreatedAt(LocalDateTime.now());
        user2.setUpdatedAt(LocalDateTime.now());

        when(userRepository.findAll()).thenReturn(Arrays.asList(user1, user2));

        // When
        List<UserResponseDTO> result = userService.getAllUsers();

        // Then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("John Doe");
        assertThat(result.get(1).getName()).isEqualTo("Jane Smith");

        verify(userRepository).findAll();
    }

    @Test
    @DisplayName("Should get user by ID successfully")
    void testGetUserById_Success() {
        // Given
        when(userRepository.findById("user123")).thenReturn(Optional.of(mockUser));

        // When
        Optional<UserResponseDTO> result = userService.getUserById("user123");

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo("user123");
        assertThat(result.get().getName()).isEqualTo("John Doe");

        verify(userRepository).findById("user123");
    }

    @Test
    @DisplayName("Should return empty when user not found by ID")
    void testGetUserById_NotFound() {
        // Given
        when(userRepository.findById("nonexistent")).thenReturn(Optional.empty());

        // When
        Optional<UserResponseDTO> result = userService.getUserById("nonexistent");

        // Then
        assertThat(result).isEmpty();

        verify(userRepository).findById("nonexistent");
    }

    @Test
    @DisplayName("Should update user successfully")
    void testUpdateUser_Success() {
        // Given
        UserRequestDTO updateRequest = new UserRequestDTO(
                "John Updated",
                "john.updated@example.com",
                "newPassword",
                UserRole.SELLER
        );

        User existingUser = new User("John Doe", "john@example.com", "oldPass", UserRole.CLIENT);
        existingUser.setId("user123");
        existingUser.setCreatedAt(LocalDateTime.now().minusDays(1));
        existingUser.setUpdatedAt(LocalDateTime.now().minusDays(1));

        User updatedUser = new User("John Updated", "john.updated@example.com", "encodedNewPassword", UserRole.SELLER);
        updatedUser.setId("user123");
        updatedUser.setCreatedAt(existingUser.getCreatedAt());
        updatedUser.setUpdatedAt(LocalDateTime.now());

        when(userRepository.findById("user123")).thenReturn(Optional.of(existingUser));
        when(userRepository.existsByEmail("john.updated@example.com")).thenReturn(false);
        when(passwordEncoder.encode("newPassword")).thenReturn("encodedNewPassword");
        when(userRepository.save(any(User.class))).thenReturn(updatedUser);

        // When
        UserResponseDTO result = userService.updateUser("user123", updateRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("user123");
        assertThat(result.getName()).isEqualTo("John Updated");
        assertThat(result.getEmail()).isEqualTo("john.updated@example.com");
        assertThat(result.getRole()).isEqualTo(UserRole.SELLER);

        verify(userRepository).findById("user123");
        verify(userRepository).existsByEmail("john.updated@example.com");
        verify(passwordEncoder).encode("newPassword");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existent user")
    void testUpdateUser_UserNotFound() {
        // Given
        when(userRepository.findById("nonexistent")).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> userService.updateUser("nonexistent", validUserRequest))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Utilisateur non trouvé avec l'ID: nonexistent");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should delete user successfully")
    void testDeleteUser_Success() {
        // Given
        when(userRepository.existsById("user123")).thenReturn(true);

        // When
        boolean result = userService.deleteUser("user123");

        // Then
        assertThat(result).isTrue();

        verify(userRepository).existsById("user123");
        verify(userRepository).deleteById("user123");
    }

    @Test
    @DisplayName("Should return false when deleting non-existent user")
    void testDeleteUser_UserNotFound() {
        // Given
        when(userRepository.existsById("nonexistent")).thenReturn(false);

        // When
        boolean result = userService.deleteUser("nonexistent");

        // Then
        assertThat(result).isFalse();

        verify(userRepository).existsById("nonexistent");
        verify(userRepository, never()).deleteById(anyString());
    }

    @Test
    @DisplayName("Should search users by name")
    void testSearchUsersByName() {
        // Given
        List<User> foundUsers = Collections.singletonList(mockUser);
        when(userRepository.findByNameContainingIgnoreCase("john")).thenReturn(foundUsers);

        // When
        List<UserResponseDTO> result = userService.searchUsersByName("john");

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("John Doe");

        verify(userRepository).findByNameContainingIgnoreCase("john");
    }

    @Test
    @DisplayName("Should count users by role")
    void testCountUsersByRole() {
        // Given
        when(userRepository.countByRole(UserRole.CLIENT)).thenReturn(5L);

        // When
        long result = userService.countUsersByRole(UserRole.CLIENT);

        // Then
        assertThat(result).isEqualTo(5L);

        verify(userRepository).countByRole(UserRole.CLIENT);
    }
}