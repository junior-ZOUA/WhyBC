package com.example.wybc.model;

public record Sujet(
        String id,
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
    public Sujet {
        id = id == null ? "" : id;
        titre = titre == null ? "" : titre.strip();
        matiere = matiere == null ? "" : matiere.strip();
        niveau = niveau == null ? "" : niveau.strip();
        fichierSujet = fichierSujet == null ? "" : fichierSujet.strip();
        fichierCorrige = fichierCorrige == null ? "" : fichierCorrige.strip();
        consigne = consigne == null ? "" : consigne.strip();
        auteur = auteur == null ? "" : auteur.strip();
        apercu = apercu == null ? "" : apercu;
        telechargements = Math.max(0, telechargements);
    }

    public Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige,
                 String fichierSujet, String fichierCorrige, String consigne, String auteur, String apercu,
                 int telechargements, boolean telecharge) {
        this("", titre, matiere, niveau, annee, sujet, corrige, fichierSujet, fichierCorrige,
                consigne, auteur, apercu, telechargements, telecharge);
    }

    public Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige) {
        this(titre, matiere, niveau, annee, sujet, corrige, "", "", "",
                "", "", 0, false);
    }

    public Sujet(String titre, String matiere, String niveau, int annee, boolean sujet, boolean corrige,
                 String fichierSujet, String fichierCorrige, String consigne) {
        this(titre, matiere, niveau, annee, sujet, corrige, fichierSujet, fichierCorrige, consigne,
                "", "", 0, false);
    }

    public String type() {
        if (sujet && corrige) return "Sujet + corrigé";
        if (sujet) return "Sujet";
        if (corrige) return "Corrigé officiel";
        return "Document";
    }
}
