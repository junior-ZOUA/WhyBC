package com.example.wybc.util;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.List;

public final class Ui {
    private static final double RESIZE_MARGIN = 6.0;

    private Ui() {}

    public static Label text(String t, String... styles) {
        Label l = new Label(t);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        l.getStyleClass().addAll(styles);
        return l;
    }

    public static Label badge(String t, String... styles) {
        Label l = text(t, styles);
        l.setWrapText(false);
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.setAlignment(Pos.CENTER);
        return l;
    }

    public static FontIcon ikon(Feather code, int size, String... styles) {
        FontIcon fi = new FontIcon(code);
        fi.setIconSize(size);
        fi.getStyleClass().add("ikon");
        fi.getStyleClass().addAll(styles);
        return fi;
    }

    public static Button button(String t, Runnable action, String... styles) {
        Button b = new Button(t);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.getStyleClass().addAll(styles);
        b.setOnAction(e -> action.run());
        return b;
    }

    public static Button iconButton(String t, Feather iconCode, int iconSize, Runnable action, String... styles) {
        Button b = button(t, action, styles);
        b.setGraphic(ikon(iconCode, iconSize));
        return b;
    }

    public static ComboBox<String> combo(String... values) {
        ComboBox<String> c = new ComboBox<>();
        c.getItems().addAll(values);
        c.setValue(values[0]);
        return c;
    }

    public static VBox box(double gap, String style, Node... nodes) {
        VBox v = new VBox(gap, nodes);
        if (!style.isEmpty()) v.getStyleClass().add(style);
        return v;
    }

    public static HBox row(double gap, Node... nodes) {
        HBox h = new HBox(gap, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    public static Region space() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Region vspace() {
        Region r = new Region();
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static <T extends Region> T grow(T n) {
        HBox.setHgrow(n, Priority.ALWAYS);
        n.setMaxWidth(Double.MAX_VALUE);
        return n;
    }

    public static Region divider(String styleClass) {
        Region r = new Region();
        r.getStyleClass().add(styleClass);
        r.setMaxWidth(Double.MAX_VALUE);
        return r;
    }

    public static ScrollPane scroll(Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(sp, Priority.ALWAYS);
        return sp;
    }

    public static HBox brandLogo() {
        return row(10, badge("W", "logo"), text("WhyBC", "h2"));
    }

    public static void animateIn(Node node) {
        node.setOpacity(0);
        node.setTranslateY(6);

        FadeTransition fade = new FadeTransition(Duration.millis(180), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.setInterpolator(Interpolator.EASE_OUT);

        TranslateTransition slide = new TranslateTransition(Duration.millis(180), node);
        slide.setFromY(6);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);

        new ParallelTransition(fade, slide).play();
    }

    public static void bindFocus(Region wrapper, Control... inputs) {
        Runnable update = () -> {
            boolean any = false;
            for (Control c : inputs) {
                if (c.isFocused()) { any = true; break; }
            }
            if (any) {
                if (!wrapper.getStyleClass().contains("focused-field")) wrapper.getStyleClass().add("focused-field");
            } else {
                wrapper.getStyleClass().remove("focused-field");
            }
        };
        for (Control c : inputs) c.focusedProperty().addListener((o, a, b) -> update.run());
    }

    public static GridPane grid(int columns, List<? extends Region> items) {
        return grid(columns, 14, 14, items, null);
    }

    public static GridPane grid(int columns, double hgap, double vgap, List<? extends Region> items, double[] percents) {
        GridPane g = new GridPane();
        g.setHgap(hgap);
        g.setVgap(vgap);
        for (int i = 0; i < columns; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(percents != null && i < percents.length ? percents[i] : 100.0 / columns);
            g.getColumnConstraints().add(c);
        }
        for (int i = 0; i < items.size(); i++) {
            items.get(i).setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            g.add(items.get(i), i % columns, i / columns);
        }
        return g;
    }

    public static void attachWindowChrome(Stage stage, BorderPane shell) {
        SVGPath minIcon = pathIcon("M 2 7 L 12 7");
        SVGPath maxIcon = pathIcon("M 2 2 H 12 V 12 H 2 Z");
        SVGPath closeIcon = pathIcon("M 2 2 L 12 12 M 12 2 L 2 12");

        Button minBtn = chromeButton(minIcon, "Réduire", "win-btn");
        Button maxBtn = chromeButton(maxIcon, "Agrandir", "win-btn");
        Button closeBtn = chromeButton(closeIcon, "Fermer", "win-btn", "win-close");

        final boolean[] maximized = {false};
        final double[] restoreBounds = new double[4];

        Runnable toggleMax = () -> {
            if (!maximized[0]) {
                restoreBounds[0] = stage.getX();
                restoreBounds[1] = stage.getY();
                restoreBounds[2] = stage.getWidth();
                restoreBounds[3] = stage.getHeight();

                double cx = stage.getX() + stage.getWidth() / 2.0;
                double cy = stage.getY() + stage.getHeight() / 2.0;
                var screens = Screen.getScreensForRectangle(cx, cy, 1, 1);
                Rectangle2D vb = (screens.isEmpty() ? Screen.getPrimary() : screens.get(0)).getVisualBounds();

                stage.setX(vb.getMinX());
                stage.setY(vb.getMinY());
                stage.setWidth(vb.getWidth());
                stage.setHeight(vb.getHeight());
                maximized[0] = true;
                shell.getStyleClass().add("maximized");
                maxIcon.setContent("M 4 1 H 13 V 10 M 1 4 H 10 V 13 H 1 Z");
                maxBtn.setTooltip(new Tooltip("Restaurer"));
            } else {
                stage.setX(restoreBounds[0]);
                stage.setY(restoreBounds[1]);
                stage.setWidth(restoreBounds[2]);
                stage.setHeight(restoreBounds[3]);
                maximized[0] = false;
                shell.getStyleClass().remove("maximized");
                maxIcon.setContent("M 2 2 H 12 V 12 H 2 Z");
                maxBtn.setTooltip(new Tooltip("Agrandir"));
            }
        };

        minBtn.setOnAction(e -> stage.setIconified(true));
        maxBtn.setOnAction(e -> toggleMax.run());
        closeBtn.setOnAction(e -> Platform.exit());

        HBox bar = row(6, space(), minBtn, maxBtn, closeBtn);
        bar.getStyleClass().add("window-bar");

        final double[] drag = new double[2];
        bar.setOnMousePressed(e -> {
            if (e.getButton() != MouseButton.PRIMARY) return;
            drag[0] = e.getSceneX();
            drag[1] = e.getSceneY();
        });
        bar.setOnMouseDragged(e -> {
            if (e.getButton() != MouseButton.PRIMARY) return;
            if (maximized[0]) {
                double ratio = e.getSceneX() / Math.max(1, stage.getWidth());
                toggleMax.run();
                drag[0] = stage.getWidth() * ratio;
                drag[1] = 14;
            }
            stage.setX(e.getScreenX() - drag[0]);
            stage.setY(e.getScreenY() - drag[1]);
        });
        bar.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) toggleMax.run();
        });

        shell.setTop(bar);
        enableEdgeResize(stage, shell, maximized);
    }

