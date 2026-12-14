package com.pokedex.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

public class CacheService {
    private final Path cacheDir;
    private final Duration maxAge;

    public CacheService(Path cacheDir, Duration maxAge) {
        this.cacheDir = cacheDir;
        this.maxAge = maxAge;
        try {
            Files.createDirectories(cacheDir);
        } catch (IOException ignored) {
        }
    }

    public Optional<String> get(String key) {
        Path file = fileFor(key);
        try {
            if (!Files.exists(file)) return Optional.empty();
            if (maxAge != null) {
                long age = System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis();
                if (age > maxAge.toMillis()) {
                    return Optional.empty();
                }
            }
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<String> getIgnoringAge(String key) {
        Path file = fileFor(key);
        try {
            if (!Files.exists(file)) return Optional.empty();
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public void put(String key, String value) {
        Path file = fileFor(key);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, value, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private Path fileFor(String key) {
        return cacheDir.resolve(hash(key) + ".json");
    }

    private String hash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return Integer.toHexString(key.hashCode());
        }
    }

    public Path getCacheDir() {
        return cacheDir;
    }
}
