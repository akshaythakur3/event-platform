package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LocalImageStorageTest {
    @TempDir
    Path tempDir;

    @Test
    void storesValidPngUnderTheEventFolder() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
        LocalImageStorage storage = new LocalImageStorage(tempDir.toString());

        String url = storage.storeEventImage(42L,
                new MockMultipartFile("file", "banner.png", "image/png", bytes.toByteArray()));

        assertTrue(url.matches("/uploads/events/42/[a-f0-9-]+\\.png"));
        assertTrue(Files.exists(tempDir.resolve(url.substring("/uploads/".length()))));
        storage.deleteEventImage(42L, url);
        assertFalse(Files.exists(tempDir.resolve(url.substring("/uploads/".length()))));
    }

    @Test
    void rejectsNonImageUploads() {
        LocalImageStorage storage = new LocalImageStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file", "banner.svg", "image/svg+xml", "<svg/>".getBytes());

        assertThrows(ResponseStatusException.class, () -> storage.storeEventImage(42L, file));
    }
}
