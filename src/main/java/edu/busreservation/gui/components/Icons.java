package edu.busreservation.gui.components;

import javafx.scene.Node;
import javafx.scene.layout.Region;
import org.kordamp.ikonli.javafx.FontIcon;

/** Feather icons through Ikonli. A missing icon never breaks a screen: it renders as empty space. */
public final class Icons {

    private Icons() {
    }

    public static Node of(String literal) {
        return of(literal, 16);
    }

    public static Node of(String literal, int size) {
        try {
            FontIcon icon = new FontIcon(literal);
            icon.setIconSize(size);
            icon.getStyleClass().add("icon");
            return icon;
        } catch (RuntimeException e) {
            Region empty = new Region();
            empty.setMinSize(size, size);
            return empty;
        }
    }
}
