package com.wybc.model;

import java.util.*;

/**
 * Données de démonstration en mémoire.
 * À terme : remplacée par les DAO (com.wybc.repository) branchés
 * sur la base PostgreSQL (script src/main/resources/db/schema-V4.sql).
 */
public final class Data {
    public record Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige) {
        public String type() { return sujet && corrige ? "Sujet + corrigé" : sujet ? "Sujet" : "Corrigé officiel"; }
    }
    public record Groupe(String nom, String type, String detail, int membres) {}

    public static final List<Sujet> SUJETS = new ArrayList<>();
    public static final List<Groupe> GROUPES = new ArrayList<>();
    public static final Map<String, List<String[]>> CHATS = new LinkedHashMap<>();

    private static void s(String t, String m, String n, int a, boolean c) { SUJETS.add(new Sujet(t, m, n, a, true, c)); }
    private static void g(String n, String t, String d, int m) { GROUPES.add(new Groupe(n, t, d, m)); }

    static {
        s("Réseaux", "Informatique", "L2", 2025, false);
        s("Analyse numérique", "Mathématiques", "L2", 2025, true);
        s("Bases de données", "Informatique", "L2", 2024, true);
        s("Électricité générale", "Physique", "L1", 2024, false);
        s("Algorithmique", "Informatique", "L2", 2023, true);
        s("Algèbre linéaire", "Mathématiques", "L1", 2024, true);
        s("Programmation Java", "Informatique", "L2", 2024, false);
        s("Probabilités", "Mathématiques", "L3", 2023, true);
        s("Génie logiciel", "Informatique", "L3", 2025, false);
        s("Mécanique", "Physique", "L1", 2023, true);
        s("Systèmes d’exploitation", "Informatique", "L2", 2022, false);
        s("Compilation", "Informatique", "L3", 2022, true);
        g("La promo L2 GL", "Classe", "L2 · Génie logiciel", 28);
        g("Révisions analyse", "Révision", "Mathématiques · L2", 12);
        g("Application mobile", "Projet", "Projet tutoré", 6);
        g("SQL sans stress", "Révision", "Bases de données", 9);
        g("Équipe Pixel", "Projet", "Hackathon IIT", 5);
        g("Les récursifs", "Révision", "Algorithmique · L2", 11);
        g("Physique L1", "Révision", "Physique", 14);
        g("Site du club", "Projet", "Projet associatif", 4);
        chat("La promo L2 GL", "Aminata", "Quelqu’un a le sujet d’analyse numérique ?");
        chat("Aminata Koné", "Aminata", "Merci beaucoup !");
        chat("Application mobile", "Mariam", "Je pousse le prototype.");
        chat("Koffi Yao", "Koffi", "Appel manqué");
    }

    public static void chat(String nom, String auteur, String texte) {
        CHATS.computeIfAbsent(nom, k -> new ArrayList<>()).add(new String[]{auteur, texte});
    }
}
