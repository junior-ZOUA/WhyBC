package com.example.wybc.db;

import com.example.wybc.util.Erreurs;
import com.example.wybc.util.Fichiers;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Accès PostgreSQL (JDBC). Une connexion réutilisée, une transaction par opération.
 * Configuration, par priorité décroissante :
 * variables d'environnement ({@code WYBC_DB_*}, puis {@code DATABASE_URL}),
 * {@code ~/.whybc/db.properties}, {@code ./.env}, {@code ./db.properties},
 * puis {@code application.properties}.
 */
public final class Database implements AutoCloseable {
    @FunctionalInterface public interface Travail<T> { T executer(Connection c) throws SQLException; }
    @FunctionalInterface public interface Ligne<T> { T lire(ResultSet r) throws SQLException; }

    public record Config(String url, String user, String password) {}

    private volatile String url, user, password;
    private Connection connexion;
    private boolean schemaPret;

    public Database(String url, String user, String password) {
        Config cfg = normaliser(url, user, password);
        this.url = cfg.url();
        this.user = cfg.user();
        this.password = cfg.password();
    }

    public static Database depuisConfiguration() {
        Config cfg = chargerConfiguration(Path.of("").toAbsolutePath(), fichierConfigurationUtilisateur(), System.getenv());
        return new Database(cfg.url(), cfg.user(), cfg.password());
    }

    public static Path fichierConfigurationUtilisateur() {
        return Path.of(System.getProperty("user.home"), ".whybc", "db.properties");
    }

    static Config chargerConfiguration(Path repertoireProjet, Path fichierUtilisateur, Map<String, String> env) {
        String[] etat = {"", "", ""};
        try (InputStream in = Database.class.getResourceAsStream("/application.properties")) {
            if (in != null) {
                Properties p = new Properties();
                chargerProprietesNonVides(p, in);
                appliquerCouche(etat, p.getProperty("db.url", ""), p.getProperty("db.user", ""),
                        p.getProperty("db.password", ""));
            }
        } catch (IOException e) {
            System.err.println("[BD] application.properties illisible : " + e.getMessage());
        }
        if (repertoireProjet != null) {
            chargerFichierProprietes(etat, repertoireProjet.resolve("db.properties"));
            chargerDotEnv(etat, repertoireProjet.resolve(".env"));
        }
        chargerFichierProprietes(etat, fichierUtilisateur);

        String envUrl = premierNonVide(envValeur(env, "WYBC_DB_URL"), envValeur(env, "DATABASE_URL"));
        appliquerCouche(etat, envUrl, envValeur(env, "WYBC_DB_USER"), envValeur(env, "WYBC_DB_PASSWORD"));
        return normaliser(etat[0], etat[1], etat[2]);
    }

    private static void appliquerCouche(String[] etat, String rawUrl, String rawUser, String rawPassword) {
        String u = rawUrl == null ? "" : rawUrl.strip();
        String usr = rawUser == null ? "" : rawUser.strip();
        String pwd = rawPassword == null ? "" : rawPassword.strip();
        if (!u.isEmpty()) {
            Config depuisUrl = normaliser(u, "", "");
            etat[0] = depuisUrl.url();
            if (!depuisUrl.user().isEmpty()) etat[1] = depuisUrl.user();
            if (!depuisUrl.password().isEmpty()) etat[2] = depuisUrl.password();
        }
        if (!usr.isEmpty()) etat[1] = usr;
        if (!pwd.isEmpty()) etat[2] = pwd;
    }

    private static void chargerFichierProprietes(String[] etat, Path chemin) {
        if (chemin == null || !Files.isReadable(chemin)) return;
        try (InputStream f = Files.newInputStream(chemin)) {
            Properties p = new Properties();
            chargerProprietesNonVides(p, f);
            appliquerCouche(etat, p.getProperty("db.url", ""), p.getProperty("db.user", ""),
                    p.getProperty("db.password", ""));
        } catch (IOException e) {
            System.err.println("[BD] Configuration illisible (" + chemin + ") : " + e.getMessage());
        }
    }

    private static void chargerProprietesNonVides(Properties cible, InputStream in) throws IOException {
        Properties tmp = new Properties();
        tmp.load(in);
        for (String cle : tmp.stringPropertyNames()) {
            String val = tmp.getProperty(cle, "").strip();
            if (!val.isEmpty()) cible.setProperty(cle, val);
        }
    }

