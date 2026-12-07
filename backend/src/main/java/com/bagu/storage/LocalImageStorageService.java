package com.bagu.storage;

import com.bagu.config.AppProperties;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.stream.Stream;

@Service
public class LocalImageStorageService implements ImageStorageService {
    private final Path rootDir;
    private final String urlPrefix;

    public LocalImageStorageService(AppProperties properties) {
        this.rootDir = Paths.get(properties.getStorage().getImageDir()).toAbsolutePath().normalize();
        String prefix = properties.getStorage().getImageUrlPrefix();
        this.urlPrefix = prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
    }

    @Override
    public String saveImage(String draftId, String filename, byte[] bytes) throws IOException {
        Path draftDir = rootDir.resolve(sanitizeSegment(draftId)).normalize();
        if (!draftDir.startsWith(rootDir)) {
            throw new IllegalArgumentException("Invalid draftId path");
        }
        Files.createDirectories(draftDir);
        String safeFile = sanitizeSegment(filename);
        Path target = draftDir.resolve(safeFile).normalize();
        if (!target.startsWith(draftDir)) {
            throw new IllegalArgumentException("Invalid filename path");
        }
        Files.write(target, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        return urlPrefix + "/" + sanitizeSegment(draftId) + "/" + safeFile;
    }

    @Override
    public void deleteDraftImages(String draftId) {
        Path draftDir = rootDir.resolve(sanitizeSegment(draftId)).normalize();
        if (!draftDir.startsWith(rootDir) || !Files.exists(draftDir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(draftDir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    @Override
    public void deleteImageByUrl(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith(urlPrefix + "/")) {
            return;
        }
        String relative = imageUrl.substring((urlPrefix + "/").length());
        Path target = rootDir.resolve(relative).normalize();
        if (!target.startsWith(rootDir)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
        }
    }

    private String sanitizeSegment(String segment) {
        return segment.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
