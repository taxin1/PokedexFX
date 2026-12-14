package com.pokedex.model;

public class Stat {
    private final String name;
    private final int value;

    public Stat(String name, int value) {
        this.name = name;
        this.value = value;
    }

    public String getName() { return name; }
    public int getValue() { return value; }

    public String getDisplayName() {
        return switch (name) {
            case "hp" -> "HP";
            case "attack" -> "Attack";
            case "defense" -> "Defense";
            case "special-attack" -> "Sp. Atk";
            case "special-defense" -> "Sp. Def";
            case "speed" -> "Speed";
            default -> name;
        };
    }
}