    private static SVGPath pathIcon(String path) {
        SVGPath svg = new SVGPath();
        svg.setContent(path);
        svg.getStyleClass().add("win-icon");
        return svg;
    }

    private static Button chromeButton(SVGPath svg, String tip, String... styles) {
        StackPane graphic = new StackPane(svg);
        graphic.setPrefSize(12, 12);
        Button b = new Button();
        b.setGraphic(graphic);
        b.getStyleClass().addAll(styles);
        b.setTooltip(new Tooltip(tip));
        b.setFocusTraversable(false);
        return b;
    }

    private static void enableEdgeResize(Stage stage, Region root, boolean[] maximized) {
        final double[] start = new double[6];
        final Cursor[] activeCursor = {Cursor.DEFAULT};

        root.setOnMouseMoved(e -> {
            if (maximized[0]) {
                root.setCursor(Cursor.DEFAULT);
                return;
            }
            double x = e.getSceneX(), y = e.getSceneY();
            double w = root.getWidth(), h = root.getHeight();
            boolean left = x < RESIZE_MARGIN, right = x > w - RESIZE_MARGIN;
            boolean top = y < RESIZE_MARGIN, bottom = y > h - RESIZE_MARGIN;

            Cursor c = Cursor.DEFAULT;
            if (left && top) c = Cursor.NW_RESIZE;
            else if (right && top) c = Cursor.NE_RESIZE;
            else if (left && bottom) c = Cursor.SW_RESIZE;
            else if (right && bottom) c = Cursor.SE_RESIZE;
            else if (left) c = Cursor.W_RESIZE;
            else if (right) c = Cursor.E_RESIZE;
            else if (top) c = Cursor.N_RESIZE;
            else if (bottom) c = Cursor.S_RESIZE;
            root.setCursor(c);
        });

        root.setOnMousePressed(e -> {
            activeCursor[0] = root.getCursor();
            if (activeCursor[0] != Cursor.DEFAULT) {
                start[0] = e.getScreenX();
                start[1] = e.getScreenY();
                start[2] = stage.getX();
                start[3] = stage.getY();
                start[4] = stage.getWidth();
                start[5] = stage.getHeight();
            }
        });

        root.setOnMouseDragged(e -> {
            Cursor c = activeCursor[0];
            if (c == Cursor.DEFAULT || maximized[0]) return;
            double dx = e.getScreenX() - start[0];
            double dy = e.getScreenY() - start[1];
            double minW = stage.getMinWidth(), minH = stage.getMinHeight();

            if (c == Cursor.E_RESIZE || c == Cursor.NE_RESIZE || c == Cursor.SE_RESIZE) {
                stage.setWidth(Math.max(minW, start[4] + dx));
            }
            if (c == Cursor.S_RESIZE || c == Cursor.SE_RESIZE || c == Cursor.SW_RESIZE) {
                stage.setHeight(Math.max(minH, start[5] + dy));
            }
            if (c == Cursor.W_RESIZE || c == Cursor.NW_RESIZE || c == Cursor.SW_RESIZE) {
                double nw = Math.max(minW, start[4] - dx);
                stage.setX(start[2] + (start[4] - nw));
                stage.setWidth(nw);
            }
            if (c == Cursor.N_RESIZE || c == Cursor.NE_RESIZE || c == Cursor.NW_RESIZE) {
                double nh = Math.max(minH, start[5] - dy);
                stage.setY(start[3] + (start[5] - nh));
                stage.setHeight(nh);
            }
        });
    }

    private static final String[] TEINTES = {"#023020", "#164B3A", "#5B7067", "#8A5A2B"};

    /** Pastille ronde à initiale, de couleur stable pour un même nom. */
    public static Label avatar(String name) {
        Label l = new Label(name.isBlank() ? "?" : name.substring(0, 1).toUpperCase());
        l.getStyleClass().add("rond");
        l.setStyle("-fx-background-color:" + TEINTES[Math.floorMod(name.hashCode(), TEINTES.length)] + ";");
        return l;
    }
}
