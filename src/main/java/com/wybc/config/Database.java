package com.wybc.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Accès à la base PostgreSQL WhyBC (script schema-V4.sql).
 *
 * Configuration dans src/main/resources/application.properties :
 *   db.url      ex. jdbc:postgresql://localhost:5432/wybc
 *   db.user     ex. wybc_app
 *   db.password ...
 * Les variables d'environnement WYBC_DB_URL / WYBC_DB_USER / WYBC_DB_PASSWORD
 * priment sur le fichier (utile en production : ne pas commiter les secrets).
 *
 * Pour un vrai pool, remplacer par HikariCP (une seule dépendance Maven).
 * Les accès BD ne doivent JAMAIS être faits sur le thread JavaFX :
 * encapsuler les appels dans javafx.concurrent.Task ou Service.
 */
public final class Database {

    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = Database.class.getResourceAsStream("/application.properties")) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException e) {
            // fichier absent : on retombera sur les variables d'environnement
        }
    }

    private Database() { }

    private static String conf(String cleFichier, String cleEnv) {
        String env = System.getenv(cleEnv);
        return (env != null && !env.isBlank()) ? env : PROPS.getProperty(cleFichier, "");
    }

    public static String url()      { return conf("db.url", "WYBC_DB_URL"); }
    public static String user()     { return conf("db.user", "WYBC_DB_USER"); }
    public static String password() { return conf("db.password", "WYBC_DB_PASSWORD"); }

    public static boolean estConfigure() { return !url().isBlank(); }

    /** Ouvre une connexion JDBC. À utiliser en try-with-resources. */
    public static Connection getConnection() throws SQLException {
        if (!estConfigure()) {
            throw new SQLException("Base non configurée : renseigner db.url/db.user/db.password dans application.properties.");
        }
        return DriverManager.getConnection(url(), user(), password());
    }

    /**
     * Vérifie la connexion (SELECT 1).
     * @return null si OK, sinon le message d'erreur à afficher.
     */
    public static String testConnexion() {
        try (Connection c = getConnection();
             var st = c.createStatement();
             var rs = st.executeQuery("SELECT 1")) {
            rs.next();
            return null;
        } catch (SQLException e) {
            return e.getMessage();
        }
    }
}
