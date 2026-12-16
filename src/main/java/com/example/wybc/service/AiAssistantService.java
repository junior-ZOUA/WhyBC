package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Sujet;

public final class AiAssistantService {
    public String reply(AppState state, Sujet sujet, String question) {
        if (!state.isOnlineMode()) {
            return "Mode local actif : l'Assistant IA nécessite une connexion Internet pour générer des explications détaillées. Tu peux toujours consulter l'aperçu du sujet et son corrigé officiel hors ligne.";
        }
        String q = question == null ? "" : question.toLowerCase();
        if (q.contains("indice")) {
            return "Indice pour « " + sujet.titre() + " » (" + sujet.matiere() + ") :\n"
                    + "Commence par identifier les données d'entrée et les hypothèses de l'énoncé, puis vérifie les formules clés du chapitre avant de rédiger chaque étape.";
        }
        if (q.contains("exemple")) {
            return "Exemple guidé sur « " + sujet.titre() + " » :\n"
                    + "1. Pose clairement les variables ou entités.\n"
                    + "2. Applique la méthode étape par étape sur un cas simple.\n"
                    + "3. Vérifie la cohérence du résultat final avec les unités / types attendus.";
        }
        return "Explication pas à pas sur « " + sujet.titre() + " » (" + sujet.niveau() + ") :\n"
                + "• Étape 1 : Découpe le problème en sous-questions (voir l'aperçu : " + sujet.matiere() + ").\n"
                + "• Étape 2 : Justifie chaque transition ou choix d'algorithme.\n"
                + (sujet.corrige()
                ? "• Astuce : Ce sujet dispose d'un corrigé officiel pour vérifier ta démarche !"
                : "• Astuce : Compare ta réponse avec tes camarades dans la discussion du groupe.");
    }
}
