package com.example.wybc.service;

import com.example.wybc.config.AppConfig;
import com.example.wybc.db.Database;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.AppState;
import com.example.wybc.model.Contact;
import com.example.wybc.model.Conversation;
import com.example.wybc.model.Message;
import com.example.wybc.model.UtilisateurInscrit;
import com.example.wybc.reseau.ClientDiscussion;
import com.example.wybc.reseau.MessageReseau;
import com.example.wybc.reseau.ServeurDiscussion;
import com.example.wybc.util.Fichiers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Messagerie. PostgreSQL conserve tout ; le WebSocket ne transporte qu'un signal
 * « il y a du nouveau » (aucun contenu). Une vérification périodique prend le relais
 * si le WebSocket est indisponible.
 */
public final class ChatService {
    private static final long PIECE_MAX = 10L * 1024 * 1024;

    public enum EtatReseau {
        CONNECTE("Temps réel"), ACTUALISATION("Actualisation toutes les 3 s"), HORS_LIGNE("Base injoignable");
        private final String titre;
        EtatReseau(String titre) { this.titre = titre; }
        public String titre() { return titre; }
    }

    private final Database db;
    private final AppState state;
    private final List<Runnable> auditeurs = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService veille;
    private Database dbVeille;
    private volatile ClientDiscussion client;
    private volatile boolean baseOk = true;
    private String signature = "";
    private int tours;

    public ChatService(Database db, AppState state) {
        this.db = db;
        this.state = state;
    }

    public List<Conversation> conversations() {
        UUID moi = exigerSession();
        List<Conversation> liste = db.lister("""
                SELECT g.id_groupe,
                       coalesce(g.nom, (SELECT trim(u.prenom || ' ' || u.nom) FROM membre_groupe x
                                          JOIN utilisateur u USING (id_utilisateur)
                                         WHERE x.id_groupe = g.id_groupe AND x.id_utilisateur <> mg.id_utilisateur LIMIT 1),
                                'Discussion'),
                       g.type_groupe, coalesce(v.nb_non_lus, 0),
                       coalesce(d.apercu, ''), coalesce(to_char(d.date_envoi, 'DD/MM HH24:MI'), '')
                  FROM membre_groupe mg
                  JOIN groupe g USING (id_groupe)
                  LEFT JOIN v_messages_non_lus v ON v.id_groupe = mg.id_groupe AND v.id_utilisateur = mg.id_utilisateur
                  LEFT JOIN LATERAL (
                       SELECT CASE WHEN m.date_suppression IS NOT NULL THEN 'Message supprimé'
                                   ELSE left(coalesce(nullif(m.contenu, ''), 'Pièce jointe'), 80) END AS apercu,
                              m.date_envoi
                         FROM message m WHERE m.id_groupe = mg.id_groupe ORDER BY m.date_envoi DESC LIMIT 1) d ON true
                 WHERE mg.id_utilisateur = ?
                 ORDER BY d.date_envoi DESC NULLS LAST, 2""",
                r -> new Conversation(r.getObject(1, UUID.class), r.getString(2), r.getString(3), r.getInt(4),
                        r.getString(5), r.getString(6)), moi);
        Map<String, Integer> nonLus = new LinkedHashMap<>();
        liste.forEach(c -> { if (c.nonLus() > 0) nonLus.put(c.id().toString(), c.nonLus()); });
        state.setUnread(nonLus);
        return liste;
    }

    /** Les 300 derniers messages d'une conversation dont l'utilisateur est membre. */
    public List<Message> messages(UUID groupe) {
        UUID moi = exigerSession();
        if (groupe == null) throw new DonneesException("Conversation invalide.");
        return db.lister("""
                SELECT * FROM (
                  SELECT m.id_message, trim(u.prenom || ' ' || u.nom),
                         CASE WHEN m.date_suppression IS NULL THEN coalesce(m.contenu, '') ELSE '' END,
                         to_char(m.date_envoi, 'DD/MM HH24:MI'), m.id_expediteur = mg.id_utilisateur,
                         m.date_suppression IS NOT NULL, p.id_piece, p.nom_fichier, m.date_envoi
                    FROM membre_groupe mg
                    JOIN message m USING (id_groupe)
                    JOIN utilisateur u ON u.id_utilisateur = m.id_expediteur
                    LEFT JOIN piece_jointe p ON p.id_message = m.id_message AND m.date_suppression IS NULL
                   WHERE mg.id_groupe = ? AND mg.id_utilisateur = ?
                   ORDER BY m.date_envoi DESC LIMIT 300) t ORDER BY date_envoi""",
                r -> new Message(r.getObject(1, UUID.class), r.getString(2), r.getString(3), r.getString(4),
                        r.getBoolean(5), r.getBoolean(6), r.getObject(7, UUID.class), r.getString(8)),
                groupe, moi);
    }

