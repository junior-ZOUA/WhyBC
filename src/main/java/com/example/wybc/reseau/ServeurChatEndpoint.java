package com.example.wybc.reseau;

import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Relais WebSocket du campus : ws://hote:port/ws. */
@ServerEndpoint("/ws")
public final class ServeurChatEndpoint {

    private static final int MAX_SESSIONS = 200;
    private static final int MAX_MESSAGES_PAR_FENETRE = 30;
    private static final long FENETRE_MS = 5_000L;
    private static final long INACTIVITE_MAX_MS = TimeUnit.MINUTES.toMillis(10);
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<Session> SESSIONS = ConcurrentHashMap.newKeySet();
    private static final Map<Session, long[]> DEBITS = new ConcurrentHashMap<>();

    @OnOpen
    public void ouverture(Session session) {
        if (SESSIONS.size() >= MAX_SESSIONS) {
            fermerSilencieusement(session, CloseReason.CloseCodes.TRY_AGAIN_LATER, "Trop de connexions");
            return;
        }
        session.setMaxTextMessageBufferSize(JsonChat.TAILLE_MAX_JSON);
        session.setMaxBinaryMessageBufferSize(1);
        session.setMaxIdleTimeout(INACTIVITE_MAX_MS);
        SESSIONS.add(session);
        DEBITS.put(session, new long[]{System.currentTimeMillis(), 0});
        System.out.println("[Discussion] Client connecté (" + SESSIONS.size() + " en ligne)");
    }

    @OnMessage
    public void message(String json, Session origine) {
        if (origine == null || !SESSIONS.contains(origine)) return;
        if (!autoriserMessage(origine)) {
            retirer(origine);
            fermerSilencieusement(origine, CloseReason.CloseCodes.VIOLATED_POLICY, "Débit excessif");
            return;
        }
        if (json == null || json.length() > JsonChat.TAILLE_MAX_JSON) return;
        Map<String, String> champs = JsonChat.decoder(json);
        MessageReseau message = MessageReseau.depuis(champs);
        if (message == null || !message.estValide()) return;

        // L'heure fait autorité côté serveur : le client ne peut pas falsifier l'horodatage.
        champs.put("heure", LocalTime.now().format(HEURE));
        relayer(JsonChat.encoder(champs), origine);
    }

    @OnClose
    public void fermeture(Session session) {
        retirer(session);
        System.out.println("[Discussion] Client déconnecté (" + SESSIONS.size() + " en ligne)");
    }

    @OnError
    public void erreur(Session session, Throwable erreur) {
        retirer(session);
        System.out.println("[Discussion] Erreur client : "
                + (erreur == null ? "inconnue" : erreur.getClass().getSimpleName()));
    }

    private static boolean autoriserMessage(Session session) {
        long[] etat = DEBITS.computeIfAbsent(session, k -> new long[]{System.currentTimeMillis(), 0});
        synchronized (etat) {
            long maintenant = System.currentTimeMillis();
            if (maintenant - etat[0] >= FENETRE_MS) {
                etat[0] = maintenant;
                etat[1] = 1;
                return true;
            }
            return ++etat[1] <= MAX_MESSAGES_PAR_FENETRE;
        }
    }

    private static void retirer(Session session) {
        if (session != null) {
            SESSIONS.remove(session);
            DEBITS.remove(session);
        }
    }

    private static void fermerSilencieusement(Session session, CloseReason.CloseCode code, String motif) {
        try {
            if (session != null && session.isOpen()) {
                session.close(new CloseReason(code, motif));
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }

    /** Envoi asynchrone à tous les autres clients : aucun socket lent ne bloque le relais. */
    private static void relayer(String json, Session origine) {
        for (Session destinataire : SESSIONS) {
            if (destinataire == null || destinataire == origine) continue;
            if (!destinataire.isOpen()) {
                retirer(destinataire);
                continue;
            }
            try {
                destinataire.getAsyncRemote().sendText(json, resultat -> {
                    if (!resultat.isOK()) retirer(destinataire);
                });
            } catch (RuntimeException e) {
                retirer(destinataire);
            }
        }
    }

    public static int nombreSessions() {
        return (int) SESSIONS.stream().filter(Session::isOpen).count();
    }
}
