package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageService {

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    public String storePdf(MultipartFile file, String subFolder) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Le fichier PDF est obligatoire.");
        }
        String original = file.getOriginalFilename();
        if (original == null || !original.toLowerCase().endsWith(".pdf")) {
            throw new BusinessException("Seuls les fichiers au format PDF sont acceptés.");
        }
        try {
            byte[] bytes = file.getBytes();
            if (!isValidPdfBytes(bytes)) {
                throw new BusinessException("Le fichier fourni n'est pas un document PDF valide.");
            }
            Path dir = Paths.get(uploadDir, subFolder).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String filename = UUID.randomUUID() + "_" + original.replaceAll("[^a-zA-Z0-9._-]", "_");
            Path target = dir.resolve(filename);
            Files.write(target, bytes);
            return subFolder + "/" + filename;
        } catch (IOException e) {
            log.error("Erreur lors de l'enregistrement du fichier PDF dans le sous-dossier {}", subFolder, e);
            throw new BusinessException("Erreur lors de l'enregistrement du fichier PDF.");
        }
    }

    public byte[] loadBytes(String relativePath) {
        Path realTarget = resolveSafeExistingFile(relativePath, "Fichier introuvable.");
        try {
            return Files.readAllBytes(realTarget);
        } catch (IOException e) {
            log.error("Erreur lors de la lecture du fichier", e);
            throw new BusinessException("Erreur lors de la lecture du fichier.");
        }
    }

    public byte[] loadPdfBytes(String relativePath) {
        if (relativePath == null || relativePath.isBlank()
                || !relativePath.replace('\\', '/').toLowerCase().endsWith(".pdf")) {
            throw new BusinessException("Chemin de fichier invalide.");
        }
        Path realTarget = resolveSafeExistingFile(relativePath, "Document PDF introuvable.");
        try {
            byte[] bytes = Files.readAllBytes(realTarget);
            if (!isValidPdfBytes(bytes)) {
                throw new BusinessException("Le fichier PDF stocké est invalide.");
            }
            return bytes;
        } catch (IOException e) {
            throw new BusinessException("Erreur lors de la lecture du fichier PDF.");
        }
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank() || relativePath.indexOf('\0') >= 0) {
            return;
        }
        String normalizedInput = relativePath.replace('\\', '/');
        if (normalizedInput.startsWith("/") || normalizedInput.contains("..") || Paths.get(relativePath).isAbsolute()) {
            return;
        }
        try {
            Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path target = baseDir.resolve(normalizedInput).normalize();
            if (!target.startsWith(baseDir) || !Files.exists(target)
                    || Files.isSymbolicLink(target) || !Files.isRegularFile(target)) {
                return;
            }
            Path realBase = baseDir.toRealPath();
            Path realTarget = target.toRealPath();
            if (!realTarget.startsWith(realBase)) {
                return;
            }
            Files.deleteIfExists(realTarget);
        } catch (IOException e) {
            log.warn("Échec du nettoyage du fichier temporaire nouvellement enregistré", e);
        }
    }

    private Path resolveSafeExistingFile(String relativePath, String notFoundMessage) {
        if (relativePath == null || relativePath.isBlank() || relativePath.indexOf('\0') >= 0) {
            throw new BusinessException("Chemin de fichier invalide.");
        }
        String normalizedInput = relativePath.replace('\\', '/');
        if (normalizedInput.startsWith("/") || normalizedInput.contains("..") || Paths.get(relativePath).isAbsolute()) {
            throw new BusinessException("Chemin de fichier invalide.");
        }
        try {
            Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path target = baseDir.resolve(normalizedInput).normalize();
            if (!target.startsWith(baseDir)) {
                throw new BusinessException("Chemin de fichier invalide.");
            }
            if (!Files.exists(target) || Files.isSymbolicLink(target) || !Files.isRegularFile(target)) {
                throw new ResourceNotFoundException(notFoundMessage);
            }
            Path realBase = baseDir.toRealPath();
            Path realTarget = target.toRealPath();
            if (!realTarget.startsWith(realBase)) {
                throw new BusinessException("Chemin de fichier invalide.");
            }
            return realTarget;
        } catch (IOException e) {
            log.error("Erreur lors de la lecture du fichier", e);
            throw new BusinessException("Erreur lors de la lecture du fichier.");
        }
    }

    private boolean isValidPdfBytes(byte[] bytes) {
        return bytes != null
                && bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-';
    }
}
