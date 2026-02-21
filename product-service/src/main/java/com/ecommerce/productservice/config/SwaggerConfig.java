package com.ecommerce.productservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration Swagger/OpenAPI pour le Product Service
 * Documentation interactive des APIs de gestion des produits
 */
@Configuration
public class SwaggerConfig {

    @Value("${server.port:8082}")
    private int serverPort;

    @Bean
    public OpenAPI productServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Product Service API")
                        .description("""
                                API de gestion des produits pour la plateforme e-commerce
                                
                                🛍️ **Fonctionnalités principales** :
                                • Création de produits par les vendeurs (SELLERS)
                                • Upload d'images produits (max 5 par produit)
                                • Consultation publique des produits
                                • Gestion du stock et des prix
                                
                                🔐 **Authentification** :
                                • Création/modification : JWT requis (SELLER uniquement)
                                • Consultation : Accès public (non auth requise)
                                """)
                        .version("v1.0")
                        .contact(new Contact()
                                .name("Développé par <ssambadi>"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")))
                .servers(List.of(
                        new Server()
                                .url("https://localhost:8443/api")
                                .description("Via API Gateway (Production)"),
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("Direct (Development - Non sécurisé)")
                ))
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"))
                .components(new Components()
                        .addSecuritySchemes("Bearer Authentication",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("""
                                                Authentification JWT via Bearer token
                                                
                                                ⚠️ **Requis uniquement pour** :
                                                • POST /products (création)
                                                • PUT /products/{id} (modification)
                                                • DELETE /products/{id} (suppression)
                                                
                                                ✅ **Accès libre pour** :
                                                • GET /products (liste)
                                                • GET /products/{id} (détails)
                                                """)));
    }
}