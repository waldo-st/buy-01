package com.ecommerce.mediaservice.config;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration Kafka pour Media Service - CORRIGÉE pour images produits
 */
@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    /**
     * Configuration Producer pour envoyer des événements
     */
    @Bean
    public ProducerFactory<String, Object> producerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);

        // Désactiver les headers de type pour éviter les conflits entre services
        props.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);

        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    /**
     * Configuration Consumer AMÉLIORÉE pour les images produits
     */
    @Bean
    public ConsumerFactory<String, Object> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        // CONFIGURATION CLÉ : ErrorHandlingDeserializer
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);

        // Deserializers délégués
        props.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class);
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class);

        // CONFIGURATION JSON CRUCIALE - MISE À JOUR pour images produits
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "*"); // Faire confiance à tous les packages
        props.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, false); // Ignorer les headers de type

        // CORRECTION : Support pour plusieurs types d'événements
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, Object.class.getName());

        // Configuration pour mapper les types correctement
        props.put(JsonDeserializer.TYPE_MAPPINGS,
                "ProcessAvatarEvent:com.ecommerce.mediaservice.event.AvatarEvents$ProcessAvatarEvent," +
                        "ProcessProductImagesEvent:com.ecommerce.mediaservice.event.ProductImageEvents$ProcessProductImagesEvent");

        return new DefaultKafkaConsumerFactory<>(props);
    }

    /**
     * Container Factory avec gestion d'erreurs améliorée
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(consumerFactory());

        // Configuration du container
        factory.setConcurrency(1); // Un seul thread pour éviter les conflits
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);

        // Gestion d'erreurs : continuer même en cas d'erreur de désérialisation
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler(
                (record, exception) -> {
                    System.err.println("❌ Error processing record: " + record.key());
                    System.err.println("❌ Topic: " + record.topic());
                    System.err.println("❌ Value: " + record.value());
                    System.err.println("❌ Exception: " + exception.getMessage());
                }
        ));

        return factory;
    }
}