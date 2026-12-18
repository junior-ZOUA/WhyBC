package com.example.wybc.service;

import com.example.wybc.db.Database;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.AppState;
import com.example.wybc.model.Contact;
import com.example.wybc.model.Groupe;

import java.util.List;
import java.util.UUID;

/** Groupes et membres (tables groupe, membre_groupe). */
public final class GroupeService {
    private final Database db;
    private final AppState state;

    public GroupeService(Database db, AppState state) {
        this.db = db;
        this.state = state;
    }

    public List<Groupe> findAll() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT g.id_groupe, g.nom, g.type_groupe, coalesce(g.description, ''),
                       (SELECT count(*) FROM membre_groupe x WHERE x.id_groupe = g.id_groupe)
                  FROM groupe g JOIN membre_groupe m USING (id_groupe)
                 WHERE m.id_utilisateur = ? AND g.type_groupe <> 'prive' ORDER BY g.nom""",
                r -> new Groupe(r.getObject(1, UUID.class), r.getString(2), type(r.getString(3)),
                        r.getString(4), r.getInt(5)), moi);
    }

    private static String type(String t) {
        return switch (t) { case "classe" -> "Classe"; case "revision" -> "Révision"; default -> "Projet"; };
    }

    public List<Groupe> filterByType(String filtre) {
        return findAll().stream().filter(g -> filtre == null || filtre.equals("Tous") || g.type().equals(filtre)).toList();
    }

    public long countByType(String filtre) { return filterByType(filtre).size(); }

    /** Tous les autres comptes activés pouvant être ajoutés au groupe. */
    public List<Contact> membresPossibles() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT u.id_utilisateur, trim(u.prenom || ' ' || u.nom) FROM utilisateur u
                 WHERE u.est_actif AND u.id_utilisateur <> ?
                 ORDER BY 2""",
                r -> new Contact(r.getObject(1, UUID.class), r.getString(2)), moi);
    }

    public UUID creer(String nom, String type, List<Contact> membres) {
        UUID moi = exigerSession();
        if (!state.isProf()) {
            throw new DonneesException("Seuls les enseignants peuvent créer un groupe.");
        }
        if (nom == null || nom.isBlank() || nom.strip().length() > 120) {
            throw new DonneesException("Indique un nom de groupe (120 caractères maximum).");
        }
        String code = "Révision".equals(type) ? "revision" : "projet";
        return db.transaction(c -> {
            // La procédure creer_groupe impose qu'un enseignant ou administrateur crée le groupe.
            UUID id = Database.lister(c, "CALL creer_groupe(?, ?, ?, 'ferme', ?, NULL, NULL, NULL)",
                    r -> r.getObject(1, UUID.class), nom.strip(), "", code, moi).get(0);
            if (membres != null) {
                for (Contact m : membres) {
                    if (m != null && m.id() != null) {
                        Database.executer(c, "CALL ajouter_membre_groupe(?, ?, 'membre')", id, m.id());
                    }
                }
            }
            return id;
        });
    }

    private UUID exigerSession() {
        UUID moi = state.userId();
        if (moi == null) throw new DonneesException("Session non authentifiée.");
        return moi;
    }
}
