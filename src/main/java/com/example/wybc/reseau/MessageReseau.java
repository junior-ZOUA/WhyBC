package com.example.wybc.reseau;

import java.util.Map;
import java.util.Set;

/** Enveloppe échangée sur le WebSocket « /ws » du serveur de discussion. */
public record MessageReseau(
        String type,
        String conversation,
        String auteur,
        String matricule,
        String role,
        String contenu,
        String heure,
        String idClient
) {
    private static final Set<String> TYPES_AUTORISES = Set.of("message", "systeme");

    public static MessageReseau message(String conversation, String auteur, String matricule,
                                        String role, String contenu, String heure, String idClient) {
        return new MessageReseau("message", nz(conversation), nz(auteur), nz(matricule), nz(role),
                nz(contenu), nz(heure), nz(idClient));
    }

    public static MessageReseau systeme(String conversation, String texte, String idClient) {
        return new MessageReseau("systeme", nz(conversation), "Système", "", "",
                nz(texte), "", nz(idClient));
    }

    public static MessageReseau depuis(Map<String, String> champs) {
        if (champs == null || champs.get("type") == null) return null;
        return new MessageReseau(
                champs.getOrDefault("type", ""),
                champs.getOrDefault("conversation", ""),
                champs.getOrDefault("auteur", ""),
                champs.getOrDefault("matricule", ""),
                champs.getOrDefault("role", ""),
                champs.getOrDefault("contenu", ""),
                champs.getOrDefault("heure", ""),
                champs.getOrDefault("idClient", ""));
    }

    /** Validation du protocole avant tout relais réseau. */
    public boolean estValide() {
        return TYPES_AUTORISES.contains(type)
                && champSansControle(conversation, 120)
                && champSansControle(auteur, 100)
                && champSansControle(matricule, 24)
                && champSansControle(role, 24)
                && longueur(contenu, 4_000)
                && champSansControle(heure, 16)
                && champSansControle(idClient, 80)
                && !conversation.isBlank()
                && !contenu.isBlank()
                && !idClient.isBlank();
    }

    private static boolean champSansControle(String valeur, int maximum) {
        if (!longueur(valeur, maximum)) return false;
        for (int i = 0; i < valeur.length(); i++) {
            if (Character.isISOControl(valeur.charAt(i))) return false;
        }
        return true;
    }

    private static boolean longueur(String valeur, int maximum) {
        return valeur != null && valeur.length() <= maximum;
    }

    private static String nz(String valeur) {
        return valeur == null ? "" : valeur;
    }
}
