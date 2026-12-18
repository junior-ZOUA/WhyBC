package com.example.wybc.db;

/** Erreur d'accès aux données, avec un message affichable à l'utilisateur. */
public final class DonneesException extends RuntimeException {
    public DonneesException(String message, Throwable cause) { super(message, cause); }
    public DonneesException(String message) { super(message); }
}
