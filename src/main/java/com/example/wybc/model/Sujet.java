package com.example.wybc.model;

public record Sujet(
        String titre,
        String matiere,
        String niveau,
        int annee,
        boolean sujet,
        boolean corrige,
        String fichierSujet,
        String fichierCorrige,
        String consigne,
        String auteur,
        String apercu,
        int telechargements,
        boolean telecharge
) {
    public Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige) {
        this(titre, matiere, niveau, annee, sujet, corrige, "", "", "",
                "", "", 0, false);
    }

    public Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige,
                 String fichierSujet, String fichierCorrige, String consigne) {
        this(titre, matiere, niveau, annee, sujet, corrige, fichierSujet, fichierCorrige, consigne,
                "", "", 0, false);
    }

    public Sujet withDownloaded(boolean value) {
        int nextCount = !telecharge && value ? telechargements + 1 : telechargements;
        return new Sujet(titre, matiere, niveau, annee, sujet, corrige, fichierSujet, fichierCorrige,
                consigne, auteur, apercu, nextCount, value);
    }

    public String type() {
        return sujet && corrige ? "Sujet + corrigé" : sujet ? "Sujet" : "Corrigé officiel";
    }
}