    public void marquerLu(UUID groupe) {
        UUID moi = exigerSession();
        if (groupe == null) return;
        db.transaction(c -> Database.executer(c,
                "UPDATE membre_groupe SET date_derniere_lecture = now() WHERE id_groupe = ? AND id_utilisateur = ?",
                groupe, moi));
    }

    public void envoyer(UUID groupe, String texte, Path piece) {
        UUID moi = exigerSession();
        if (groupe == null) throw new DonneesException("Conversation invalide.");
        String contenu = texte == null ? "" : texte.strip();
        if (contenu.isEmpty() && piece == null) return;
        if (contenu.length() > 4_000) throw new DonneesException("Message trop long (4 000 caractères maximum).");
        byte[] octets = null;
        String nomPiece = null;
        if (piece != null) {
            try {
                if (!Files.isRegularFile(piece) || !Files.isReadable(piece)) {
                    throw new DonneesException("Pièce jointe introuvable ou illisible.");
                }
                long taille = Files.size(piece);
                if (taille <= 0) throw new DonneesException("La pièce jointe est vide.");
                if (taille > PIECE_MAX) throw new DonneesException("Pièce jointe limitée à 10 Mo.");
                octets = Files.readAllBytes(piece);
                nomPiece = Fichiers.nettoyerNom(piece.getFileName().toString(), "piece", 120);
            } catch (IOException e) {
                throw new DonneesException("Pièce jointe illisible.", e);
            }
        }
        byte[] donnees = octets;
        String nomFichier = nomPiece;
        db.transaction(c -> {
            UUID id = UUID.randomUUID();
            Database.executer(c, "INSERT INTO message (id_message, contenu, id_groupe, id_expediteur) VALUES (?, ?, ?, ?)",
                    id, contenu, groupe, moi);
            if (donnees != null) {
                UUID p = UUID.randomUUID();
                Database.executer(c, """
                        INSERT INTO piece_jointe (id_piece, nom_fichier, url, taille_octets, id_message)
                        VALUES (?, ?, ?, ?, ?)""",
                        p, nomFichier, "db:" + p, (long) donnees.length, id);
                Database.executer(c, "INSERT INTO wybc_piece_contenu VALUES (?, ?)", p, donnees);
            }
            return null;
        });
        signaler(groupe);
    }

    public void supprimer(UUID groupe, UUID message) {
        UUID moi = exigerSession();
        if (groupe == null || message == null) return;
        db.transaction(c -> Database.executer(c,
                "UPDATE message SET date_suppression = now() WHERE id_message = ? AND id_groupe = ? AND id_expediteur = ?",
                message, groupe, moi));
        signaler(groupe);
    }

    public void enregistrerPiece(UUID piece, Path destination) {
        UUID moi = exigerSession();
        if (piece == null || destination == null) throw new DonneesException("Pièce jointe invalide.");
        List<byte[]> contenu = db.lister("""
                SELECT w.contenu FROM wybc_piece_contenu w
                  JOIN piece_jointe p USING (id_piece) JOIN message m USING (id_message)
                  JOIN membre_groupe mg ON mg.id_groupe = m.id_groupe AND mg.id_utilisateur = ?
                 WHERE w.id_piece = ? AND m.date_suppression IS NULL""",
                r -> r.getBytes(1), moi, piece);
        if (contenu.isEmpty()) throw new DonneesException("Cette pièce jointe n'est plus disponible.");
        try {
            Files.write(destination, contenu.get(0));
        } catch (IOException e) {
            throw new DonneesException("Impossible d'enregistrer le fichier.", e);
        }
    }