    private static void chargerDotEnv(String[] etat, Path dotEnv) {
        if (dotEnv == null || !Files.isReadable(dotEnv)) return;
        try {
            Properties p = new Properties();
            for (String brute : Files.readAllLines(dotEnv, StandardCharsets.UTF_8)) {
                String ligne = brute.strip();
                if (ligne.isEmpty() || ligne.startsWith("#")) continue;
                if (ligne.startsWith("export ")) ligne = ligne.substring(7).strip();
                int eq = ligne.indexOf('=');
                if (eq <= 0) continue;
                String cle = ligne.substring(0, eq).strip();
                String val = retirerGuillemets(ligne.substring(eq + 1).strip());
                if (val.isEmpty()) continue;
                switch (cle) {
                    case "WYBC_DB_URL" -> p.setProperty("db.url", val);
                    case "DATABASE_URL" -> p.putIfAbsent("db.url", val);
                    case "WYBC_DB_USER" -> p.setProperty("db.user", val);
                    case "WYBC_DB_PASSWORD" -> p.setProperty("db.password", val);
                    default -> { }
                }
            }
            appliquerCouche(etat, p.getProperty("db.url", ""), p.getProperty("db.user", ""),
                    p.getProperty("db.password", ""));
        } catch (IOException e) {
            System.err.println("[BD] .env illisible : " + e.getMessage());
        }
    }

    private static String envValeur(Map<String, String> env, String nom) {
        if (env == null) return "";
        String v = env.get(nom);
        return v == null ? "" : v.strip();
    }

    private static String premierNonVide(String... valeurs) {
        for (String v : valeurs) {
            if (v != null && !v.isBlank()) return v.strip();
        }
        return "";
    }

