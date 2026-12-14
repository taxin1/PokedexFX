package com.pokedex.model;

import java.util.List;

public class PokemonSummary {
    private final int id;
    private final String name;
    private final List<String> types;
    private final String spriteUrl;

    public PokemonSummary(int id, String name, List<String> types, String spriteUrl) {
        this.id = id;
        this.name = name;
        this.types = types;
        this.spriteUrl = spriteUrl;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public List<String> getTypes() { return types; }
    public String getSpriteUrl() { return spriteUrl; }

    public String getFormattedId() {
        return String.format("#%03d", id);
    }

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
}
