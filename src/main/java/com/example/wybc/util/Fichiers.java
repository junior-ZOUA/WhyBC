package com.example.wybc.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.UUID;

/** Bibliothèque locale de documents PDF : {@code ~/.whybc/fichiers/}. */
public final class Fichiers {

    private static final Path RACINE = Path.of(System.getProperty("user.home"), ".whybc");
    private static final Path DOSSIER = RACINE.resolve("fichiers");
    private static final long TAILLE_MAX = 50L * 1024 * 1024;

    private Fichiers() {}

    /** Copie un PDF vérifié dans la bibliothèque locale et retourne sa copie stable. */
    public static File copierVersBibliotheque(File source) throws IOException {
        if (source == null || !source.isFile() || !Files.isReadable(source.toPath())) {
            throw new IOException("Le fichier sélectionné est introuvable ou illisible.");
        }
        String nom = source.getName();
        if (!nom.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IOException("Seuls les documents PDF sont acceptés.");
        }
        verifierPdf(source.toPath());

        preparerDossierPrive(DOSSIER);
        String nomSecurise = nettoyerNom(nom, "document.pdf", 100);
        Path destination = DOSSIER.resolve(UUID.randomUUID() + "_" + nomSecurise);
        Files.copy(source.toPath(), destination, StandardCopyOption.REPLACE_EXISTING);
        restreindreFichier(destination);
        return destination.toFile().getAbsoluteFile();
    }

    /** Vérifie qu'un chemin pointe vers un PDF régulier, non vide, de taille bornée et d'en-tête valide. */
    public static void verifierPdf(Path fichier) throws IOException {
        if (fichier == null || !Files.isRegularFile(fichier) || !Files.isReadable(fichier)) {
            throw new IOException("Le fichier PDF est introuvable ou illisible.");
        }
        long taille = Files.size(fichier);
        if (taille < 8 || taille > TAILLE_MAX) {
            throw new IOException("Le PDF doit peser entre 8 octets et 50 Mo.");
        }
        verifierSignature(fichier);
    }

    /** Assainit un nom de fichier (sans séparateurs ni caractères de contrôle). */
    public static String nettoyerNom(String nomBrut, String defaut, int longueurMax) {
        String nom = nomBrut == null ? "" : nomBrut.replaceAll("[\\p{Cntrl}]+", "");
        int sep = Math.max(nom.lastIndexOf('/'), nom.lastIndexOf('\\'));
        if (sep >= 0) nom = nom.substring(sep + 1);
        nom = nom.strip().replaceAll("[^\\p{L}\\p{N}._-]", "_").replaceAll("^\\.+", "");
        if (nom.isEmpty()) return defaut;
        return nom.length() > longueurMax ? nom.substring(nom.length() - longueurMax) : nom;
    }

    /** Crée un répertoire dans {@code ~/.whybc} avec permissions limitées au propriétaire sur POSIX. */
    public static Path preparerDossierPrive(Path dossier) throws IOException {
        if (dossier.startsWith(RACINE)) {
            Files.createDirectories(RACINE);
            restreindreDossier(RACINE);
        }
        Files.createDirectories(dossier);
        restreindreDossier(dossier);
        return dossier;
    }

    public static void restreindreDossier(Path dossier) {
        try {
            Files.setPosixFilePermissions(dossier, PosixFilePermissions.fromString("rwx------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Système non POSIX (ex. Windows)
        }
    }

    public static void restreindreFichier(Path fichier) {
        try {
            Files.setPosixFilePermissions(fichier, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Système non POSIX (ex. Windows)
        }
    }

    public static Path dossierBibliotheque() throws IOException {
        return preparerDossierPrive(DOSSIER);
    }

    private static void verifierSignature(Path fichier) throws IOException {
        byte[] entete = new byte[1024];
        int lus;
        try (InputStream in = Files.newInputStream(fichier)) {
            lus = in.read(entete);
        }
        byte[] signature = {'%', 'P', 'D', 'F', '-'};
        boolean trouve = false;
        for (int i = 0; i <= lus - signature.length; i++) {
            boolean identique = true;
            for (int j = 0; j < signature.length; j++) {
                if (entete[i + j] != signature[j]) {
                    identique = false;
                    break;
                }
            }
            if (identique) {
                trouve = true;
                break;
            }
        }
        if (!trouve) throw new IOException("Le fichier ne possède pas une signature PDF valide.");
    }
}
