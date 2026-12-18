package com.example.wybc.reseau;

import jakarta.websocket.ClientEndpoint;
import jakarta.websocket.CloseReason;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import org.glassfish.tyrus.client.ClientManager;

import java.net.URI;
import java.util.function.Consumer;

/** Client Jakarta WebSocket de l'application WhyBC (implémentation Tyrus). */
@ClientEndpoint
public final class ClientDiscussion {

    private volatile Session session;
    private volatile ClientManager gestionnaire;
    private volatile Consumer<MessageReseau> surMessage;
    private volatile Runnable surOuverture;
    private volatile Runnable surFermeture;

    public boolean connecter(String urlWs,
                             Consumer<MessageReseau> surMessage,
                             Runnable surOuverture,
                             Runnable surFermeture,
                             int delaiMs) {
        this.surMessage = surMessage;
        this.surOuverture = surOuverture;
        this.surFermeture = surFermeture;
        fermer();
        if (urlWs == null || urlWs.isBlank()) return false;
        try {
            URI uri = URI.create(urlWs.strip());
            if (!"ws".equalsIgnoreCase(uri.getScheme()) && !"wss".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }
            ClientManager nouveauGestionnaire = ClientManager.createClient();
            gestionnaire = nouveauGestionnaire;
            nouveauGestionnaire.getProperties().put(
                    org.glassfish.tyrus.client.ClientProperties.HANDSHAKE_TIMEOUT,
                    (long) Math.max(1_000, Math.min(delaiMs, 30_000)));
            Session ouverte = nouveauGestionnaire.connectToServer(this, uri);
            session = ouverte;
            return ouverte != null && ouverte.isOpen();
        } catch (Exception e) {
            System.out.println("[Discussion] Connexion impossible à " + urlWs
                    + " (" + e.getClass().getSimpleName() + ")");
            session = null;
            fermerGestionnaire();
            return false;
        }
    }

    /** Envoi asynchrone : l'interface JavaFX n'attend pas l'écriture réseau. */
    public void envoyer(MessageReseau message) {
        Session active = session;
        if (active == null || !active.isOpen() || message == null || !message.estValide()) return;
        try {
            active.getAsyncRemote().sendText(JsonChat.encoder(message), resultat -> {
                if (!resultat.isOK()) {
                    Throwable erreur = resultat.getException();
                    System.out.println("[Discussion] Envoi impossible : "
                            + (erreur == null ? "échec réseau" : erreur.getClass().getSimpleName()));
                }
            });
        } catch (RuntimeException e) {
            System.out.println("[Discussion] Envoi impossible : " + e.getClass().getSimpleName());
        }
    }

    public void fermer() {
        Session active = session;
        session = null;
        if (active != null && active.isOpen()) {
            try {
                active.close(new CloseReason(CloseReason.CloseCodes.NORMAL_CLOSURE, "Déconnexion WhyBC"));
            } catch (Exception ignored) {
                // La fermeture est best-effort : la session a pu tomber entre-temps.
            }
        }
        fermerGestionnaire();
    }

    private void fermerGestionnaire() {
        ClientManager actif = gestionnaire;
        gestionnaire = null;
        if (actif != null) {
            try {
                actif.shutdown();
            } catch (RuntimeException ignored) {
                // La fermeture du conteneur Tyrus est best-effort.
            }
        }
    }

    public boolean estConnecte() {
        Session active = session;
        return active != null && active.isOpen();
    }

    @OnOpen
    public void ouverture(Session ouverte) {
        ouverte.setMaxTextMessageBufferSize(JsonChat.TAILLE_MAX_JSON);
        session = ouverte;
        System.out.println("[Discussion] Session ouverte (" + ouverte.getRequestURI() + ")");
        Runnable callback = surOuverture;
        if (callback != null) callback.run();
    }

    @OnMessage
    public void message(String json) {
        MessageReseau message = MessageReseau.depuis(JsonChat.decoder(json));
        Consumer<MessageReseau> callback = surMessage;
        if (message != null && message.estValide() && callback != null) callback.accept(message);
    }

    @OnClose
    public void fermeture(Session fermee, CloseReason raison) {
        if (session == fermee) session = null;
        String motif = raison == null ? "connexion fermée" : raison.getReasonPhrase();
        System.out.println("[Discussion] Session fermée : " + motif);
        fermerGestionnaire();
        Runnable callback = surFermeture;
        if (callback != null) callback.run();
    }

    @OnError
    public void erreur(Session sessionEnErreur, Throwable erreur) {
        if (sessionEnErreur != null && session == sessionEnErreur) session = null;
        System.out.println("[Discussion] Erreur de session : "
                + (erreur == null ? "inconnue" : erreur.getClass().getSimpleName()));
        fermerGestionnaire();
        Runnable callback = surFermeture;
        if (callback != null) callback.run();
    }
}
