package com.example.wybc.service;

import com.example.wybc.model.AppState;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.Base64;
import java.util.Properties;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Comptes locaux (mots de passe hachés). À remplacer par l'API du backend. */
public final class AuthService {
    private final Path file = Path.of(System.getProperty("user.home"), ".whybc", "comptes.properties");

    public boolean authenticate(AppState state, String identifiant, String motDePasse) {
        String v = load().getProperty(key(identifiant));
        if (v == null || motDePasse == null) return false;
        String[] p = v.split("\\|", 5); // sel | empreinte | profil | nom | niveau
        if (!MessageDigest.isEqual(Base64.getDecoder().decode(p[1]), hash(motDePasse, Base64.getDecoder().decode(p[0])))) return false;
        state.setProf(p[2].equals("prof"));
        state.resetSession();
        state.setUser(p[3], p.length > 4 ? p[4] : "");
        return true;
    }

    /** @return null si le compte est créé, sinon le message d'erreur. */
    public String register(String nom, String identifiant, String motDePasse, boolean prof, String niveau) {
        if (nom.isBlank() || identifiant.isBlank()) return "Saisis ton nom et ton identifiant.";
        if (motDePasse.length() < 8) return "Le mot de passe doit contenir au moins 8 caractères.";
        Properties p = load();
        if (p.containsKey(key(identifiant))) return "Cet identifiant existe déjà.";
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        var b64 = Base64.getEncoder();
        p.setProperty(key(identifiant), b64.encodeToString(salt) + "|" + b64.encodeToString(hash(motDePasse, salt))
                + "|" + (prof ? "prof" : "etudiant") + "|" + nom.replace("|", " ").strip() + "|" + niveau);
        try {
            Files.createDirectories(file.getParent());
            try (var out = Files.newOutputStream(file)) { p.store(out, "Comptes WhyBC"); }
        } catch (IOException e) {
            return "Impossible d'enregistrer le compte.";
        }
        return null;
    }

    public void logout(AppState state) {
        state.resetSession();
        state.setUser("", "");
    }

    private static String key(String id) { return id == null ? "" : id.strip().toLowerCase(); }

    private Properties load() {
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (var in = Files.newInputStream(file)) { p.load(in); }
            catch (IOException e) { throw new UncheckedIOException(e); }
        }
        return p;
    }

    private static byte[] hash(String password, byte[] salt) {
        try {
            var spec = new PBEKeySpec(password.toCharArray(), salt, 210_000, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
