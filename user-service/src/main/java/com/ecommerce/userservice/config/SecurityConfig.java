package com.ecommerce.userservice.config;

import com.ecommerce.userservice.service.HeaderSecurityService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Configuration de sécurité avec protection COMPLÈTE contre l'accès direct
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final HeaderSecurityService headerSecurityService;

    public SecurityConfig(HeaderSecurityService headerSecurityService) {
        this.headerSecurityService = headerSecurityService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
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
                        .requestMatchers("/users/**").access(gatewayHeaderAuthorizationManager())
                        .anyRequest().authenticated()
                )
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable);

        return http.build();
    }

    /**
     * AuthorizationManager personnalisé pour vérifier les headers de l'API Gateway
     * S'applique à TOUTES les routes /users/**
     */
    @Bean
    public AuthorizationManager<RequestAuthorizationContext> gatewayHeaderAuthorizationManager() {
        return (authentication, context) -> {
            var request = context.getRequest();
            String path = request.getRequestURI();

            System.out.println("=== GATEWAY HEADER CHECK ===");
            System.out.println("Path: " + path);
            System.out.println("Method: " + request.getMethod());
            System.out.println("Remote IP: " + request.getRemoteAddr());

            // Utiliser le service pour valider les headers
            boolean hasValidHeaders = headerSecurityService.hasValidGatewayHeaders(request);

            System.out.println("Valid Gateway Headers: " + hasValidHeaders);
            System.out.println("============================");

            return new AuthorizationDecision(hasValidHeaders);
        };
    }
}