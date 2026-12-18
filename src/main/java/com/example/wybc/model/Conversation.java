package com.example.wybc.model;

import java.util.UUID;

public record Conversation(UUID id, String nom, String type, int nonLus, String apercu, String heure) {
    public boolean privee() { return "prive".equals(type); }

    public String libelle() {
        return switch (type) {
            case "prive" -> "Privée";
            case "classe" -> "Classe";
            default -> "Groupe";
        };
    }
}
