package com.example.wybc.model;

import java.util.UUID;

/** Personne ou classe sélectionnable dans une liste. */
public record Contact(UUID id, String nom) {
    @Override public String toString() { return nom; }
}
