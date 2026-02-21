package com.ecommerce.apigateway.filter;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.ecommerce.apigateway.util.JwtUtil;

import reactor.core.publisher.Mono;

/**
 * Filtre JWT pour l'API Gateway avec routes publiques pour la consultation des
 * produits
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final JwtUtil jwtUtil;

    @Value("${gateway.security.secret}")
    private String gatewaySecret;

    // Routes publiques (sans authentification JWT)
    private static final List<String> PUBLIC_ROUTES = List.of(
            // Routes d'authentification
            "/api/users/auth/login",
            "/api/users/auth/register",
            "/api/products",
            "/api/products/",
            "/api/products/search",
            "/api/products/price",
            "/api/products/stock",

            "/api/media/produits");

    public JwtAuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String method = request.getMethod().name();
        String contentType = request.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);

        // Debug logs
        System.out.println("=== JWT FILTER DEBUG ===");
        System.out.println("Path: " + path);
        System.out.println("Method: " + method);
        System.out.println("Content-Type: " + contentType);
        System.out.println("Is Public Route: " + isPublicRoute(path, method));
        System.out.println("Is Multipart: " + isMultipart(contentType));
        System.out.println("=======================");

        if (isPublicRoute(path, method)) {
            return handlePublicRoute(exchange, chain);
        }

        return handleProtectedRoute(exchange, chain);
    }

    /**
     * Gère les routes publiques (sans JWT)
     */
    private Mono<Void> handlePublicRoute(ServerWebExchange exchange, GatewayFilterChain chain) {
        System.out.println("✅ Public route accessed: " + exchange.getRequest().getPath());

        // Ajouter seulement le secret Gateway (pas d'infos utilisateur)
        ServerHttpRequest modifiedRequest = exchange.getRequest().mutate()
                .header("X-Gateway-Secret", gatewaySecret)
                .build();

        return chain.filter(exchange.mutate().request(modifiedRequest).build());
    }

    /**
     * Gère les routes protégées avec JWT
     */
    private Mono<Void> handleProtectedRoute(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // Vérifier la présence du header Authorization
        if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
            System.out.println("❌ Header Authorization manquant");
            return unauthorizedResponse(exchange, "Token d'autorisation manquant");
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // Vérifier le format du header (Bearer token)
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            System.out.println("❌ Format du token invalide: " + authHeader);
            return unauthorizedResponse(exchange, "Format du token invalide");
        }

        String token = authHeader.substring(7);

        try {
            // Valider le token
            if (!jwtUtil.validateToken(token)) {
                System.out.println("❌ Token invalide ou expiré");
                return unauthorizedResponse(exchange, "Token invalide ou expiré");
            }

            // Extraire les informations utilisateur
            String userId = jwtUtil.extractUserId(token);
            String email = jwtUtil.extractUsername(token);
            String role = jwtUtil.extractUserRole(token);
            String name = jwtUtil.extractUserName(token);

            System.out.println("✅ Token valide pour l'utilisateur: " + email + " (Role: " + role + ")");

            // Ajouter TOUS les headers nécessaires (secret + informations utilisateur)
            ServerHttpRequest modifiedRequest = request.mutate()
                    .header("X-Gateway-Secret", gatewaySecret)
                    .header("X-User-Id", userId)
                    .header("X-User-Email", email)
                    .header("X-User-Role", role)
                    .header("X-User-Name", name)
                    .build();

            return chain.filter(exchange.mutate().request(modifiedRequest).build());

        } catch (Exception e) {
            System.out.println("❌ Erreur lors de la validation du token: " + e.getMessage());
            return unauthorizedResponse(exchange, "Erreur lors de la validation du token: " + e.getMessage());
        }
    }

    /**
     * Vérifie si le contenu est multipart/form-data
     */
    private boolean isMultipart(String contentType) {
        return contentType != null && contentType.toLowerCase().startsWith(MediaType.MULTIPART_FORM_DATA_VALUE);
    }

    /**
     * Vérifie si une route est publique
     */
    // À MODIFIER dans JwtAuthenticationFilter.java - méthode isPublicRoute

    /**
     * Vérifie si une route est publique - VERSION DEBUG
     */
    private boolean isPublicRoute(String path, String method) {
        System.out.println("🔍 Checking route: " + method + " " + path);

        // Routes d'authentification (toujours publiques)
        if (path.contains("/auth/")) {
            System.out.println("✅ Auth route - PUBLIC");
            return true;
        }

        // Routes médias publiques
        if ("GET".equals(method) && (path.startsWith("/api/media/avatars/") ||
                path.startsWith("/api/media/produits/"))) {
            System.out.println("✅ Media route - PUBLIC");
            return true;
        }

        // ✅ ROUTES PRODUITS - ANALYSE DÉTAILLÉE
        if (path.startsWith("/api/products")) {
            System.out.println("🛍️ Product route detected:");
            System.out.println("   Full path: " + path);
            System.out.println("   Method: " + method);

            // ✅ VÉRIFICATION SPÉCIFIQUE pour /products/seller
            if (path.equals("/api/products/seller") || path.equals("/api/products/seller/")) {
                System.out.println("👤 Seller route detected - PROTECTED (requires auth)");
                return false; // Route protégée
            }

            // GET sur les produits = public
            if ("GET".equals(method)) {
                System.out.println("📖 GET product route - PUBLIC");
                return true;
            } else {
                System.out.println("🔒 Non-GET product route - PROTECTED");
                return false;
            }
        }

        // Routes utilisateurs (toujours protégées sauf auth)
        if (path.startsWith("/api/users") && !path.contains("/auth/")) {
            System.out.println("👤 User route - PROTECTED");
            return false;
        }

        // Autres routes spécifiques
        boolean isPublic = PUBLIC_ROUTES.stream().anyMatch(route -> path.equals(route) || path.startsWith(route));

        System.out.println("📋 Route decision: " + (isPublic ? "PUBLIC" : "PROTECTED"));
        return isPublic;
    }

    /**
     * Retourne une réponse 401 Unauthorized
     */
    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json");

        String responseBody = String.format("{\"error\": \"Unauthorized\", \"message\": \"%s\"}", message);

        return response.writeWith(
                Mono.just(response.bufferFactory().wrap(responseBody.getBytes())));
    }

    @Override
    public int getOrder() {
        return -1; // S'exécute en premier
    }
}