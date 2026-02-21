package com.ecommerce.apigateway.config;

import org.springframework.boot.web.codec.CodecCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration des codecs pour supporter les gros uploads
 */
@Configuration
public class CodecConfig {

    /**
     * Configure les codecs pour supporter les fichiers jusqu'à 10MB
     */
    @Bean
    public CodecCustomizer codecCustomizer() {
        return configurer -> {
            configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024); // 10MB

            // Configuration pour les multipart
            configurer.defaultCodecs().enableLoggingRequestDetails(true);

            System.out.println("✅ Codec configured with 10MB max in-memory size");
        };
    }
}