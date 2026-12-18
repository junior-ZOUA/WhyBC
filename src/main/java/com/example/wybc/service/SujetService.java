package com.example.wybc.service;

import com.example.wybc.db.Database;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.AppState;
import com.example.wybc.model.Contact;
import com.example.wybc.model.Sujet;
import com.example.wybc.util.Fichiers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Épreuves (tables epreuve, fichier_epreuve, acces_epreuve, favori). */
public final class SujetService {
    private final Database db;
    private final AppState state;

    public SujetService(Database db, AppState state) {
        this.db = db;
        this.state = state;
    }

    public List<Sujet> findAll() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT e.id_epreuve::text, e.titre, m.libelle,
                       CASE WHEN n.ordre <= 3 THEN 'L' || n.ordre ELSE 'M' || (n.ordre - 3) END,
                       e.annee_epreuve,
                       s.id_fichier::text, s.nom_fichier, c.id_fichier::text, c.nom_fichier, e.consigne,
                       trim(u.prenom || ' ' || u.nom),
                       EXISTS (SELECT 1 FROM favori f WHERE f.id_epreuve = e.id_epreuve AND f.id_utilisateur = ?)
                  FROM epreuves_visibles(?) e
                  JOIN matiere m USING (id_matiere)
                  JOIN niveau n USING (id_niveau)
                  JOIN utilisateur u ON u.id_utilisateur = e.id_auteur
                  LEFT JOIN fichier_epreuve s ON s.id_epreuve = e.id_epreuve AND s.type_fichier = 'sujet'
                  LEFT JOIN fichier_epreuve c ON c.id_epreuve = e.id_epreuve AND c.type_fichier = 'corrige'
                 ORDER BY e.date_creation DESC""",
                r -> new Sujet(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getInt(5),
                        r.getString(6) != null, r.getString(8) != null, r.getString(7), r.getString(9),
                        r.getString(10), r.getString(11),
                        r.getString(2) + " — " + r.getString(3) + " (" + r.getInt(5) + ")", 0, r.getBoolean(12)),
                moi, moi);
    }

    public List<String> matieres() {
        return db.lister("SELECT libelle FROM matiere ORDER BY libelle", r -> r.getString(1));
    }

    /** Classes de l'enseignant connecté. */
    public List<Contact> mesClasses() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT c.id_classe, n.libelle || ' ' || c.nom FROM enseignement e
                  JOIN classe c USING (id_classe) JOIN niveau n USING (id_niveau)
                 WHERE e.id_utilisateur = ? ORDER BY 2""",
                r -> new Contact(r.getObject(1, UUID.class), r.getString(2)), moi);
    }

    public List<Sujet> search(String query, String level, String type, String year, boolean sortByTitle) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        Comparator<Sujet> ordre = sortByTitle
                ? Comparator.comparing(Sujet::titre, Collator.getInstance(Locale.FRENCH))
                : Comparator.comparingInt(Sujet::annee).reversed();
        return findAll().stream()
                .filter(s -> (s.titre() + " " + s.matiere() + " " + s.niveau() + " " + s.annee() + " " + s.auteur())
                        .toLowerCase(Locale.ROOT).contains(q))
                .filter(s -> level == null || level.startsWith("Tous") || s.niveau().equals(level))
                .filter(s -> type == null || type.equals("Tous") || (type.equals("Sujet") ? s.sujet() : s.corrige()))
                .filter(s -> year == null || year.equals("Toutes") || String.valueOf(s.annee()).equals(year))
                .sorted(ordre)
                .toList();
    }

    /**
     * Publie ou modifie une épreuve. pdfSujet / pdfCorrige : nouveau fichier à téléverser,
     * ou null pour conserver l'existant.
     */
    public void publier(String idExistant, String titre, String matiere, String niveau, int annee,
                        String consigne, Path pdfSujet, boolean avecCorrige, Path pdfCorrige, UUID classe) {
        UUID moi = exigerSession();
        if (!state.isProf()) {
            throw new DonneesException("Seuls les enseignants peuvent publier une épreuve.");
        }
        String titrePropre = titre == null ? "" : titre.strip();
        String matierePropre = matiere == null ? "" : matiere.strip();
        String consignePropre = consigne == null ? "" : consigne.strip();
        String niveauPropre = niveau == null ? "" : niveau.strip().toUpperCase(Locale.ROOT);
        if (titrePropre.isEmpty() || titrePropre.length() > 200) {
            throw new DonneesException("Indique un titre valide (200 caractères maximum).");
        }
        if (matierePropre.isEmpty() || matierePropre.length() > 120) {
            throw new DonneesException("Indique une matière valide (120 caractères maximum).");
        }
        if (consignePropre.length() > 2_000) {
            throw new DonneesException("Les consignes sont limitées à 2 000 caractères.");
        }
        if (annee < 1950 || annee > 2100) {
            throw new DonneesException("Année d'épreuve invalide.");
        }
        if (!niveauPropre.matches("L[1-3]|M[1-2]")) {
            throw new DonneesException("Niveau invalide.");
        }
        db.transaction(c -> {
            Database.executer(c, "INSERT INTO matiere (libelle) VALUES (?) ON CONFLICT (libelle) DO NOTHING", matierePropre);
            UUID idMatiere = un(c, "SELECT id_matiere FROM matiere WHERE libelle = ?", matierePropre);
            int ordre = Integer.parseInt(niveauPropre.substring(1)) + (niveauPropre.startsWith("M") ? 3 : 0);
            UUID idNiveau = un(c, "SELECT id_niveau FROM niveau WHERE ordre = ?", ordre);
            UUID id;
            if (idExistant == null || idExistant.isEmpty()) {
                id = un(c, """
                        INSERT INTO epreuve (titre, annee_epreuve, id_auteur, id_matiere, id_niveau, consigne)
                        VALUES (?, ?, ?, ?, ?, ?) RETURNING id_epreuve""",
                        titrePropre, annee, moi, idMatiere, idNiveau, consignePropre);
            } else {
                id = UUID.fromString(idExistant);
                int n = Database.executer(c, """
                        UPDATE epreuve SET titre = ?, annee_epreuve = ?, id_matiere = ?, id_niveau = ?, consigne = ?
                         WHERE id_epreuve = ? AND id_auteur = ?""",
                        titrePropre, annee, idMatiere, idNiveau, consignePropre, id, moi);
                if (n != 1) throw new DonneesException("Seul l'auteur peut modifier cette épreuve.");
            }
            if (pdfSujet != null) deposer(c, id, "sujet", pdfSujet);
            if (!avecCorrige) Database.executer(c, "DELETE FROM fichier_epreuve WHERE id_epreuve = ? AND type_fichier = 'corrige'", id);
            else if (pdfCorrige != null) deposer(c, id, "corrige", pdfCorrige);
            if (classe != null) {
                Database.executer(c, "INSERT INTO acces_epreuve (id_epreuve, id_classe) VALUES (?, ?) ON CONFLICT DO NOTHING", id, classe);
            }
            Database.executer(c, "UPDATE epreuve SET statut = 'publie' WHERE id_epreuve = ?", id);
            return null;
        });
    }

    private UUID exigerSession() {
        UUID moi = state.userId();
        if (moi == null) throw new DonneesException("Session non authentifiée.");
        return moi;
    }

    private static UUID un(Connection c, String sql, Object... params) throws SQLException {
        return Database.lister(c, sql, r -> r.getObject(1, UUID.class), params).stream().findFirst()
                .orElseThrow(() -> new DonneesException("Référence introuvable dans la base."));
    }

    private void deposer(Connection c, UUID epreuve, String type, Path pdf) throws SQLException {
        byte[] contenu;
        try {
            Fichiers.verifierPdf(pdf);
            contenu = Files.readAllBytes(pdf);
        } catch (IOException e) {
            throw new DonneesException("Fichier PDF invalide ou illisible : " + e.getMessage(), e);
        }
        String nomFichier = Fichiers.nettoyerNom(pdf.getFileName().toString(), type + ".pdf", 120);
        Database.executer(c, "DELETE FROM fichier_epreuve WHERE id_epreuve = ? AND type_fichier = ?", epreuve, type);
        UUID id = UUID.randomUUID();
        Database.executer(c, """
                INSERT INTO fichier_epreuve (id_fichier, type_fichier, nom_fichier, url, taille_octets, id_epreuve)
                VALUES (?, ?, ?, ?, ?, ?)""",
                id, type, nomFichier, "db:" + id, (long) contenu.length, epreuve);
        Database.executer(c, "INSERT INTO wybc_fichier_contenu VALUES (?, ?)", id, contenu);
    }

    /** Télécharge le PDF depuis la base dans le cache local. */
    public Path telecharger(Sujet sujet, boolean corrige) {
        UUID moi = exigerSession();
        UUID idSujet;
        try {
            idSujet = UUID.fromString(sujet.id());
        } catch (IllegalArgumentException e) {
            throw new DonneesException("Identifiant d'épreuve invalide.");
        }
        List<byte[]> contenu = db.lister("""
                SELECT w.contenu FROM fichier_epreuve f JOIN wybc_fichier_contenu w USING (id_fichier)
                 WHERE f.id_epreuve = ? AND f.type_fichier = ? AND epreuve_visible(?, f.id_epreuve)""",
                r -> r.getBytes(1), idSujet, corrige ? "corrige" : "sujet", moi);
        if (contenu.isEmpty()) throw new DonneesException("Ce fichier n'est pas disponible.");
        try {
            Path dossier = Path.of(System.getProperty("user.home"), ".whybc", "cache").normalize();
            Fichiers.preparerDossierPrive(dossier);
            Path cible = dossier.resolve(idSujet + (corrige ? "-corrige" : "-sujet") + ".pdf").normalize();
            if (!cible.startsWith(dossier)) {
                throw new DonneesException("Chemin de cache invalide.");
            }
            Path temporaire = Files.createTempFile(dossier, "dl-", ".pdf");
            Files.write(temporaire, contenu.get(0));
            Fichiers.restreindreFichier(temporaire);
            Path finalPath = Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
            Fichiers.restreindreFichier(finalPath);
            return finalPath;
        } catch (IOException e) {
            throw new DonneesException("Impossible d'enregistrer le PDF sur ce poste.", e);
        }
    }

    public void basculerFavori(Sujet sujet) {
        UUID moi = exigerSession();
        db.transaction(c -> {
            UUID id = UUID.fromString(sujet.id());
            if (Database.executer(c, "DELETE FROM favori WHERE id_utilisateur = ? AND id_epreuve = ?", moi, id) == 0) {
                Database.executer(c, "INSERT INTO favori (id_utilisateur, id_epreuve) VALUES (?, ?)", moi, id);
            }
            return null;
        });
    }

    /** Résumé des présences (fiches scolaires) pour l'accueil. */
    public List<String> presences() {
        UUID moi = exigerSession();
        String sql = state.isProf() ? """
                SELECT m.libelle || ' · séance ' || s.numero_seance || ' du ' || to_char(s.date_seance, 'DD/MM/YYYY')
                       || ' : ' || count(*) FILTER (WHERE p.statut = 'P') || ' présents, '
                       || count(*) FILTER (WHERE p.statut = 'A') || ' absents, '
                       || count(*) FILTER (WHERE p.statut = 'AJ') || ' justifiés'
                  FROM enseignement e JOIN seance_cours s USING (id_classe)
                  JOIN matiere m USING (id_matiere) JOIN presence_etudiant p USING (id_seance)
                 WHERE e.id_utilisateur = ?
                 GROUP BY m.libelle, s.numero_seance, s.date_seance ORDER BY s.date_seance DESC LIMIT 6""" : """
                SELECT m.libelle || ' · ' || to_char(s.date_seance, 'DD/MM/YYYY') || ' : '
                       || CASE p.statut WHEN 'P' THEN 'présent' WHEN 'A' THEN 'absent' ELSE 'absence justifiée' END
                  FROM etudiant et JOIN presence_etudiant p USING (id_etudiant)
                  JOIN seance_cours s ON s.id_seance = p.id_seance JOIN matiere m USING (id_matiere)
                 WHERE et.id_utilisateur = ? ORDER BY s.date_seance DESC LIMIT 6""";
        return db.lister(sql, r -> r.getString(1), moi);
    }
}
