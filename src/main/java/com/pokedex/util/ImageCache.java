package com.pokedex.util;

import javafx.scene.image.Image;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class ImageCache {
    private static final Map<String, Image> MEMORY = new ConcurrentHashMap<>();
    private final HttpClient client;
    private final Path cacheDir;

    public ImageCache(HttpClient client, Path cacheDir) {
        this.client = client;
        this.cacheDir = cacheDir;
        try {
            Files.createDirectories(cacheDir);
        } catch (Exception ignored) {
        }
    }

    public CompletableFuture<Image> load(String url) {
        if (url == null || url.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        Image cached = MEMORY.get(url);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                Path file = cacheDir.resolve(fileName(url));
                if (Files.exists(file) && Files.size(file) > 0) {
                    try (InputStream in = Files.newInputStream(file)) {
                        Image img = new Image(in, 240, 240, true, true);
                        if (!img.isError()) {
                            MEMORY.put(url, img);
                            return img;
                        }
                    }
                }
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(20))
                        .GET()
                        .build();
                HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() == 200 && resp.body() != null && resp.body().length > 0) {
                    Files.write(file, resp.body());
                    try (InputStream in = Files.newInputStream(file)) {
                        Image img = new Image(in, 240, 240, true, true);
                        if (!img.isError()) {
                            MEMORY.put(url, img);
                            return img;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            return null;
        });
    }

    private String fileName(String url) {
        String safe = url.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safe.length() > 180) safe = safe.substring(safe.length() - 180);
        return safe;
    }
}
