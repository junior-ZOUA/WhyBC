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
    public static final String ROUTE_UTILISATEURS = "Utilisateurs";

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
        return nombre("app.window.max-width", 1360, 760, 16_384);
    }

    public static double maxHeight() {
        return nombre("app.window.max-height", 840, 560, 16_384);
    }

    public static double minWidth() {
        return nombre("app.window.min-width", 760, 640, 16_384);
    }

    public static double minHeight() {
        return nombre("app.window.min-height", 560, 480, 16_384);
    }

    public static double screenRatio() {
        return nombre("app.window.screen-ratio", 0.94, 0.5, 1.0);
    }

    // ------------------------------------------------------------------
    // Discussion temps réel (Jakarta WebSocket)
    // ------------------------------------------------------------------

    /**
     * Demande le démarrage automatique du serveur de discussion intégré à
     * l'ouverture d'une session. Si le port est occupé (un autre poste ou une
     * autre instance héberge déjà), l'application se connecte au serveur
     * existant comme simple cliente.
     */
    public static boolean chatServeurAuto() {
        return bool("chat.serveur.auto", true);
    }

    /**
     * Autorise l'écoute WebSocket sur toutes les interfaces (0.0.0.0) pour un poste relais LAN.
     * Par défaut false : écoute uniquement en boucle locale (127.0.0.1).
     */
    public static boolean chatServeurEcouteReseau() {
        return bool("chat.serveur.ecoute-reseau", false);
    }

    /** Hôte du serveur de discussion (IP d'un poste hébergeur sur le Wi-Fi du campus). */
    public static String chatHote() {
        String hote = PROPS.getProperty("chat.serveur.hote", "127.0.0.1").strip();
        if (hote.isEmpty() || hote.contains("/") || hote.contains("\\") || hote.contains("@")) {
            return "127.0.0.1";
        }
        return hote;
    }

    /** Port d'écoute du serveur de discussion (1024–65535, 8025 par défaut). */
    public static int chatPort() {
        return (int) nombre("chat.serveur.port", 8025, 1024, 65535);
    }

    /** URL WebSocket complète du serveur de discussion. */
    public static String chatUrlWs() {
        String hote = chatHote();
        if (hote.contains(":") && !hote.startsWith("[")) hote = "[" + hote + "]";
        return "ws://" + hote + ":" + chatPort() + com.example.wybc.reseau.ServeurDiscussion.CHEMIN_PAR_DEFAUT;
    }

    // Lectures tolérantes : une propriété absente ou incorrecte retombe sur la valeur par défaut.

    private static boolean bool(String cle, boolean defaut) {
        String v = PROPS.getProperty(cle, "").strip();
        if (v.isEmpty()) return defaut;
        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("oui") || v.equals("1")) return true;
        if (v.equalsIgnoreCase("false") || v.equalsIgnoreCase("non") || v.equals("0")) return false;
        return defaut;
    }

    private static double nombre(String cle, double defaut, double min, double max) {
        try {
            double v = Double.parseDouble(PROPS.getProperty(cle, Double.toString(defaut)).strip());
            return Double.isFinite(v) && v >= min && v <= max ? v : defaut;
        } catch (RuntimeException e) {
            return defaut;
        }
    }
}
