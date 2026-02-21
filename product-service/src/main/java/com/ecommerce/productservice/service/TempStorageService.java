package com.ecommerce.productservice.service;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class TempStorageService {

    @Value("${app.temp-storage.base-path:/shared/temp-uploads}")
    private String tempBasePath;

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
}
