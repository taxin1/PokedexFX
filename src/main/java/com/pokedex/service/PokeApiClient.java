package com.pokedex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class PokeApiClient {
    public static final String BASE = "https://pokeapi.co/api/v2";
    private final HttpClient http;
    private final ObjectMapper mapper;
    private final CacheService cache;

    public PokeApiClient(HttpClient http, ObjectMapper mapper, CacheService cache) {
        this.http = http;
        this.mapper = mapper;
        this.cache = cache;
    }

    public JsonNode get(String url) throws IOException, InterruptedException {
        String cached = cache.get(url).orElse(null);
        if (cached != null) {
            return mapper.readTree(cached);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            // fall back to stale cache if available
            String stale = cache.getIgnoringAge(url).orElse(null);
            if (stale != null) return mapper.readTree(stale);
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
        cache.put(url, response.body());
        return mapper.readTree(response.body());
    }

    public JsonNode getPokemonList(int limit, int offset) throws IOException, InterruptedException {
        return get(BASE + "/pokemon?limit=" + limit + "&offset=" + offset);
    }

    public JsonNode getPokemon(String nameOrId) throws IOException, InterruptedException {
        return get(BASE + "/pokemon/" + nameOrId);
    }

    public JsonNode getSpecies(String urlOrId) throws IOException, InterruptedException {
        String url = urlOrId.startsWith("http") ? urlOrId : BASE + "/pokemon-species/" + urlOrId;
        return get(url);
    }

    public JsonNode getEvolutionChain(String url) throws IOException, InterruptedException {
        return get(url);
    }

    public JsonNode getType(String name) throws IOException, InterruptedException {
        return get(BASE + "/type/" + name);
    }
}
