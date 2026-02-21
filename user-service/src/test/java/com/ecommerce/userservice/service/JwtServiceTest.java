package com.ecommerce.userservice.service;

import com.ecommerce.userservice.model.User;
import com.ecommerce.userservice.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires pour JwtService
 */
@SpringBootTest
@TestPropertySource(properties = {
        "jwt.secret=testSecretKey123456789testSecretKey123456789",
        "jwt.access-token.expiration=86400",
        "jwt.refresh-token.expiration=2592000"
})
@DisplayName("JwtService Tests")
class JwtServiceTest {

    private JwtService jwtService;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        testUser = new User("John Doe", "john@example.com", "password123", UserRole.CLIENT);
        testUser.setId("user123");
    }

    @Test
    @DisplayName("Should generate valid access token")
    void testGenerateAccessToken() {
        // When
        String token = jwtService.generateAccessToken(testUser);

        // Then
        assertThat(token).isNotNull();
        assertThat(token).isNotEmpty();
        assertThat(token.split("\\.")).hasSize(3); // JWT has 3 parts
    }

    @Test
    @DisplayName("Should generate valid refresh token")
    void testGenerateRefreshToken() {
        // When
        String refreshToken = jwtService.generateRefreshToken(testUser);

        // Then
        assertThat(refreshToken).isNotNull();
        assertThat(refreshToken).isNotEmpty();
        assertThat(refreshToken.split("\\.")).hasSize(3);
    }

    @Test
    @DisplayName("Should extract username from token")
    void testExtractUsername() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        String extractedUsername = jwtService.extractUsername(token);

        // Then
        assertThat(extractedUsername).isEqualTo("john@example.com");
    }

    @Test
    @DisplayName("Should extract user ID from token")
    void testExtractUserId() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        String extractedUserId = jwtService.extractUserId(token);

        // Then
        assertThat(extractedUserId).isEqualTo("user123");
    }

    @Test
    @DisplayName("Should extract user role from token")
    void testExtractUserRole() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        String extractedRole = jwtService.extractUserRole(token);

        // Then
        assertThat(extractedRole).isEqualTo("CLIENT");
    }

    @Test
    @DisplayName("Should validate correct token")
    void testValidateToken_Success() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        boolean isValid = jwtService.validateToken(token, "john@example.com");

        // Then
        assertThat(isValid).isTrue();
    }

    @Test
    @DisplayName("Should reject token for wrong email")
    void testValidateToken_WrongEmail() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        boolean isValid = jwtService.validateToken(token, "wrong@example.com");

        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Should reject malformed token")
    void testValidateToken_MalformedToken() {
        // When
        boolean isValid = jwtService.validateToken("invalid.token.here", "john@example.com");

        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Should detect non-expired token")
    void testIsTokenExpired_ValidToken() {
        // Given
        String token = jwtService.generateAccessToken(testUser);

        // When
        boolean isExpired = jwtService.isTokenExpired(token);

        // Then
        assertThat(isExpired).isFalse();
    }
}