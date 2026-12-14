package com.pokedex.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class FavoritesService {
    private final Path file;
    private final ObjectMapper mapper;
    private final Set<Integer> favorites = new LinkedHashSet<>();

    public FavoritesService(Path file, ObjectMapper mapper) {
        this.file = file;
        this.mapper = mapper;
        load();
    }

    public synchronized boolean isFavorite(int id) {
        return favorites.contains(id);
    }

    public synchronized void toggle(int id) {
        if (!favorites.add(id)) {
            favorites.remove(id);
        }
        save();
    }

    public synchronized Set<Integer> getAll() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(favorites));
    }

    private void load() {
        try {
            if (Files.exists(file)) {
                Set<Integer> loaded = mapper.readValue(file.toFile(), new TypeReference<Set<Integer>>() {});
                favorites.clear();
                favorites.addAll(loaded);
            }
        } catch (Exception ignored) {
            favorites.clear();
        }
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), favorites);
        } catch (IOException ignored) {
        }
    }
}
