package com.ecommerce.productservice.config;

import com.ecommerce.productservice.service.HeaderSecurityService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Configuration de sécurité pour le Product Service
 * Protection contre l'accès direct via headers Gateway
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final HeaderSecurityService headerSecurityService;

    public SecurityConfig(HeaderSecurityService headerSecurityService) {
        this.headerSecurityService = headerSecurityService;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-resources/**",
                                "/webjars/**"
                        ).permitAll()
                        .requestMatchers("/products/**").access(gatewayHeaderAuthorizationManager())
                        .anyRequest().authenticated()
                )
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable);

        return http.build();
    }

    /**
     * AuthorizationManager personnalisé pour vérifier les headers de l'API Gateway
     * S'applique à TOUTES les routes /products/**
     */
    @Bean
    public AuthorizationManager<RequestAuthorizationContext> gatewayHeaderAuthorizationManager() {
        return (authentication, context) -> {
            var request = context.getRequest();
            String path = request.getRequestURI();

            System.out.println("=== PRODUCT SERVICE GATEWAY CHECK ===");
            System.out.println("Path: " + path);
            System.out.println("Method: " + request.getMethod());
            System.out.println("Remote IP: " + request.getRemoteAddr());

            // Utiliser le service pour valider les headers
            boolean hasValidHeaders = headerSecurityService.hasValidGatewayHeaders(request);

            System.out.println("Valid Gateway Headers: " + hasValidHeaders);
            System.out.println("=====================================");

            return new AuthorizationDecision(hasValidHeaders);
        };
    }
}