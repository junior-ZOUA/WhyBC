package com.wybc;

import javafx.application.Application;

/**
 * Lanceur séparé : utile quand JavaFX est sur le module-path
 * (la classe principale ne doit pas étendre Application).
 */
public class Launcher {

    public static void main(String[] args) {
        Application.launch(App.class, args);
    }
}
