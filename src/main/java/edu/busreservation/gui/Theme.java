package edu.busreservation.gui;

/** Gives every scene the same stylesheet. */
public final class Theme {

    private Theme() {
    }

    public static String stylesheet() {
        return Theme.class.getResource("/styles/main.css").toExternalForm();
    }
}
