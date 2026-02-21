package com.ecommerce.mediaservice.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class TempStorageService {

    @Value("${app.temp-storage.base-path:/shared/temp-uploads}")
    private String tempBasePath;

    /**
     * Récupère un fichier temporaire
     * 🔥 Utilisé par Media Service pour lire les fichiers écrits par User Service
     * 
     * @param tempFilePath Chemin du fichier temporaire
     * @return Le fichier ou null si introuvable
     */
    public File getTempFile(String tempFilePath) {
        try {

            File file = new File(tempFilePath);

            if (file.exists() && file.isFile()) {
                log.debug("✅ Temp file found: {} ({} bytes)", tempFilePath, file.length());
                return file;
            }

            // Debug: Lister le contenu du répertoire parent
            Path parentDir = Paths.get(tempFilePath).getParent();
            if (parentDir != null && Files.exists(parentDir)) {
                log.info("📂 Parent directory contents:");
                try (Stream<Path> files = Files.list(parentDir)) {
                    files.forEach(path -> log.info("   - {}", path.getFileName()));
                }
            } else {
                log.warn("📂 Parent directory does not exist: {}", parentDir);
            }

            log.warn("❌ Temp file not found: {}", tempFilePath);
            return null;
        } catch (Exception e) {
            log.error("❌ Error accessing temp file: {}", tempFilePath, e);
            return null;
        }
    }

    /**
     * Supprime un fichier temporaire et son répertoire parent si vide
     * 🔥 Utilisé après traitement réussi ou échec
     * 
     * @param tempFilePath Chemin du fichier à supprimer
     * @return true si supprimé avec succès
     */
    public void deleteTempFile(String tempFilePath) {
        try {
            Path filePath = Paths.get(tempFilePath);
            Path parentDir = filePath.getParent();

            // Supprimer le fichier
            boolean fileDeleted = Files.deleteIfExists(filePath);

            if (fileDeleted) {
                log.info("🗑️ Temp file deleted: {}", tempFilePath);

                // Supprimer le répertoire parent s'il est vide
                if (parentDir != null && isDirEmpty(parentDir)) {
                    Files.deleteIfExists(parentDir);
                    log.info("🗑️ Empty parent directory deleted: {}", parentDir);
                }
            }else{
                log.warn("⚠️ Temp file not found or already deleted: {}", tempFilePath);

            }
        } catch (IOException e) {
            log.error("❌ Failed to delete temp file: {}", tempFilePath, e);
        }
    }

    /**
     * Vérifie que le stockage temporaire est accessible
     * 🔥 Utile pour le health check
     */
    public boolean isStorageAccessible() {
        try {
            Path basePath = Paths.get(tempBasePath);

            if (!Files.exists(basePath)) {
                log.warn("⚠️ Temp storage directory does not exist: {}", tempBasePath);
                return false;
            }

            if (!Files.isDirectory(basePath)) {
                log.error("❌ Temp storage path is not a directory: {}", tempBasePath);
                return false;
            }

            if (!Files.isWritable(basePath)) {
                log.error("❌ Temp storage directory is not writable: {}", tempBasePath);
                return false;
            }

            log.info("✅ Temp storage is accessible: {}", tempBasePath);
            return true;

        } catch (Exception e) {
            log.error("❌ Failed to check temp storage accessibility", e);
            return false;
        }
    }

    /**
     * Liste les fichiers temporaires (pour debugging)
     */
    public void listTempFiles() {
        try {
            Path basePath = Paths.get(tempBasePath);

            if (!Files.exists(basePath)) {
                log.info("📂 Temp storage directory does not exist yet: {}", tempBasePath);
                return;
            }

            log.info("📂 Temp storage contents ({}):", tempBasePath);

            try (Stream<Path> paths = Files.walk(basePath, 2)) {
                paths.filter(Files::isRegularFile)
                        .forEach(path -> {
                            try {
                                long size = Files.size(path);
                                log.info("   - {} ({} bytes)", path, size);
                            } catch (IOException e) {
                                log.info("   - {} (size unknown)", path);
                            }
                        });
            }

        } catch (IOException e) {
            log.error("❌ Failed to list temp files", e);
        }
    }

    /**
     * Vérifie si un répertoire est vide
     */
    private boolean isDirEmpty(Path directory) throws IOException {
        if (!Files.isDirectory(directory))
            return false;

        try (Stream<Path> entries = Files.list(directory)) {
            return entries.findFirst().isEmpty();
        }
    }

}
