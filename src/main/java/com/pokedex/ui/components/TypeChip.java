package com.pokedex.ui.components;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.paint.Color;

import java.util.Map;

public class TypeChip extends Label {
    private static final Map<String, String> COLORS = Map.ofEntries(
            Map.entry("normal", "#A8A77A"),
            Map.entry("fire", "#EE8130"),
            Map.entry("water", "#6390F0"),
            Map.entry("electric", "#D4A017"),
            Map.entry("grass", "#4E9A5A"),
            Map.entry("ice", "#74BFC0"),
            Map.entry("fighting", "#C22E28"),
            Map.entry("poison", "#A33EA1"),
            Map.entry("ground", "#B68F40"),
            Map.entry("flying", "#8D7DD6"),
            Map.entry("psychic", "#E05A7A"),
            Map.entry("bug", "#8FA31D"),
            Map.entry("rock", "#A38C21"),
            Map.entry("ghost", "#735797"),
            Map.entry("dragon", "#6F35FC"),
            Map.entry("dark", "#705746"),
            Map.entry("steel", "#8F8FA3"),
            Map.entry("fairy", "#D685AD")
    );

    public TypeChip(String type) {
        super(capitalize(type));
        getStyleClass().add("type-chip");
        String color = COLORS.getOrDefault(type.toLowerCase(), "#888888");
        setBackground(new Background(new BackgroundFill(Color.web(color), new CornerRadii(999), Insets.EMPTY)));
        setTextFill(Color.WHITE);
        setPadding(new Insets(4, 10, 4, 10));
        setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");
    }

    public static String colorFor(String type) {
        return COLORS.getOrDefault(type == null ? "" : type.toLowerCase(), "#888888");
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
