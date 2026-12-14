package com.pokedex.ui.components;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

public class StatBar extends HBox {
    public StatBar(String name, int value, String accentColor) {
        setSpacing(12);
        setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label(name);
        nameLabel.getStyleClass().add("stat-name");
        nameLabel.setMinWidth(60);
        nameLabel.setPrefWidth(60);

        Label valueLabel = new Label(String.valueOf(value));
        valueLabel.getStyleClass().add("stat-value");
        valueLabel.setMinWidth(34);
        valueLabel.setPrefWidth(34);

        double max = 200.0;
        double ratio = Math.max(0, Math.min(1, value / max));

        Rectangle track = new Rectangle(220, 8);
        track.setArcWidth(8);
        track.setArcHeight(8);
        track.setFill(Color.web("#E9ECEF"));

        Rectangle fill = new Rectangle(220 * ratio, 8);
        fill.setArcWidth(8);
        fill.setArcHeight(8);
        fill.setFill(Color.web(accentColor));

        StackPane bar = new StackPane(track, fill);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        bar.setMaxWidth(220);
        bar.setPrefWidth(220);
        HBox.setHgrow(bar, Priority.NEVER);

        getChildren().addAll(nameLabel, valueLabel, bar);
    }
}
