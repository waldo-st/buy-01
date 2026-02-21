package com.ecommerce.userservice.controller;

import com.ecommerce.userservice.dto.UserRequestDTO;
import com.ecommerce.userservice.dto.UserResponseDTO;
import com.ecommerce.userservice.model.UserRole;
import com.ecommerce.userservice.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests d'intégration pour UserController
 * @WebMvcTest configure uniquement la couche web
 */
@WebMvcTest(controllers = UserController.class,
        excludeAutoConfiguration = {
                org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration.class,
                org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class
        },
        includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE,
                classes = {ValidationAutoConfiguration.class}))
@DisplayName("UserController Tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private UserRequestDTO validUserRequest;
    private UserResponseDTO mockUserResponse;

    @BeforeEach
    void setUp() {
        validUserRequest = new UserRequestDTO(
                "John Doe",
                "john@example.com",
                "password123",
                UserRole.CLIENT
        );

        mockUserResponse = new UserResponseDTO(
                "user123",
                "John Doe",
                "john@example.com",
                UserRole.CLIENT,
                null,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("POST /users/register - Should register user successfully")
    void testRegisterUser_Success() throws Exception {
        // Given
        when(userService.createUser(any(UserRequestDTO.class))).thenReturn(mockUserResponse);

        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUserRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("user123"))
                .andExpect(jsonPath("$.name").value("John Doe"))
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.password").doesNotExist()); // Vérifier que le mot de passe n'est pas exposé

        verify(userService).createUser(any(UserRequestDTO.class));
    }

    @Test
    @DisplayName("POST /users/register - Should return 400 when email already exists")
    void testRegisterUser_EmailExists() throws Exception {
        // Given
        when(userService.createUser(any(UserRequestDTO.class)))
                .thenThrow(new RuntimeException("Un utilisateur avec cet email existe déjà"));

        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUserRequest)))
                .andExpect(status().isBadRequest());

        verify(userService).createUser(any(UserRequestDTO.class));
    }

    @Test
    @DisplayName("POST /users/register - Should return 400 for invalid input")
    void testRegisterUser_InvalidInput() throws Exception {
        // Given - Requête invalide (email manquant)
        UserRequestDTO invalidRequest = new UserRequestDTO();
        invalidRequest.setName("John");
        invalidRequest.setPassword("123"); // Trop court
        invalidRequest.setRole(UserRole.CLIENT);
        // Email manquant

        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(userService, never()).createUser(any(UserRequestDTO.class));
    }

    @Test
    @DisplayName("POST /users/register - Should validate email format")
    void testRegisterUser_InvalidEmail() throws Exception {
        // Given - Requête avec email invalide
        UserRequestDTO invalidEmailRequest = new UserRequestDTO(
                "John Doe",
                "invalid-email-format",
                "password123",
                UserRole.CLIENT
        );

        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidEmailRequest)))
                .andExpect(status().isBadRequest());

        verify(userService, never()).createUser(any(UserRequestDTO.class));
    }

    @Test
    @DisplayName("GET /users - Should return all users")
    void testGetAllUsers() throws Exception {
        // Given
        UserResponseDTO user1 = new UserResponseDTO("user1", "John Doe", "john@example.com",
                UserRole.CLIENT, null, LocalDateTime.now(), LocalDateTime.now());
        UserResponseDTO user2 = new UserResponseDTO("user2", "Jane Smith", "jane@example.com",
                UserRole.SELLER, "/avatar.jpg", LocalDateTime.now(), LocalDateTime.now());
        List<UserResponseDTO> users = Arrays.asList(user1, user2);

        when(userService.getAllUsers()).thenReturn(users);

        // When & Then
        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("user1"))
                .andExpect(jsonPath("$[0].name").value("John Doe"))
                .andExpect(jsonPath("$[1].id").value("user2"))
                .andExpect(jsonPath("$[1].name").value("Jane Smith"))
                .andExpect(jsonPath("$[1].avatar").value("/avatar.jpg"));

        verify(userService).getAllUsers();
    }

    @Test
    @DisplayName("GET /users - Should return empty list when no users")
    void testGetAllUsers_EmptyList() throws Exception {
        // Given
        when(userService.getAllUsers()).thenReturn(Arrays.asList());

        // When & Then
        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(userService).getAllUsers();
    }

    @Test
    @DisplayName("GET /users/{id} - Should return 404 when user not found")
    void testGetUserById_NotFound() throws Exception {
        // Given
        when(userService.getUserById("nonexistent")).thenReturn(Optional.empty());

        // When & Then
        mockMvc.perform(get("/users/nonexistent"))
                .andExpect(status().isNotFound());

        verify(userService).getUserById("nonexistent");
    }

    @Test
    @DisplayName("GET /users/email/{email} - Should return user by email")
    void testGetUserByEmail_Success() throws Exception {
        // Given
        when(userService.getUserByEmail("john@example.com")).thenReturn(Optional.of(mockUserResponse));

        // When & Then
        mockMvc.perform(get("/users/email/john@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user123"))
                .andExpect(jsonPath("$.email").value("john@example.com"));

        verify(userService).getUserByEmail("john@example.com");
    }

    @Test
    @DisplayName("GET /users/email/{email} - Should return 404 when user not found by email")
    void testGetUserByEmail_NotFound() throws Exception {
        // Given
        when(userService.getUserByEmail("notfound@example.com")).thenReturn(Optional.empty());

        // When & Then
        mockMvc.perform(get("/users/email/notfound@example.com"))
                .andExpect(status().isNotFound());

        verify(userService).getUserByEmail("notfound@example.com");
    }

    @Test
    @DisplayName("GET /users/role/{role} - Should return users by role CLIENT")
    void testGetUsersByRole_Client() throws Exception {
        // Given
        List<UserResponseDTO> clients = Arrays.asList(
                new UserResponseDTO("client1", "John Doe", "john@example.com",
                        UserRole.CLIENT, null, LocalDateTime.now(), LocalDateTime.now()),
                new UserResponseDTO("client2", "Bob Wilson", "bob@example.com",
                        UserRole.CLIENT, null, LocalDateTime.now(), LocalDateTime.now())
        );

        when(userService.getUsersByRole(UserRole.CLIENT)).thenReturn(clients);

        // When & Then
        mockMvc.perform(get("/users/role/CLIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("CLIENT"))
                .andExpect(jsonPath("$[1].role").value("CLIENT"));

        verify(userService).getUsersByRole(UserRole.CLIENT);
    }

    @Test
    @DisplayName("GET /users/role/{role} - Should return users by role SELLER")
    void testGetUsersByRole_Seller() throws Exception {
        // Given
        List<UserResponseDTO> sellers = Arrays.asList(
                new UserResponseDTO("seller1", "Jane Smith", "jane@example.com",
                        UserRole.SELLER, "/avatar.jpg", LocalDateTime.now(), LocalDateTime.now())
        );

        when(userService.getUsersByRole(UserRole.SELLER)).thenReturn(sellers);

        // When & Then
        mockMvc.perform(get("/users/role/SELLER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].role").value("SELLER"))
                .andExpect(jsonPath("$[0].name").value("Jane Smith"));

        verify(userService).getUsersByRole(UserRole.SELLER);
    }

    @Test
    @DisplayName("GET /users/search?name={name} - Should search users by name")
    void testSearchUsers_Found() throws Exception {
        // Given
        List<UserResponseDTO> searchResults = Arrays.asList(
                mockUserResponse,
                new UserResponseDTO("user456", "Johnny Cash", "johnny@example.com",
                        UserRole.CLIENT, null, LocalDateTime.now(), LocalDateTime.now())
        );
        when(userService.searchUsersByName("john")).thenReturn(searchResults);

        // When & Then
        mockMvc.perform(get("/users/search")
                        .param("name", "john"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("John Doe"))
                .andExpect(jsonPath("$[1].name").value("Johnny Cash"));

        verify(userService).searchUsersByName("john");
    }

    @Test
    @DisplayName("GET /users/search?name={name} - Should return empty list when no matches")
    void testSearchUsers_NoMatches() throws Exception {
        // Given
        when(userService.searchUsersByName("nonexistent")).thenReturn(Arrays.asList());

        // When & Then
        mockMvc.perform(get("/users/search")
                        .param("name", "nonexistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        verify(userService).searchUsersByName("nonexistent");
    }

    @Test
    @DisplayName("GET /users/count/{role} - Should count CLIENT users")
    void testCountUsersByRole_Client() throws Exception {
        // Given
        when(userService.countUsersByRole(UserRole.CLIENT)).thenReturn(5L);

        // When & Then
        mockMvc.perform(get("/users/count/CLIENT"))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));

        verify(userService).countUsersByRole(UserRole.CLIENT);
    }

    @Test
    @DisplayName("GET /users/count/{role} - Should count SELLER users")
    void testCountUsersByRole_Seller() throws Exception {
        // Given
        when(userService.countUsersByRole(UserRole.SELLER)).thenReturn(3L);

        // When & Then
        mockMvc.perform(get("/users/count/SELLER"))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));

        verify(userService).countUsersByRole(UserRole.SELLER);
    }

    @Test
    @DisplayName("GET /users/count/{role} - Should return zero when no users of role")
    void testCountUsersByRole_Zero() throws Exception {
        // Given
        when(userService.countUsersByRole(UserRole.SELLER)).thenReturn(0L);

        // When & Then
        mockMvc.perform(get("/users/count/SELLER"))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));

        verify(userService).countUsersByRole(UserRole.SELLER);
    }

    @Test
    @DisplayName("GET /users/health - Should return health check")
    void testHealthCheck() throws Exception {
        // When & Then
        mockMvc.perform(get("/users/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("User Service is running!"));

        // Pas d'interaction avec le service pour le health check
        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Should handle malformed JSON request")
    void testMalformedJsonRequest() throws Exception {
        // Given - JSON malformé
        String malformedJson = "{ \"name\": \"John\", \"email\": }";

        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Should handle missing Content-Type header")
    void testMissingContentType() throws Exception {
        // When & Then
        mockMvc.perform(post("/users/register")
                        .content(objectMapper.writeValueAsString(validUserRequest)))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Should handle empty request body")
    void testEmptyRequestBody() throws Exception {
        // When & Then
        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }
}