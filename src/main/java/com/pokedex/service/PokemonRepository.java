package com.pokedex.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.pokedex.model.EvolutionStage;
import com.pokedex.model.PokemonDetail;
import com.pokedex.model.PokemonSummary;
import com.pokedex.model.Stat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

public class PokemonRepository {
    private final PokeApiClient api;
    private final ExecutorService executor;
    private final ConcurrentHashMap<Integer, PokemonSummary> summaryCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, PokemonDetail> detailCache = new ConcurrentHashMap<>();
    private volatile List<PokemonSummary> baseList;

    public PokemonRepository(PokeApiClient api, ExecutorService executor) {
        this.api = api;
        this.executor = executor;
    }

    /**
     * Loads lightweight summaries (id, name, derived sprite, no types) quickly from the list endpoint.
     */
    public CompletableFuture<List<PokemonSummary>> loadSummaries(int limit, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                List<PokemonSummary> all = ensureBaseList(limit, offset);
                return slice(all, limit, offset);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, executor);
    }

    private synchronized List<PokemonSummary> ensureBaseList(int limit, int offset) throws Exception {
        int needed = limit + offset;
        if (baseList != null && baseList.size() >= needed) return baseList;

        JsonNode root = api.getPokemonList(Math.max(needed, 151), 0);
        List<PokemonSummary> list = new ArrayList<>();
        for (JsonNode item : root.withArray("results")) {
            String name = item.path("name").asText();
            String url = item.path("url").asText();
            int id = extractIdFromUrl(url);
            if (id <= 0) continue;
            PokemonSummary existing = summaryCache.get(id);
            if (existing != null) {
                list.add(existing);
            } else {
                String sprite = artworkUrl(id);
                PokemonSummary s = new PokemonSummary(id, name, List.of(), sprite);
                summaryCache.put(id, s);
                list.add(s);
            }
        }
        list.sort(Comparator.comparingInt(PokemonSummary::getId));
        baseList = list;
        return baseList;
    }

    private List<PokemonSummary> slice(List<PokemonSummary> list, int limit, int offset) {
        int from = Math.max(0, Math.min(offset, list.size()));
        int to = Math.max(from, Math.min(offset + limit, list.size()));
        return new ArrayList<>(list.subList(from, to));
    }

    /**
     * Ensures a summary has types loaded. Returns updated summary.
     */
    public CompletableFuture<PokemonSummary> hydrateSummary(PokemonSummary summary) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (summary.getTypes() != null && !summary.getTypes().isEmpty()) return summary;
                PokemonSummary full = fetchSummary(String.valueOf(summary.getId()));
                // update base list entry
                synchronized (this) {
                    if (baseList != null) {
                        List<PokemonSummary> updated = new ArrayList<>(baseList.size());
                        for (PokemonSummary s : baseList) {
                            updated.add(s.getId() == full.getId() ? full : s);
                        }
                        baseList = updated;
                    }
                }
                return full;
            } catch (Exception e) {
                return summary;
            }
        }, executor);
    }

    public PokemonSummary fetchSummary(String nameOrId) throws IOException, InterruptedException {
        if (nameOrId.matches("\\d+")) {
            PokemonSummary cached = summaryCache.get(Integer.parseInt(nameOrId));
            if (cached != null && cached.getTypes() != null && !cached.getTypes().isEmpty()) return cached;
        }
        JsonNode node = api.getPokemon(nameOrId.toLowerCase(Locale.ROOT));
        PokemonSummary summary = parseSummary(node);
        summaryCache.put(summary.getId(), summary);
        return summary;
    }

    private PokemonSummary parseSummary(JsonNode node) {
        int id = node.path("id").asInt();
        String name = node.path("name").asText();
        List<String> types = new ArrayList<>();
        for (JsonNode t : node.withArray("types")) {
            types.add(t.path("type").path("name").asText());
        }
        String sprite = node.path("sprites").path("other").path("official-artwork").path("front_default").asText(null);
        if (sprite == null || sprite.isBlank()) {
            sprite = node.path("sprites").path("front_default").asText(null);
        }
        if (sprite == null || sprite.isBlank()) sprite = artworkUrl(id);
        return new PokemonSummary(id, name, types, sprite);
    }

    public CompletableFuture<PokemonDetail> loadDetail(String nameOrId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (nameOrId.matches("\\d+")) {
                    PokemonDetail cached = detailCache.get(Integer.parseInt(nameOrId));
                    if (cached != null) return cached;
                }
                JsonNode node = api.getPokemon(nameOrId.toLowerCase(Locale.ROOT));
                int id = node.path("id").asInt();
                PokemonDetail cached = detailCache.get(id);
                if (cached != null) return cached;

                String name = node.path("name").asText();
                List<String> types = new ArrayList<>();
                for (JsonNode t : node.withArray("types")) types.add(t.path("type").path("name").asText());
                String sprite = node.path("sprites").path("front_default").asText(null);
                String artwork = node.path("sprites").path("other").path("official-artwork").path("front_default").asText(null);
                if (artwork == null || artwork.isBlank()) artwork = sprite;
                if (artwork == null || artwork.isBlank()) artwork = artworkUrl(id);
                int height = node.path("height").asInt();
                int weight = node.path("weight").asInt();
                List<String> abilities = new ArrayList<>();
                for (JsonNode a : node.withArray("abilities")) {
                    abilities.add(a.path("ability").path("name").asText());
                }
                List<Stat> stats = new ArrayList<>();
                for (JsonNode s : node.withArray("stats")) {
                    stats.add(new Stat(s.path("stat").path("name").asText(), s.path("base_stat").asInt()));
                }
                String speciesUrl = node.path("species").path("url").asText();
                String description = "";
                List<EvolutionStage> evo = new ArrayList<>();
                try {
                    JsonNode species = api.getSpecies(speciesUrl);
                    description = extractFlavorText(species);
                    String evoUrl = species.path("evolution_chain").path("url").asText(null);
                    if (evoUrl != null && !evoUrl.isBlank()) {
                        JsonNode chainRoot = api.getEvolutionChain(evoUrl);
                        evo = parseEvolutionChain(chainRoot.path("chain"));
                    }
                } catch (Exception ignored) {
                    // keep partial detail
                }

                PokemonDetail detail = new PokemonDetail(id, name, types, sprite, artwork, height, weight,
                        abilities, stats, description, speciesUrl, evo);
                detailCache.put(id, detail);
                summaryCache.put(id, new PokemonSummary(id, name, types, artwork));
                synchronized (this) {
                    if (baseList != null) {
                        List<PokemonSummary> updated = new ArrayList<>(baseList.size());
                        for (PokemonSummary s : baseList) {
                            updated.add(s.getId() == id ? summaryCache.get(id) : s);
                        }
                        baseList = updated;
                    }
                }
                return detail;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, executor);
    }

    public CompletableFuture<List<PokemonSummary>> loadByType(String type) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonNode root = api.getType(type.toLowerCase(Locale.ROOT));
                List<PokemonSummary> list = new ArrayList<>();
                for (JsonNode p : root.withArray("pokemon")) {
                    JsonNode poke = p.path("pokemon");
                    String name = poke.path("name").asText();
                    String url = poke.path("url").asText();
                    int id = extractIdFromUrl(url);
                    // limit to main pokedex range to keep it clean
                    if (id <= 0 || id > 1025) continue;
                    PokemonSummary existing = summaryCache.get(id);
                    if (existing != null) {
                        list.add(existing);
                    } else {
                        PokemonSummary s = new PokemonSummary(id, name, List.of(type.toLowerCase(Locale.ROOT)), artworkUrl(id));
                        summaryCache.putIfAbsent(id, s);
                        list.add(s);
                    }
                }
                list.sort(Comparator.comparingInt(PokemonSummary::getId));
                return list;
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, executor);
    }

    public CompletableFuture<List<PokemonSummary>> searchAndFilter(String query, String type, String sort, int limit, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                List<PokemonSummary> source;
                boolean typeFiltered = type != null && !type.isBlank() && !"all".equalsIgnoreCase(type);
                if (typeFiltered) {
                    source = loadByType(type).join();
                } else {
                    // ensure we have at least the default range loaded
                    source = ensureBaseList(Math.max(limit + offset, 151), 0);
                    // if the requested window goes beyond what we have, extend
                    if (limit + offset > source.size()) {
                        source = ensureBaseList(limit + offset, 0);
                    }
                }

                String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
                List<PokemonSummary> filtered = source.stream()
                        .filter(s -> {
                            if (q.isEmpty()) return true;
                            return s.getName().toLowerCase(Locale.ROOT).contains(q)
                                    || String.valueOf(s.getId()).equals(q)
                                    || s.getFormattedId().toLowerCase(Locale.ROOT).contains(q);
                        })
                        .collect(Collectors.toList());

                // If query didn't match anything in the loaded list, try a direct fetch (by name/id)
                if (filtered.isEmpty() && !q.isEmpty() && !typeFiltered) {
                    try {
                        PokemonSummary direct = fetchSummary(q);
                        if (direct != null) {
                            filtered = new ArrayList<>();
                            filtered.add(direct);
                        }
                    } catch (Exception ignored) {
                        // no match
                    }
                }

                Comparator<PokemonSummary> cmp = "name".equalsIgnoreCase(sort)
                        ? Comparator.comparing(PokemonSummary::getName)
                        : Comparator.comparingInt(PokemonSummary::getId);
                filtered.sort(cmp);

                return slice(filtered, limit, offset);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, executor);
    }

    private String extractFlavorText(JsonNode species) {
        for (JsonNode entry : species.withArray("flavor_text_entries")) {
            if ("en".equals(entry.path("language").path("name").asText())) {
                String text = entry.path("flavor_text").asText("");
                return text.replace('\n', ' ').replace('\f', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
            }
        }
        return "";
    }

    private List<EvolutionStage> parseEvolutionChain(JsonNode chain) {
        List<EvolutionStage> stages = new ArrayList<>();
        walkChain(chain, stages);
        List<EvolutionStage> out = new ArrayList<>();
        for (EvolutionStage s : stages) {
            if (out.stream().noneMatch(x -> x.getId() == s.getId())) out.add(s);
        }
        return out;
    }

    private void walkChain(JsonNode node, List<EvolutionStage> out) {
        if (node == null || node.isMissingNode()) return;
        JsonNode species = node.path("species");
        String name = species.path("name").asText();
        String url = species.path("url").asText("");
        int id = extractIdFromUrl(url);
        if (id > 0) {
            out.add(new EvolutionStage(id, name, artworkUrl(id)));
        }
        for (JsonNode next : node.withArray("evolves_to")) {
            walkChain(next, out);
        }
    }

    private int extractIdFromUrl(String url) {
        if (url == null) return -1;
        String[] parts = url.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (!parts[i].isBlank()) {
                try {
                    return Integer.parseInt(parts[i]);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return -1;
    }

    private String artworkUrl(int id) {
        return "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/" + id + ".png";
    }

    public List<PokemonSummary> getCachedSummaries() {
        return baseList == null ? List.of() : new ArrayList<>(baseList);
    }
}
