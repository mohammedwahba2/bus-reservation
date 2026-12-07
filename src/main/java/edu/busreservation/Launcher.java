package edu.busreservation;

import javafx.application.Application;

/**
 * Starts the application without extending Application itself. Use this class as the
 * main class when you run from an IDE or from a plain classpath: it avoids the
 * "JavaFX runtime components are missing" error some setups show for Main.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(Main.class, args);
    }
}
