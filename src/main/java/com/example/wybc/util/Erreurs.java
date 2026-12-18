package com.example.wybc.util;

import com.example.wybc.db.DonneesException;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

/** Filet de sécurité : journalise toute erreur non prévue et l'affiche sans fermer l'application. */
public final class Erreurs {
    private static final Path JOURNAL = Path.of(System.getProperty("user.home"), ".whybc", "wybc.log");
    private static final Pattern URI_SECRET = Pattern.compile("((?:jdbc:)?postgres(?:ql)?://[^:@/\\s]+:)[^@/\\s]+(@)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARAM_SECRET = Pattern.compile("([?&;]?(?:password|pwd|token)=)[^&\\s;'\"]+", Pattern.CASE_INSENSITIVE);
    private static boolean dialogueOuvert;

    private Erreurs() {}

    public static void installer() {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> signaler(e));
    }

    /** Masque d'éventuels secrets (mots de passe dans les URL ou paramètres) avant journalisation. */
    public static String nettoyerSecrets(String texte) {
        if (texte == null || texte.isEmpty()) return "";
        String masque = URI_SECRET.matcher(texte).replaceAll("$1***$2");
        return PARAM_SECRET.matcher(masque).replaceAll("$1***");
    }

    public static void signaler(Throwable erreur) {
        StringWriter trace = new StringWriter();
        erreur.printStackTrace(new PrintWriter(trace));
        String propre = nettoyerSecrets(trace.toString());
        System.err.println(propre);
        try {
            Fichiers.preparerDossierPrive(JOURNAL.getParent());
            Files.writeString(JOURNAL, LocalDateTime.now() + " " + propre,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Fichiers.restreindreFichier(JOURNAL);
        } catch (IOException ignored) {
            // Le journal est facultatif.
        }
        Throwable cause = erreur;
        while (cause != null && !(cause instanceof DonneesException)) cause = cause.getCause();
        String message = cause != null ? nettoyerSecrets(cause.getMessage())
                : "Une erreur inattendue est survenue. Détails dans " + JOURNAL;
        Platform.runLater(() -> {
            if (dialogueOuvert) return;
            dialogueOuvert = true;
            Alert a = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
            a.setHeaderText("Opération impossible");
            a.setOnHidden(e -> dialogueOuvert = false);
            a.show();
        });
    }
}