    private static String retirerGuillemets(String s) {
        if (s.length() >= 2 && ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\"")))) {
            return s.substring(1, s.length() - 1).strip();
        }
        return s;
    }

    /**
     * Normalise une configuration PostgreSQL / Neon : accepte {@code postgresql://...},
     * {@code postgres://...}, {@code psql '...'} ou {@code jdbc:postgresql://...}, extrait
     * d'éventuels identifiants intégrés et active {@code sslmode=require} pour les hôtes distants.
     */
    public static Config normaliser(String rawUrl, String rawUser, String rawPassword) {
        String u = rawUrl == null ? "" : rawUrl.strip();
        String usr = rawUser == null ? "" : rawUser.strip();
        String pwd = rawPassword == null ? "" : rawPassword.strip();
        if (u.toLowerCase(Locale.ROOT).startsWith("psql ")) {
            u = u.substring(5).strip();
        }
        u = retirerGuillemets(u);
        if (u.isEmpty()) return new Config("", usr, pwd);

        String lower = u.toLowerCase(Locale.ROOT);
        if (lower.startsWith("postgres://")) {
            u = "jdbc:postgresql://" + u.substring("postgres://".length());
        } else if (lower.startsWith("postgresql://")) {
            u = "jdbc:" + u;
        }

        if (!u.toLowerCase(Locale.ROOT).startsWith("jdbc:postgresql://")) {
            return new Config(u, usr, pwd);
        }

        try {
            URI uri = URI.create(u.substring("jdbc:".length()));
            String userInfo = uri.getRawUserInfo();
            if (userInfo != null && !userInfo.isEmpty()) {
                int sep = userInfo.indexOf(':');
                String extraitUser = decoderUrl(sep >= 0 ? userInfo.substring(0, sep) : userInfo);
                String extraitPwd = sep >= 0 ? decoderUrl(userInfo.substring(sep + 1)) : "";
                if (usr.isEmpty()) usr = extraitUser;
                if (pwd.isEmpty()) pwd = extraitPwd;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return new Config(u, usr, pwd);
            }
            int port = uri.getPort();
            String path = uri.getRawPath();
            String query = uri.getRawQuery();
            StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                    .append(host);
            if (port > 0) jdbc.append(':').append(port);
            jdbc.append(path == null || path.isEmpty() ? "/" : path);

            StringBuilder params = new StringBuilder();
            if (query != null && !query.isEmpty()) {
                for (String paire : query.split("&")) {
                    if (paire.isEmpty()) continue;
                    int eq = paire.indexOf('=');
                    String k = eq >= 0 ? paire.substring(0, eq) : paire;
                    String v = eq >= 0 ? decoderUrl(paire.substring(eq + 1)) : "";
                    if (k.equalsIgnoreCase("user")) {
                        if (usr.isEmpty() && !v.isEmpty()) usr = v;
                        continue;
                    }
                    if (k.equalsIgnoreCase("password")) {
                        if (pwd.isEmpty() && !v.isEmpty()) pwd = v;
                        continue;
                    }
                    if (!params.isEmpty()) params.append('&');
                    params.append(paire);
                }
            }
            if (!estHoteLocal(host) && (query == null || !query.toLowerCase(Locale.ROOT).contains("sslmode="))) {
                if (!params.isEmpty()) params.append('&');
                params.append("sslmode=require");
            }
            if (!params.isEmpty()) jdbc.append('?').append(params);
            return new Config(jdbc.toString(), usr, pwd);
        } catch (IllegalArgumentException e) {
            return new Config(u, usr, pwd);
        }
    }

    private static String decoderUrl(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '%' && i + 2 < s.length()) {
                int hi = Character.digit(s.charAt(i + 1), 16);
                int lo = Character.digit(s.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    out.write((hi << 4) | lo);
                    i += 2;
                    continue;
                }
            }
            byte[] octets = String.valueOf(ch).getBytes(StandardCharsets.UTF_8);
            out.writeBytes(octets);
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    private static boolean estHoteLocal(String host) {
        String h = host == null ? "" : host.toLowerCase(Locale.ROOT);
        return h.equals("localhost") || h.equals("127.0.0.1") || h.equals("::1")
                || h.equals("[::1]") || h.equals("0.0.0.0");
    }

    /** Enregistre la configuration dans {@code ~/.whybc/db.properties}. */
    public static Config enregistrerConfigurationLocale(String rawUrl, String rawUser, String rawPassword) {
        Config cfg = normaliser(rawUrl, rawUser, rawPassword);
        if (cfg.url().isEmpty()) {
            throw new DonneesException("Saisis l'URL PostgreSQL / Neon (ex. postgresql://... ou jdbc:postgresql://...).");
        }
        Path cible = fichierConfigurationUtilisateur();
        try {
            Fichiers.preparerDossierPrive(cible.getParent());
            Properties p = new Properties();
            p.setProperty("db.url", cfg.url());
            p.setProperty("db.user", cfg.user());
            p.setProperty("db.password", cfg.password());
            try (OutputStream out = Files.newOutputStream(cible)) {
                p.store(out, "WhyBC - Connexion PostgreSQL / Neon");
            }
            Fichiers.restreindreFichier(cible);
            return cfg;
        } catch (IOException e) {
            throw new DonneesException("Impossible d'enregistrer " + cible + " : " + e.getMessage(), e);
        }
    }

    /** Vérifie que la base cible répond et contient le schéma WyBC. */
    public static void testerConnexion(String rawUrl, String rawUser, String rawPassword) {
        Config cfg = normaliser(rawUrl, rawUser, rawPassword);
        if (cfg.url().isEmpty()) {
            throw new DonneesException("Saisis d'abord l'URL de la base de données.");
        }
        try (Database test = new Database(cfg.url(), cfg.user(), cfg.password())) {
            test.transaction(c -> null);
        }
    }

    public synchronized void rechargerConfiguration() {
        close();
        schemaPret = false;
        Config cfg = chargerConfiguration(Path.of("").toAbsolutePath(), fichierConfigurationUtilisateur(), System.getenv());
        this.url = cfg.url();
        this.user = cfg.user();
        this.password = cfg.password();
    }

    public boolean estConfiguree() {
        String u = url;
        return u != null && !u.isBlank();
    }

    public boolean estLocale() {
        if (!estConfiguree()) return false;
        String u = url;
        if (!u.toLowerCase(Locale.ROOT).startsWith("jdbc:postgresql://")) return false;
        try {
            URI uri = URI.create(u.substring("jdbc:".length()));
            return estHoteLocal(uri.getHost());
        } catch (IllegalArgumentException e) {
            return u.contains("localhost") || u.contains("127.0.0.1");
        }
    }

    /** Résumé lisible de la base ciblée (sans identifiants). */
    public String resumeCible() {
        if (!estConfiguree()) return "Non configurée";
        String u = url;
        if (u.toLowerCase(Locale.ROOT).startsWith("jdbc:postgresql://")) {
            try {
                URI uri = URI.create(u.substring("jdbc:".length()));
                if (uri.getHost() != null) {
                    String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
                    String path = uri.getRawPath() == null ? "" : uri.getRawPath();
                    return uri.getHost() + port + path;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return u;
    }

    public String url() { return url == null ? "" : url; }
    public String user() { return user == null ? "" : user; }

    /** Nouvelle instance avec la même configuration (connexion indépendante). */
    public Database dupliquer() { return new Database(url, user, password); }

    public synchronized <T> T transaction(Travail<T> travail) {
        try {
            Connection c = connexion();
            try {
                T resultat = travail.executer(c);
                c.commit();
                return resultat;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException ignored) { close(); }
                throw e;
            }
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("08")) close();
            throw new DonneesException(message(e), e);
        }
    }

    private Connection connexion() throws SQLException {
        if (!estConfiguree()) {
            throw new DonneesException("Aucune base de données n'est configurée. Clique sur « Configurer la base » "
                    + "pour saisir la connexion Neon, ou renseigne db.properties / ~/.whybc/db.properties.");
        }
        if (connexion == null || connexion.isClosed() || !connexion.isValid(4)) {
            close();
            Properties p = new Properties();
            if (user != null && !user.isEmpty()) p.setProperty("user", user);
            if (password != null && !password.isEmpty()) p.setProperty("password", password);
            p.setProperty("connectTimeout", "15");
            p.setProperty("socketTimeout", "30");
            p.setProperty("ApplicationName", "WhyBC");
            connexion = DriverManager.getConnection(url, p);
            connexion.setAutoCommit(false);
        }
        if (!schemaPret) preparerSchema(connexion);
        return connexion;
    }

    private void preparerSchema(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            try (ResultSet r = s.executeQuery("SELECT to_regclass('utilisateur') IS NOT NULL")) {
                r.next();
                if (!r.getBoolean(1)) {
                    c.rollback();
                    throw new DonneesException("La base ne contient pas les tables WyBC. Exécute d'abord "
                            + "01_base_wybc.sql (voir README).");
                }
            }
            try (InputStream in = Database.class.getResourceAsStream("/db/02_complement.sql")) {
                s.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new DonneesException("Script complémentaire illisible.", e);
            }
            c.commit();
            schemaPret = true;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        }
    }

    private String message(SQLException e) {
        String etat = e.getSQLState() == null ? "" : e.getSQLState();
        String brut = Erreurs.nettoyerSecrets(e.getMessage());
        if (etat.startsWith("08")) {
            return "Base PostgreSQL injoignable (" + resumeCible() + "). Vérifie ta connexion internet et la configuration.";
        }
        if (etat.startsWith("28")) {
            return "PostgreSQL refuse la connexion de « " + user + " ». Vérifie tes identifiants de base de données.";
        }
        if (etat.equals("3D000")) return "La base de données indiquée n'existe pas (" + resumeCible() + ").";
        if (etat.equals("P0001")) return brut.replaceFirst("(?s)^[^:]*:\\s*", "").split("\n")[0];
        if (etat.equals("23505")) return "Cet élément existe déjà.";
        return "Erreur PostgreSQL " + etat + " : " + brut.split("\n")[0];
    }

    public static <T> List<T> lister(Connection c, String sql, Ligne<T> ligne, Object... params) throws SQLException {
        try (PreparedStatement s = preparer(c, sql, params); ResultSet r = s.executeQuery()) {
            List<T> resultat = new ArrayList<>();
            while (r.next()) resultat.add(ligne.lire(r));
            return resultat;
        }
    }

    public static int executer(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement s = preparer(c, sql, params)) {
            s.execute();
            return s.getUpdateCount();
        }
    }

    private static PreparedStatement preparer(Connection c, String sql, Object... params) throws SQLException {
        PreparedStatement s = c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
        return s;
    }

    public <T> List<T> lister(String sql, Ligne<T> ligne, Object... params) {
        return transaction(c -> lister(c, sql, ligne, params));
    }

    @Override
    public synchronized void close() {
        if (connexion != null) {
            try { connexion.close(); } catch (SQLException ignored) { }
            connexion = null;
        }
    }
}
