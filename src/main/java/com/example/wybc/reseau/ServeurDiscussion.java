package com.example.wybc.reseau;

import org.glassfish.tyrus.server.Server;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

/**
 * Serveur de discussion WhyBC (Jakarta WebSocket « /ws », implémentation Tyrus).
 *
 * Deux usages :
 * <ul>
 *   <li><b>Intégré</b> : démarré automatiquement par l'application à la
 *       connexion ({@code chat.serveur.auto=true}). Si le port est déjà pris
 *       (autre poste du même Wi-Fi ou autre instance), l'application se
 *       contente d'être cliente du serveur existant.</li>
 *   <li><b>Autonome</b> (poste dédié du campus) :
 *       {@code java -p "modules" -m com.example.wybc/com.example.wybc.reseau.ServeurDiscussion [port]}</li>
 * </ul>
 */
public final class ServeurDiscussion {

    public static final int PORT_PAR_DEFAUT = 8025;
    public static final String CHEMIN_PAR_DEFAUT = "/ws";

    private static volatile Server serveur;
    private static volatile int portEcoute = -1;

    private ServeurDiscussion() {}

    /**
     * Démarre le serveur WebSocket en boucle locale (127.0.0.1).
     * @return true si le serveur écoute, false si le port est occupé ou indisponible.
     */
    public static synchronized boolean demarrer(int port) {
        return demarrer("127.0.0.1", port);
    }

    /**
     * Démarre le serveur WebSocket sur l'interface indiquée ({@code 127.0.0.1} ou {@code 0.0.0.0}).
     * @return true si le serveur écoute, false si le port est occupé ou indisponible.
     */
    public static synchronized boolean demarrer(String hoteEcoute, int port) {
        if (port < 1024 || port > 65535) {
            System.out.println("[Discussion] Port invalide : " + port + " (plage autorisée : 1024–65535).");
            return false;
        }
        String bind = "0.0.0.0".equals(hoteEcoute) ? "0.0.0.0" : "127.0.0.1";
        if (estDemarre()) return portEcoute == port;
        try {
            Server s = new Server(bind, port, "/", Map.of(),
                    Set.of(ServeurChatEndpoint.class));
            s.start();
            serveur = s;
            portEcoute = port;
            System.out.println("[Discussion] Serveur Jakarta WebSocket prêt : ws://" + bind + ":" + port + CHEMIN_PAR_DEFAUT);
            return true;
        } catch (Exception e) {
            // Port déjà occupé (un autre poste ou une autre instance héberge)
            // ou interface indisponible : l'application restera cliente.
            System.out.println("[Discussion] Serveur intégré non démarré sur le port " + port
                    + " (" + e.getClass().getSimpleName() + ") — connexion au serveur existant.");
            serveur = null;
            portEcoute = -1;
            return false;
        }
    }

    /** Arrête le serveur (fin de l'application). N'affecte pas les autres postes. */
    public static synchronized void arreter() {
        Server s = serveur;
        if (s != null) {
            try {
                s.stop();
            } catch (Exception ignored) {
                // arrêt best-effort
            }
            serveur = null;
            portEcoute = -1;
            System.out.println("[Discussion] Serveur intégré arrêté.");
        }
    }

    public static boolean estDemarre() {
        return serveur != null;
    }

    /** Port écouté, ou -1 si le serveur intégré n'est pas démarré ici. */
    public static int portEcoute() {
        return portEcoute;
    }

    /** Nombre de clients connectés au serveur intégré (0 s'il n'héberge pas). */
    public static int nombreClients() {
        return ServeurChatEndpoint.nombreSessions();
    }

    /** Point d'entrée du serveur autonome (Ctrl+C pour arrêter). */
    public static void main(String[] args) throws InterruptedException {
        int port = PORT_PAR_DEFAUT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0].strip());
            } catch (NumberFormatException ignored) {
                System.out.println("Port invalide « " + args[0] + " », port " + PORT_PAR_DEFAUT + " utilisé.");
            }
        }
        if (!demarrer("0.0.0.0", port)) {
            System.err.println("Impossible d'écouter le port " + port + " : déjà utilisé ?");
            System.exit(1);
        }
        System.out.println("Serveur de discussion WhyBC en service (Ctrl+C pour arrêter).");
        new CountDownLatch(1).await();
    }
}
