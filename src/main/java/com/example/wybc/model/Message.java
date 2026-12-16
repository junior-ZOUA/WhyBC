package com.example.wybc.model;

public record Message(
        String auteur,
        String contenu,
        String heure,
        Status statut,
        Sujet pieceJointeSujet,
        boolean systeme
) {
    public enum Status {
        ENVOI("Envoi…"),
        LOCAL("Distribué local ✓"),
        DISTRIBUE("Distribué ✓✓"),
        LU("Lu ✓✓");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public Message(String auteur, String contenu) {
        this(auteur, contenu, "14:28", Status.LU, null, false);
    }

    public boolean isMine() {
        return "Moi".equals(auteur);
    }
}
