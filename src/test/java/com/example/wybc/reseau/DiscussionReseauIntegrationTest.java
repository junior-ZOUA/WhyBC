package com.example.wybc.reseau;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Test de bout en bout du relais Jakarta WebSocket entre deux clients. */
class DiscussionReseauIntegrationTest {

    private final ConcurrentLinkedQueue<MessageReseau> recusA = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<MessageReseau> recusB = new ConcurrentLinkedQueue<>();
    private ClientDiscussion clientA;
    private ClientDiscussion clientB;

    @AfterEach
    void arreter() {
        if (clientA != null) clientA.fermer();
        if (clientB != null) clientB.fermer();
        ServeurDiscussion.arreter();
    }

    private int portLibre() throws Exception {
        try (var socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void deuxClientsSeRelaientLesMessages() throws Exception {
        int port = portLibre();
        assertTrue(ServeurDiscussion.demarrer(port));
        assertTrue(ServeurDiscussion.estDemarre());
        assertEquals(port, ServeurDiscussion.portEcoute());

        clientA = new ClientDiscussion();
        assertTrue(clientA.connecter("ws://127.0.0.1:" + port + "/ws", recusA::add, null, null, 5_000));
        clientB = new ClientDiscussion();
        assertTrue(clientB.connecter("ws://127.0.0.1:" + port + "/ws", recusB::add, null, null, 5_000));

        attendre(() -> clientA.estConnecte() && clientB.estConnecte());

        clientA.envoyer(MessageReseau.message(
                "La promo L2 Computer Science", "Nora Benali", "IIT-0454", "etudiant",
                "Quelqu'un a le sujet d'analyse ?", "", "instance-A"));

        MessageReseau recu = attendreMessage(recusB, "message");
        assertNotNull(recu, "le client B doit recevoir le message envoyé par A");
        assertEquals("La promo L2 Computer Science", recu.conversation());
        assertEquals("Nora Benali", recu.auteur());
        assertEquals("IIT-0454", recu.matricule());
        assertEquals("Quelqu'un a le sujet d'analyse ?", recu.contenu());
        assertFalse(recu.heure().isBlank(), "l'heure est complétée par le serveur");
        assertEquals("instance-A", recu.idClient());
        assertNull(attendreMessage(recusA, "message", 200), "l'expéditeur ne doit pas recevoir son propre écho");

        clientB.envoyer(MessageReseau.systeme("Révisions Algorithmique", "Koffi Yao a rejoint", "instance-B"));
        MessageReseau recuSysteme = attendreMessage(recusA, "systeme");
        assertNotNull(recuSysteme, "le message système doit être relayé à l'autre client");
        assertEquals("Koffi Yao a rejoint", recuSysteme.contenu());
        assertNull(attendreMessage(recusB, "systeme", 200), "le client émetteur ne doit pas recevoir son propre écho");

        assertTrue(ServeurDiscussion.demarrer(port), "le serveur déjà actif sur le même port reste en service");
    }

    @Test
    void serveurSurPortOccupeEchoueProprement() throws Exception {
        int pris = portLibre();
        try (var bloque = new java.net.ServerSocket(pris)) {
            assertFalse(ServeurDiscussion.demarrer(pris));
            assertFalse(ServeurDiscussion.estDemarre());
        }
    }

    @Test
    void portInvalideEstRefuse() {
        assertFalse(ServeurDiscussion.demarrer(80));
        assertFalse(ServeurDiscussion.estDemarre());
    }

    @Test
    void messageSansServeurNechouePas() {
        ClientDiscussion client = new ClientDiscussion();
        assertDoesNotThrow(() -> client.envoyer(MessageReseau.message("Salon", "A", "", "",
                "texte", "", "instance-A")));
        assertFalse(client.estConnecte());
        client.fermer();
    }

    private static MessageReseau attendreMessage(ConcurrentLinkedQueue<MessageReseau> file, String type) throws Exception {
        return attendreMessage(file, type, 5_000);
    }

    private static MessageReseau attendreMessage(ConcurrentLinkedQueue<MessageReseau> file, String type, long delaiMs) throws Exception {
        long limite = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delaiMs);
        while (System.nanoTime() < limite) {
            MessageReseau message = file.poll();
            if (message != null && type.equals(message.type())) return message;
            Thread.sleep(20);
        }
        return null;
    }

    private static void attendre(java.util.function.BooleanSupplier condition) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < limite && !condition.getAsBoolean()) Thread.sleep(20);
        assertTrue(condition.getAsBoolean(), "les clients doivent être connectés");
    }
}
