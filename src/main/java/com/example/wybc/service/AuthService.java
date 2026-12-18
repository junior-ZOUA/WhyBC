package com.example.wybc.service;

import com.example.wybc.db.Database;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.AppState;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Comptes stockés dans la table utilisateur, mots de passe dérivés par PBKDF2. */
public final class AuthService {
    private static final int ITERATIONS = 210_000;
    private static final int MAX_ESSAIS = 5;
    private static final int MAX_ENTREES_LIMITATION = 2_000;
    private static final long DELAI_BASE_MS = 30_000L;
    private static final long DELAI_MAX_MS = 300_000L;
    private static final String FAUX_HASH = hacher("Wybc-Dummy-Secret-#2026");
    private final Database db;
    private final Map<String, EtatLimitation> echecs = new ConcurrentHashMap<>();

    private record Compte(UUID id, String hash, String nom, String role, boolean actif) {}
    private record Fiche(UUID id, UUID compte, String nom, String prenom, String email) {}

    private static final class EtatLimitation {
        int consecutifs;
        int blocages;
        long bloqueJusquaMs;
    }

    public AuthService(Database db) { this.db = db; }

    /** @return null si la session est ouverte, sinon le message d'erreur. */
    public String authenticate(AppState state, String identifiant, String motDePasse) {
        String id = normaliser(identifiant);
        if (id.isEmpty() || motDePasse == null || motDePasse.isEmpty() || motDePasse.length() > 256) {
            return "Saisis ton identifiant et ton mot de passe.";
        }
        String cle = "auth:" + id.toLowerCase(Locale.ROOT);
        long attente = secondesRestantes(cle);
        if (attente > 0) {
            return "Trop d'essais. Patiente " + attente + " secondes.";
        }
        try {
            return db.transaction(c -> {
                List<Compte> comptes = Database.lister(c, """
                        SELECT u.id_utilisateur, u.mot_de_passe_hash, trim(u.prenom || ' ' || u.nom), u.role, u.est_actif
                          FROM utilisateur u
                          LEFT JOIN etudiant et ON et.id_utilisateur = u.id_utilisateur
                          LEFT JOIN enseignant en ON en.id_utilisateur = u.id_utilisateur
                         WHERE lower(u.email) = lower(?) OR upper(et.matricule) = upper(?)
                            OR upper(en.code_enseignant) = upper(?)""",
                        r -> new Compte(r.getObject(1, UUID.class), r.getString(2), r.getString(3),
                                r.getString(4), r.getBoolean(5)), id, id, id);
                String hash = comptes.isEmpty() ? FAUX_HASH : comptes.get(0).hash();
                boolean valide = verifier(motDePasse, hash) && !comptes.isEmpty();
                if (!valide) {
                    enregistrerEchec(cle);
                    return "Identifiant ou mot de passe incorrect. Première connexion ? Active ton compte.";
                }
                Compte compte = comptes.get(0);
                if (!compte.actif()) {
                    enregistrerEchec(cle);
                    return "Ce compte est désactivé.";
                }
                Database.executer(c, "UPDATE utilisateur SET date_derniere_connexion = now() WHERE id_utilisateur = ?", compte.id());
                Database.lister(c, "SELECT wybc_synchroniser(?)", r -> 0, compte.id());
                List<String> niveaux = Database.lister(c, """
                        SELECT CASE WHEN n.ordre <= 3 THEN 'L' || n.ordre ELSE 'M' || (n.ordre - 3) END
                          FROM inscription i JOIN classe cl USING (id_classe) JOIN niveau n USING (id_niveau)
                         WHERE i.id_utilisateur = ? ORDER BY n.ordre DESC LIMIT 1""",
                        r -> r.getString(1), compte.id());
                echecs.remove(cle);
                state.resetSession();
                state.setUserId(compte.id());
                state.setProf(!"etudiant".equals(compte.role()));
                state.setUser(compte.nom(), niveaux.isEmpty() ? "" : niveaux.get(0));
                state.setMatricule(id.contains("@") ? "" : id);
                return null;
            });
        } catch (DonneesException ex) {
            return ex.getMessage();
        }
    }

    /**
     * Active le compte d'une personne déjà présente dans les fiches scolaires.
     * @return null en cas de succès, sinon le message d'erreur.
     */
    public String activer(String identifiant, String email, String motDePasse) {
        String id = normaliser(identifiant);
        String mail = email == null ? "" : email.strip();
        if (id.isEmpty()) return "Saisis ton matricule (IIT-XXXX) ou ton code enseignant (ENSXXX).";
        if (!mail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || mail.length() > 254) {
            return "Adresse e-mail invalide.";
        }
        String erreurMdp = validerRobustesseMotDePasse(motDePasse, id, mail);
        if (erreurMdp != null) return erreurMdp;

        String cle = "act:" + id.toLowerCase(Locale.ROOT);
        long attente = secondesRestantes(cle);
        if (attente > 0) {
            return "Trop de tentatives d'activation. Patiente " + attente + " secondes.";
        }
        boolean prof = id.toUpperCase(Locale.ROOT).startsWith("ENS");
        try {
            String resultat = db.transaction(c -> creer(c, prof, id, mail, motDePasse));
            if (resultat != null) {
                enregistrerEchec(cle);
            } else {
                echecs.remove(cle);
            }
            return resultat;
        } catch (DonneesException ex) {
            return ex.getMessage();
        }
    }

