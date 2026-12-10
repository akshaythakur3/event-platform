package com.eventplatform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Service
class LocalImageStorage {
    private final Path root;

    LocalImageStorage(@Value("${app.upload-dir:./uploads}") String uploadDir) {
        root = Path.of(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException error) {
            throw new IllegalStateException("Could not create the local upload directory.", error);
        }
    }

    String storeEventImage(Long eventId, MultipartFile file) {
        return store("events", eventId, file);
    }

    String storeOrganizationLogo(Long organizationId, MultipartFile file) {
        return store("organizations", organizationId, file);
    }

    private String store(String category, Long ownerId, MultipartFile file) {
        String contentType = file.getContentType();
        String extension = "image/png".equals(contentType) ? ".png"
                : "image/jpeg".equals(contentType) ? ".jpg" : null;
        if (extension == null || file.isEmpty() || file.getSize() > 5 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a PNG or JPEG image up to 5 MB.");
        }
        try {
            byte[] bytes = file.getBytes();
            if (!isValidImage(bytes, extension)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid image.");
            }
            String filename = UUID.randomUUID() + extension;
            Path directory = root.resolve(category).resolve(ownerId.toString()).normalize();
            if (!directory.startsWith(root)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event image path.");
            }
            Files.createDirectories(directory);
            Files.write(directory.resolve(filename), bytes);
            return "/uploads/" + category + "/" + ownerId + "/" + filename;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "The image could not be stored.", error);
        }
    }

    private boolean isValidImage(byte[] bytes, String extension) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) return false;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return false;
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                String expected = extension.equals(".png") ? "png" : "jpeg";
                return format.equals(expected) && pixels > 0 && pixels <= 12_000_000
                        && reader.read(0) != null;
            } finally {
                reader.dispose();
            }
        }
    }

    void deleteEventImage(Long eventId, String imageUrl) {
        delete("events", eventId, imageUrl);
    }

    void deleteOrganizationLogo(Long organizationId, String imageUrl) {
        delete("organizations", organizationId, imageUrl);
    }

    private void delete(String category, Long ownerId, String imageUrl) {
        if (imageUrl == null || !imageUrl.matches("/uploads/" + category + "/" + ownerId + "/[a-f0-9-]+\\.(png|jpg)")) return;
        Path image = root.resolve(imageUrl.substring("/uploads/".length())).normalize();
        if (!image.startsWith(root)) return;
        try {
            Files.deleteIfExists(image);
        } catch (IOException error) {
            throw new IllegalStateException("Could not remove the previous image.", error);
        }
    }
}
