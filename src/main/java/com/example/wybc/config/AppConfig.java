package com.example.wybc.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {
    public static final String FXML_MAIN = "/fxml/main-view.fxml";
    public static final String CSS_MAIN = "/css/style.css";

    public static final String COLOR_OR = "#D4A373";
    public static final String COLOR_PUCE_INACTIVE = "#C9C3B6";

    public static final String ROUTE_ACCUEIL = "Accueil";
    public static final String ROUTE_DISCUSSIONS = "Discussions";
    public static final String ROUTE_SUJETS = "Sujets";
    public static final String ROUTE_GROUPES = "Groupes";

    private static final Properties PROPS = load();

    private AppConfig() {}

    private static Properties load() {
        Properties p = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/application.properties")) {
            if (in != null) p.load(in);
        } catch (IOException ignored) {
        }
        return p;
    }

    public static String appName() {
        return PROPS.getProperty("app.name", "WhyBC");
    }

    public static String primaryFont() {
        return PROPS.getProperty("app.ui.font-primary", "Manrope");
    }

    public static double maxWidth() {
        return Double.parseDouble(PROPS.getProperty("app.window.max-width", "1360"));
    }

    public static double maxHeight() {
        return Double.parseDouble(PROPS.getProperty("app.window.max-height", "840"));
    }

    public static double minWidth() {
        return Double.parseDouble(PROPS.getProperty("app.window.min-width", "920"));
    }

    public static double minHeight() {
        return Double.parseDouble(PROPS.getProperty("app.window.min-height", "560"));
    }

    public static double screenRatio() {
        return Double.parseDouble(PROPS.getProperty("app.window.screen-ratio", "0.94"));
    }
}
