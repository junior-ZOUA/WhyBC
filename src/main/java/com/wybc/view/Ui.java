package com.wybc.view;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Petits constructeurs d'IHM réutilisés par le contrôleur. */
public final class Ui {
    public static Label text(String t, String... styles) {
        Label l = new Label(t); l.setWrapText(true); l.setMinHeight(Region.USE_PREF_SIZE);
        l.getStyleClass().addAll(styles); return l;
    }
    public static Button button(String t, Runnable action, String... styles) {
        Button b = new Button(t); b.setMinWidth(Region.USE_PREF_SIZE);
        b.getStyleClass().addAll(styles); b.setOnAction(e -> action.run()); return b;
    }
    public static VBox box(double gap, String style, Node... nodes) {
        VBox v = new VBox(gap, nodes); if (!style.isEmpty()) v.getStyleClass().add(style); return v;
    }
    public static HBox row(double gap, Node... nodes) {
        HBox h = new HBox(gap, nodes); h.setAlignment(javafx.geometry.Pos.CENTER_LEFT); return h;
    }
    public static Region space() { Region r = new Region(); HBox.setHgrow(r, Priority.ALWAYS); return r; }
    public static <T extends Region> T grow(T n) { HBox.setHgrow(n, Priority.ALWAYS); n.setMaxWidth(Double.MAX_VALUE); return n; }
    public static GridPane grid(int columns, java.util.List<? extends Region> items) {
        GridPane g = new GridPane(); g.setHgap(20); g.setVgap(20);
        for (int i = 0; i < columns; i++) {
            ColumnConstraints c = new ColumnConstraints(); c.setPercentWidth(100.0 / columns); g.getColumnConstraints().add(c);
        }
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE); g.add(items.get(i), i % columns, i / columns);
        }
        return g;
    }
}
