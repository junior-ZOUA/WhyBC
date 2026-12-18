package com.example.wybc.model;

import java.util.UUID;

/** Compte activé dans l'application (affiché dans l'annuaire des utilisateurs). */
public record UtilisateurInscrit(UUID id, String nom, String role, String email, boolean moi) {
    public String libelleRole() {
        return switch (role) {
            case "enseignant" -> "Enseignant";
            case "admin" -> "Admin";
            default -> "Étudiant";
        };
    }
}
