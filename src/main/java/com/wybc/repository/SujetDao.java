package com.wybc.repository;

import com.wybc.config.Database;
import com.wybc.model.Data;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO d'accès aux épreuves (table epreuve + vues/fonctions du script V4).
 * Exemple volontairement simple (JDBC pur, PreparedStatement systématique).
 * Chaque méthode doit être appelée HORS du thread JavaFX (Task/Service).
 */
public final class SujetDao {

    /**
     * Liste des épreuves visibles par un utilisateur.
     * Utilise la fonction epreuves_visibles(p_id_utilisateur) du schéma V4.
     * Convertit les libellés de la BD (« Licence 2 ») vers l'affichage court (« L2 »).
     */
    public List<Data.Sujet> listerSujets(String idUtilisateur) throws SQLException {
        String sql = """
                SELECT e.titre,
                       m.libelle            AS matiere,
                       'L' || n.ordre       AS niveau,
                       e.annee_epreuve      AS annee,
                       (e.statut = 'publie')::boolean AS publie,
                       EXISTS (SELECT 1 FROM fichier_epreuve f
                               WHERE f.id_epreuve = e.id_epreuve AND f.type_fichier = 'sujet')   AS a_sujet,
                       EXISTS (SELECT 1 FROM fichier_epreuve f
                               WHERE f.id_epreuve = e.id_epreuve AND f.type_fichier = 'corrige') AS a_corrige
                FROM epreuves_visibles(?) e
                JOIN matiere m ON m.id_matiere = e.id_matiere
                JOIN niveau  n ON n.id_niveau  = e.id_niveau
                ORDER BY e.annee_epreuve DESC, e.titre
                """;
        List<Data.Sujet> sujets = new ArrayList<>();
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, java.util.UUID.fromString(idUtilisateur));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sujets.add(new Data.Sujet(
                            rs.getString("titre"),
                            rs.getString("matiere"),
                            rs.getString("niveau"),
                            rs.getInt("annee"),
                            rs.getBoolean("a_sujet"),
                            rs.getBoolean("a_corrige")));
                }
            }
        }
        return sujets;
    }

    /**
     * Envoie un message dans un groupe via la procédure stockée envoyer_message.
     * Le rôle de l'expéditeur et le contenu sont revérifiés par les triggers du schéma.
     */
    public void envoyerMessage(String idGroupe, String idExpediteur, String contenu) throws SQLException {
        try (Connection c = Database.getConnection();
             CallableStatement cs = c.prepareCall("{call envoyer_message(?, ?, ?, NULL, NULL)}")) {
            cs.setObject(1, java.util.UUID.fromString(idGroupe));
            cs.setObject(2, java.util.UUID.fromString(idExpediteur));
            cs.setString(3, contenu);
            cs.execute();
        }
    }

    /** Authentification : retrouver un utilisateur actif par e-mail. */
    public UtilisateurBd trouverParEmail(String email) throws SQLException {
        String sql = """
                SELECT id_utilisateur, nom, prenom, role, mot_de_passe_hash
                FROM utilisateur
                WHERE lower(email) = lower(?) AND est_actif
                """;
        try (Connection c = Database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new UtilisateurBd(
                        rs.getObject("id_utilisateur", java.util.UUID.class).toString(),
                        rs.getString("nom"),
                        rs.getString("prenom"),
                        rs.getString("role"),
                        rs.getString("mot_de_passe_hash"));
            }
        }
    }

    /** Enregistre BD minimal pour le login (le hash doit être vérifié côté Java avec bcrypt). */
    public record UtilisateurBd(String id, String nom, String prenom, String role, String hashMotDePasse) {
        public boolean estEnseignant() { return "enseignant".equals(role); }
    }
}
