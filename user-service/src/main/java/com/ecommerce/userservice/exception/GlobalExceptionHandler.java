package com.ecommerce.userservice.exception;

import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Gestionnaire global d'erreurs pour l'API Gateway
 * Gère notamment les erreurs de taille de buffer
 */
@Component
@Order(-2)
public class GlobalExceptionHandler implements ErrorWebExceptionHandler {

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        var response = exchange.getResponse();

        // Gestion spécifique des erreurs de buffer
        if (ex instanceof DataBufferLimitException) {
            System.err.println("❌ Gateway - File too large: " + ex.getMessage());

            response.setStatusCode(HttpStatus.BAD_REQUEST);
            response.getHeaders().add("Content-Type", MediaType.APPLICATION_JSON_VALUE);

            String errorResponse = """
                {
                  "error": "Fichier trop volumineux",
                  "message": "La taille maximale autorisée est de 10MB par requête",
                  "maxSize": "10MB",
                  "errorType": "FILE_TOO_LARGE",
                  "service": "API Gateway"
                }
                """;

            var dataBuffer = response.bufferFactory().wrap(errorResponse.getBytes());
            return response.writeWith(Mono.just(dataBuffer));
        }

        // Autres erreurs — laisser le gestionnaire par défaut
        return Mono.error(ex);
    }
}