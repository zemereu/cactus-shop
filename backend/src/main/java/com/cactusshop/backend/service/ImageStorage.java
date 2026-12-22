package com.cactusshop.backend.service;

import com.cactusshop.backend.repository.CactusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

// Șterge de pe disc pozele pe care nu le mai folosește niciun produs.
@Component
public class ImageStorage {

    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);
    private static final String URL_PREFIX = "/api/images/";

    @Value("${UPLOAD_DIR:/tmp/uploads}")
    private String uploadDir;

    @Autowired
    private CactusRepository cactusRepository;

    // Se apelează în tranzacție, după ce modificarea produsului a ajuns în baza de date.
    public void deleteIfUnused(String imageUrl) {
        // Doar fișierele create de ImageController, niciodată un URL extern sau altă cale.
        if (imageUrl == null || !imageUrl.matches(URL_PREFIX + "[0-9a-f-]{36}\\.jpg")) return;
        if (cactusRepository.existsByImageUrl(imageUrl)) return;

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.deleteIfExists(Paths.get(uploadDir)
                            .resolve(imageUrl.substring(URL_PREFIX.length())));
                } catch (IOException | RuntimeException ex) {
                    log.warn("Unused image {} could not be deleted", imageUrl, ex);
                }
            }
        });
    }
}