    static String validerRobustesseMotDePasse(String motDePasse, String identifiant, String email) {
        if (motDePasse == null || motDePasse.length() < 8 || motDePasse.length() > 256) {
            return "Le mot de passe doit contenir entre 8 et 256 caractères.";
        }
        boolean lettre = false, chiffreOuSymbole = false;
        for (int i = 0; i < motDePasse.length(); i++) {
            char ch = motDePasse.charAt(i);
            if (Character.isISOControl(ch)) {
                return "Le mot de passe contient des caractères non autorisés.";
            }
            if (Character.isLetter(ch)) lettre = true;
            else if (!Character.isWhitespace(ch)) chiffreOuSymbole = true;
        }
        if (!lettre || !chiffreOuSymbole) {
            return "Le mot de passe doit contenir au moins une lettre et un chiffre ou symbole.";
        }
        String lower = motDePasse.toLowerCase(Locale.ROOT);
        if (identifiant != null && !identifiant.isBlank() && lower.contains(identifiant.toLowerCase(Locale.ROOT))) {
            return "Le mot de passe ne doit pas contenir ton identifiant.";
        }
        if (email != null && email.contains("@")) {
            String local = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
            if (local.length() >= 3 && lower.contains(local)) {
                return "Le mot de passe ne doit pas contenir ton adresse e-mail.";
            }
        }
        return null;
    }

    private long secondesRestantes(String cle) {
        EtatLimitation etat = echecs.get(cle);
        if (etat == null) return 0;
        synchronized (etat) {
            long restantMs = etat.bloqueJusquaMs - System.currentTimeMillis();
            return restantMs > 0 ? (restantMs + 999L) / 1000L : 0;
        }
    }

    private void enregistrerEchec(String cle) {
        if (echecs.size() >= MAX_ENTREES_LIMITATION) {
            long maintenant = System.currentTimeMillis();
            Iterator<Map.Entry<String, EtatLimitation>> it = echecs.entrySet().iterator();
            while (it.hasNext() && echecs.size() >= MAX_ENTREES_LIMITATION) {
                Map.Entry<String, EtatLimitation> entree = it.next();
                synchronized (entree.getValue()) {
                    if (entree.getValue().bloqueJusquaMs <= maintenant) it.remove();
                }
            }
            if (echecs.size() >= MAX_ENTREES_LIMITATION) echecs.clear();
        }
        EtatLimitation etat = echecs.computeIfAbsent(cle, k -> new EtatLimitation());
        synchronized (etat) {
            if (++etat.consecutifs >= MAX_ESSAIS) {
                etat.consecutifs = 0;
                long multiplicateur = 1L << Math.min(etat.blocages, 4);
                long duree = Math.min(DELAI_MAX_MS, DELAI_BASE_MS * multiplicateur);
                etat.blocages++;
                etat.bloqueJusquaMs = System.currentTimeMillis() + duree;
            }
        }
    }

    private String creer(Connection c, boolean prof, String id, String mail, String mdp) throws SQLException {
        String sql = prof
                ? "SELECT id_enseignant, id_utilisateur, nom, prenoms, email_source FROM enseignant WHERE upper(code_enseignant) = upper(?) FOR UPDATE"
                : "SELECT id_etudiant, id_utilisateur, nom_complet, '', NULL FROM etudiant WHERE upper(matricule) = upper(?) FOR UPDATE";
        List<Fiche> fiches = Database.lister(c, sql, r -> new Fiche(r.getObject(1, UUID.class),
                r.getObject(2, UUID.class), r.getString(3), r.getString(4), r.getString(5)), id);
        if (fiches.isEmpty()) return "Identifiant inconnu de la scolarité.";
        Fiche f = fiches.get(0);
        if (f.compte() != null) return "Ce compte est déjà activé : connecte-toi.";
        if (prof && (f.email() == null || !f.email().equalsIgnoreCase(mail))) {
            return "L'e-mail doit être celui de ta fiche enseignant. Sinon, contacte la scolarité.";
        }
        UUID compte = Database.lister(c, """
                INSERT INTO utilisateur (email, mot_de_passe_hash, nom, prenom, role)
                VALUES (?, ?, ?, ?, ?) RETURNING id_utilisateur""",
                r -> r.getObject(1, UUID.class), mail, hacher(mdp), f.nom(), f.prenom(),
                prof ? "enseignant" : "etudiant").get(0);
        Database.executer(c, prof ? "UPDATE enseignant SET id_utilisateur = ? WHERE id_enseignant = ?"
                : "UPDATE etudiant SET id_utilisateur = ? WHERE id_etudiant = ?", compte, f.id());
        Database.lister(c, "SELECT wybc_synchroniser(?)", r -> 0, compte);
        return null;
    }

    public void logout(AppState state) {
        if (state != null) state.resetSession();
    }

    static String normaliser(String identifiant) {
        String s = identifiant == null ? "" : identifiant.strip();
        if (s.contains("@")) return s;
        s = s.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        return s.matches("ENS-\\d{3}") ? s.replace("-", "") : s;
    }

    static String hacher(String motDePasse) {
        byte[] sel = new byte[16];
        new SecureRandom().nextBytes(sel);
        Base64.Encoder b = Base64.getEncoder();
        return "pbkdf2$" + ITERATIONS + "$" + b.encodeToString(sel) + "$"
                + b.encodeToString(deriver(motDePasse, sel, ITERATIONS));
    }

    static boolean verifier(String motDePasse, String stocke) {
        String[] p = stocke.split("\\$");
        if (p.length != 4 || !p[0].equals("pbkdf2")) return false;
        try {
            byte[] attendu = Base64.getDecoder().decode(p[3]);
            return MessageDigest.isEqual(attendu,
                    deriver(motDePasse, Base64.getDecoder().decode(p[2]), Integer.parseInt(p[1])));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] deriver(String motDePasse, byte[] sel, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), sel, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
}
