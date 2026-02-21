package com.ecommerce.userservice.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.extern.slf4j.Slf4j;

/**
 * Service de gestion du stockage temporaire des fichiers
 * 📁 Stocke les avatars temporairement avant traitement par Media Service
 */
@Service
@Slf4j
public class TempStorageService {

    @Value("${app.temp-storage.base-path:/shared/temp-uploads}")
    private String tempBasePath;

    @Value("${app.temp-storage.ttl-hours:1}")
    private int ttlHours;

    /**
     * Sauvegarde un fichier temporairement et retourne le chemin
     * 
     * @param file    Le fichier à sauvegarder
     * @param eventId ID de l'événement (pour organiser les fichiers)
     * @return Le chemin complet du fichier temporaire
     */
    public String saveTempFile(MultipartFile file, String eventId) throws IOException {
        // Créer le répertoire pour cet événement
        Path eventDir = Paths.get(tempBasePath, eventId);
        Files.createDirectories(eventDir);

        // Générer un nom de fichier sécurisé
        String originalFilename = file.getOriginalFilename();
        String extension = getFileExtension(originalFilename);
        String safeFilename = UUID.randomUUID().toString() + extension;

        // Chemin complet du fichier
        Path filePath = eventDir.resolve(safeFilename);

        // Sauvegarder le fichier
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        log.info("📁 Temp file saved: {} (size: {} bytes)", filePath, file.getSize());

        return filePath.toString();
    }

    /**
     * Supprime tous les fichiers d'un événement
     * 
     * @param eventId ID de l'événement
     */
    private void deleteTempEventFiles(String eventId) {
        try {
            Path eventDir = Paths.get(tempBasePath, eventId);

            if (Files.exists(eventDir)) {
                // Supprimer tous les fichiers du répertoire
                try (Stream<Path> files = Files.walk(eventDir)) {
                    files.sorted((a, b) -> -a.compareTo(b)) // Inverse pour supprimer les fichiers avant le dossier
                            .forEach(path -> {
                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException e) {
                                    log.warn("Failed to delete: {}", path);
                                }
                            });
                }
                log.info("🗑️ All temp files deleted for event: {}", eventId);
            }

        } catch (IOException e) {
            log.error("❌ Failed to delete temp event files: {}", eventId, e);
        }
    }

    /**
     * Nettoyage automatique des fichiers temporaires expirés
     * Exécuté toutes les heures
     */
    @Scheduled(cron = "0 0 * * * *") // Toutes les heures
    public void cleanupExpiredTempFiles() {
        log.info("🧹 Starting temp files cleanup...");

        try {
            Path basePath = Paths.get(tempBasePath);

            if (!Files.exists(basePath)) {
                log.debug("Temp storage directory does not exist: {}", tempBasePath);
                return;
            }

            Instant cutoffTime = Instant.now().minus(Duration.ofHours(ttlHours));
            int deletedCount = 0;

            // Parcourir tous les répertoires d'événements
            try (Stream<Path> eventDirs = Files.list(basePath)) {
                for (Path eventDir : eventDirs.toList()) {
                    if (!Files.isDirectory(eventDir))
                        continue;

                    // Vérifier si le répertoire est expiré
                    Instant lastModified = Files.getLastModifiedTime(eventDir).toInstant();

                    if (lastModified.isBefore(cutoffTime)) {
                        try {
                            deleteTempEventFiles(eventDir.getFileName().toString());
                            deletedCount++;
                        } catch (Exception e) {
                            log.error("Failed to cleanup event dir: {}", eventDir, e);
                        }
                    }
                }
            }

            log.info("✅ Temp files cleanup completed: {} event directories deleted", deletedCount);

        } catch (IOException e) {
            log.error("❌ Temp files cleanup failed", e);
        }
    }

    /**
     * Extrait l'extension d'un nom de fichier
     */
    private String getFileExtension(String filename) {
        if (filename == null || filename.isEmpty())
            return "";

        int lastDot = filename.lastIndexOf('.');
        if (lastDot == -1)
            return "";

        return filename.substring(lastDot);
    }

    /**
     * Retourne la taille totale du stockage temporaire
     */
    public long getTempStorageSize() {
        try {
            Path basePath = Paths.get(tempBasePath);

            if (!Files.exists(basePath))
                return 0L;

            try (Stream<Path> files = Files.walk(basePath)) {
                return files
                        .filter(Files::isRegularFile)
                        .mapToLong(path -> {
                            try {
                                return Files.size(path);
                            } catch (IOException e) {
                                return 0L;
                            }
                        })
                        .sum();
            }

        } catch (IOException e) {
            log.error("Failed to calculate temp storage size", e);
            return 0L;
        }
    }
}
