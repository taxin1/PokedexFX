package com.pokedex.model;

public class EvolutionStage {
    private final int id;
    private final String name;
    private final String spriteUrl;

    public EvolutionStage(int id, String name, String spriteUrl) {
        this.id = id;
        this.name = name;
        this.spriteUrl = spriteUrl;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getSpriteUrl() { return spriteUrl; }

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
