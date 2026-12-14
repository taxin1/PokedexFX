package com.pokedex.model;

import java.util.List;

public class PokemonDetail {
    private final int id;
    private final String name;
    private final List<String> types;
    private final String spriteUrl;
    private final String artworkUrl;
    private final int height; // decimetres
    private final int weight; // hectograms
    private final List<String> abilities;
    private final List<Stat> stats;
    private final String description;
    private final String speciesUrl;
    private final List<EvolutionStage> evolutionChain;

    public PokemonDetail(int id, String name, List<String> types, String spriteUrl, String artworkUrl,
                         int height, int weight, List<String> abilities, List<Stat> stats,
                         String description, String speciesUrl, List<EvolutionStage> evolutionChain) {
        this.id = id;
        this.name = name;
        this.types = types;
        this.spriteUrl = spriteUrl;
        this.artworkUrl = artworkUrl;
        this.height = height;
        this.weight = weight;
        this.abilities = abilities;
        this.stats = stats;
        this.description = description;
        this.speciesUrl = speciesUrl;
        this.evolutionChain = evolutionChain;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public List<String> getTypes() { return types; }
    public String getSpriteUrl() { return spriteUrl; }
    public String getArtworkUrl() { return artworkUrl; }
    public int getHeight() { return height; }
    public int getWeight() { return weight; }
    public List<String> getAbilities() { return abilities; }
    public List<Stat> getStats() { return stats; }
    public String getDescription() { return description; }
    public String getSpeciesUrl() { return speciesUrl; }
    public List<EvolutionStage> getEvolutionChain() { return evolutionChain; }

    public String getFormattedId() { return String.format("#%03d", id); }

    public String getDisplayName() {
        if (name == null || name.isEmpty()) return "";
        String[] parts = name.split("-");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public String getHeightMeters() {
        return String.format("%.1f m", height / 10.0);
    }

    public String getWeightKg() {
        return String.format("%.1f kg", weight / 10.0);
    }
}
