package edu.busreservation.gui.components;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Small notifications in the bottom-right corner. They fade in (240 ms), stay for a
 * few seconds, fade out, and can be dismissed with a click. Errors stay longer.
 */
public final class Toast {

    public enum Kind {
        SUCCESS("fth-check-circle", "toast-success"),
        ERROR("fth-alert-circle", "toast-error"),
        WARNING("fth-alert-triangle", "toast-warning"),
        INFO("fth-info", "toast-info");

        private final String icon;
        private final String styleClass;

        Kind(String icon, String styleClass) {
            this.icon = icon;
            this.styleClass = styleClass;
        }
    }

    private static VBox container;

    private Toast() {
    }

    /** Attaches the toast layer to the window's root stack. Call once per scene. */
    public static void install(StackPane host) {
        container = new VBox(8);
        container.setAlignment(Pos.BOTTOM_RIGHT);
        container.setPickOnBounds(false);
        container.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(container, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(container, new Insets(24));
        host.getChildren().add(container);
    }

    public static void success(String message) {
        show(message, Kind.SUCCESS);
    }

    public static void error(String message) {
        show(message, Kind.ERROR);
    }

    public static void warning(String message) {
        show(message, Kind.WARNING);
    }

    public static void info(String message) {
        show(message, Kind.INFO);
    }

    public static void show(String message, Kind kind) {
        if (container == null) {
            return;
        }
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(380);
        HBox toast = new HBox(12, Icons.of(kind.icon, 18), text);
        toast.getStyleClass().addAll("toast", kind.styleClass);
        toast.setAlignment(Pos.CENTER_LEFT);
        toast.setOpacity(0);

        container.getChildren().add(toast);

        FadeTransition in = new FadeTransition(Duration.millis(240), toast);
        in.setToValue(1);
        PauseTransition hold = new PauseTransition(Duration.seconds(kind == Kind.ERROR ? 6 : 3.5));
        FadeTransition out = new FadeTransition(Duration.millis(240), toast);
        out.setToValue(0);
        SequentialTransition sequence = new SequentialTransition(in, hold, out);
        sequence.setOnFinished(e -> container.getChildren().remove(toast));
        toast.setOnMouseClicked(e -> {
            sequence.stop();
            container.getChildren().remove(toast);
        });
        sequence.play();
    }
}
