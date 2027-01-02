package com.musicplayer.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Small player controls share the same painted PNGs in the engine and standalone player. */
public final class PlayerIcons {
    private static final Map<String, Image> IMAGES = new HashMap<>();

    private PlayerIcons() {}

    public static Alert alert(Alert.AlertType type) {
        return alert(type, "");
    }

    public static Alert alert(Alert.AlertType type, String message, ButtonType... buttons) {
        Alert alert = new Alert(type, message, buttons);
        String icon = switch (type) {
            case ERROR -> "error";
            case WARNING -> "warning";
            case CONFIRMATION -> "help";
            case INFORMATION -> "about";
            case NONE -> null;
        };
        if (icon != null) alert.setGraphic(view(icon, 48));
        return alert;
    }

    public static ImageView view(String name, int size) {
        Image image = IMAGES.computeIfAbsent(name, key -> {
            var url = PlayerIcons.class.getResource("/images/icons/" + key + ".png");
            return new Image(Objects.requireNonNull(url, key).toExternalForm());
        });
        ImageView graphic = new ImageView(image);
        graphic.setPreserveRatio(true);
        graphic.setFitWidth(size);
        graphic.setFitHeight(size);
        graphic.setMouseTransparent(true);
        return graphic;
    }
}