    /** Tous les autres comptes activés joignables en discussion privée. */
    public List<Contact> destinataires() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT u.id_utilisateur, trim(u.prenom || ' ' || u.nom) FROM utilisateur u
                 WHERE u.est_actif AND u.id_utilisateur <> ?
                   AND peut_ecrire_en_prive(?, u.id_utilisateur) ORDER BY 2""",
                r -> new Contact(r.getObject(1, UUID.class), r.getString(2)), moi, moi);
    }

    /** Liste complète de tous les comptes activés (annuaire local / partagé). */
    public List<UtilisateurInscrit> utilisateursInscrits() {
        UUID moi = exigerSession();
        return db.lister("""
                SELECT u.id_utilisateur, trim(u.prenom || ' ' || u.nom), u.role, u.email
                  FROM utilisateur u
                 WHERE u.est_actif
                 ORDER BY CASE u.role WHEN 'enseignant' THEN 1 WHEN 'admin' THEN 2 ELSE 3 END, 2""",
                r -> {
                    UUID id = r.getObject(1, UUID.class);
                    return new UtilisateurInscrit(id, r.getString(2), r.getString(3), r.getString(4), id.equals(moi));
                });
    }

    public UUID discussionPrivee(UUID autre) {
        UUID moi = exigerSession();
        if (autre == null) throw new DonneesException("Destinataire invalide.");
        return db.lister("SELECT creer_discussion_privee(?, ?)", r -> r.getObject(1, UUID.class),
                moi, autre).get(0);
    }

    private UUID exigerSession() {
        UUID moi = state.userId();
        if (moi == null) throw new DonneesException("Session non authentifiée.");
        return moi;
    }

    // ---- Temps réel ---------------------------------------------------

    public synchronized void demarrer() {
        arreter();
        dbVeille = db.dupliquer();
        veille = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "whybc-veille");
            t.setDaemon(true);
            return t;
        });
        Database base = dbVeille;
        UUID moi = state.userId();
        veille.scheduleWithFixedDelay(() -> verifier(base, moi), 0, 3, TimeUnit.SECONDS);
    }

    /** Ne doit jamais lever d'exception : sinon la tâche périodique s'arrête. */
    private void verifier(Database base, UUID moi) {
        try {
            if (state.isOnlineMode()) connecterSiBesoin(); else fermerClient();
            String nouvelle = base.lister("""
                    SELECT count(DISTINCT mg.id_groupe) || '|' || count(m.id_message) || '|'
                           || coalesce(max(m.date_modification)::text, '')
                           || '|' || coalesce(max(mg.date_derniere_lecture)::text, '')
                      FROM membre_groupe mg LEFT JOIN message m USING (id_groupe)
                     WHERE mg.id_utilisateur = ?""", r -> r.getString(1), moi).get(0);
            boolean changement = !nouvelle.equals(signature) || !baseOk;
            signature = nouvelle;
            baseOk = true;
            if (changement) prevenir();
        } catch (RuntimeException e) {
            if (baseOk) {
                baseOk = false;
                System.err.println("[Discussion] " + e.getMessage());
                prevenir();
            }
        }
    }

    private void connecterSiBesoin() {
        ClientDiscussion actuel = client;
        if (actuel != null && actuel.estConnecte()) return;
        if (tours++ % 5 != 0) return;
        try {
            if (actuel != null) actuel.fermer();
            if (AppConfig.chatServeurAuto()) {
                String ecoute = AppConfig.chatServeurEcouteReseau() ? "0.0.0.0" : "127.0.0.1";
                ServeurDiscussion.demarrer(ecoute, AppConfig.chatPort());
            }
            ClientDiscussion nouveau = new ClientDiscussion();
            if (nouveau.connecter(AppConfig.chatUrlWs(), m -> prevenir(), this::prevenir, this::prevenir, 2_000)) {
                client = nouveau;
            } else {
                nouveau.fermer();
            }
        } catch (RuntimeException | LinkageError e) {
            System.err.println("[Discussion] Temps réel indisponible : " + e);
        }
    }

    private void signaler(UUID groupe) {
        ClientDiscussion actif = client;
        if (actif != null && actif.estConnecte()) {
            actif.envoyer(MessageReseau.systeme(groupe.toString(), "maj", state.idClient()));
        }
        prevenir();
    }

    private synchronized void fermerClient() {
        ClientDiscussion c = client;
        client = null;
        if (c != null) c.fermer();
    }

    public synchronized void arreter() {
        if (veille != null) veille.shutdownNow();
        veille = null;
        fermerClient();
        if (dbVeille != null) dbVeille.close();
        dbVeille = null;
        signature = "";
        tours = 0;
        baseOk = true;
        if (AppConfig.chatServeurAuto()) ServeurDiscussion.arreter();
    }

    public EtatReseau etatReseau() {
        if (!baseOk) return EtatReseau.HORS_LIGNE;
        ClientDiscussion actif = client;
        return state.isOnlineMode() && actif != null && actif.estConnecte()
                ? EtatReseau.CONNECTE : EtatReseau.ACTUALISATION;
    }

    public void ajouterAuditeur(Runnable a) { auditeurs.add(a); }

    public void retirerAuditeur(Runnable a) { auditeurs.remove(a); }

    private void prevenir() {
        for (Runnable a : auditeurs) {
            try { a.run(); } catch (RuntimeException e) { System.err.println("[Discussion] " + e); }
        }
    }
}
