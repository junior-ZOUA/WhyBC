package com.example.wybc.repository;

import com.example.wybc.model.Sujet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SujetRepository {
    private final List<Sujet> sujets = new ArrayList<>();

    public SujetRepository() {
        sujets.add(new Sujet("Réseaux", "Informatique", "L2", 2025, true, false,
                "Examen_Reseaux_2025.pdf", "", "Durée : 2h · Documents non autorisés", "M. Kouassi",
                "• Exercice 1 (6 pts) : Modèle OSI, encapsulation et adressage IPv4/CIDR.\n"
                        + "• Exercice 2 (7 pts) : Découpage en sous-réseaux pour 4 départements.\n"
                        + "• Exercice 3 (7 pts) : Analyse de trames ARP et routage statique.",
                128, false));
        sujets.add(new Sujet("Analyse numérique", "Mathématiques", "L2", 2025, true, true,
                "Analyse_Numerique_2025.pdf", "Corrige_Analyse_2025.pdf", "Calculatrice scientifique autorisée", "Mme Traoré",
                "• Exercice 1 (6 pts) : Méthode de Newton-Raphson et convergence quadratique.\n"
                        + "• Exercice 2 (7 pts) : Interpolation polynomiale de Lagrange.\n"
                        + "• Exercice 3 (7 pts) : Intégration numérique (Trapèzes et Simpson).",
                96, true));
        sujets.add(new Sujet("Bases de données", "Informatique", "L2", 2024, true, true,
                "SGBD_2024.pdf", "Corrige_SGBD_2024.pdf", "Durée : 2h · SQL standard", "M. Diallo",
                "• Exercice 1 (6 pts) : Modélisation MCD/MLD d'une bibliothèque universitaire.\n"
                        + "• Exercice 2 (8 pts) : Requêtes SQL avancées (JOIN, GROUP BY, HAVING).\n"
                        + "• Exercice 3 (6 pts) : Normalisation jusqu'à la 3FN.",
                84, false));
        sujets.add(new Sujet("Électricité générale", "Physique", "L1", 2024, true, false,
                "", "", "", "Dr. Konan",
                "• Exercice 1 (7 pts) : Lois de Kirchhoff sur circuit mixte.\n"
                        + "• Exercice 2 (7 pts) : Théorème de Thévenin et Norton.\n"
                        + "• Exercice 3 (6 pts) : Régime sinusoïdal et impédance complexe.",
                53, false));
        sujets.add(new Sujet("Algorithmique", "Informatique", "L2", 2023, true, true,
                "Algo_2023.pdf", "Corrige_Algo_2023.pdf", "Durée : 2h", "M. Kouassi",
                "• Exercice 1 (6 pts) : Complexité asymptotique et récurrence.\n"
                        + "• Exercice 2 (7 pts) : Arbres binaires de recherche et parcours.\n"
                        + "• Exercice 3 (7 pts) : Tri fusion et programmation dynamique.",
                112, true));
        seed("Algèbre linéaire", "Mathématiques", "L1", 2024, true);
        seed("Programmation Java", "Informatique", "L2", 2024, false);
        seed("Probabilités", "Mathématiques", "L3", 2023, true);
        seed("Génie logiciel", "Informatique", "L3", 2025, false);
        seed("Mécanique", "Physique", "L1", 2023, true);
        seed("Systèmes d’exploitation", "Informatique", "L2", 2022, false);
        seed("Compilation", "Informatique", "L3", 2022, true);
    }

    private void seed(String titre, String matiere, String niveau, int annee, boolean corrige) {
        sujets.add(new Sujet(titre, matiere, niveau, annee, true, corrige));
    }

    public List<Sujet> findAll() {
        return Collections.unmodifiableList(sujets);
    }

    public void addFirst(Sujet sujet) {
        sujets.add(0, sujet);
    }

    public boolean replace(Sujet oldSujet, Sujet updatedSujet) {
        int index = sujets.indexOf(oldSujet);
        if (index < 0) return false;
        sujets.set(index, updatedSujet);
        return true;
    }
}
