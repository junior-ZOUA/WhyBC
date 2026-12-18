package com.example.wybc.model;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AppState {
    // L'état est lu par le thread JavaFX et par les callbacks réseau WebSocket.
    private volatile boolean prof;
    private volatile boolean onlineMode = true;
    private volatile boolean darkMode;
    private volatile double sidebarDividerPosition = 0.21;
    private volatile double sidebarWidth = 242.0;
    private volatile boolean sidebarCollapsed;
    private volatile String teacherBanner = "";
    private volatile String activeRoute = "Accueil";
    private final Map<String, Integer> unread = new ConcurrentHashMap<>();
    private volatile String nom = "";
    private volatile String niveau = "";
    private volatile String matricule = "";
    private volatile java.util.UUID userId;
    /** Identifiant unique de cette instance (anti-doublon des échos WebSocket). */
    private final String idClient = java.util.UUID.randomUUID().toString();

    /** Profil renvoyé par le backend après connexion. */
    public void setUser(String nom, String niveau) {
        this.nom = nom == null ? "" : nom.strip();
        this.niveau = niveau == null ? "" : niveau.strip();
    }

    public String matricule() {
        return matricule;
    }

    public void setMatricule(String matricule) {
        this.matricule = matricule == null ? "" : matricule.strip().toUpperCase(Locale.ROOT);
    }

    public java.util.UUID userId() {
        return userId;
    }

    public void setUserId(java.util.UUID userId) {
        this.userId = userId;
    }

    public void setUnread(Map<String, Integer> valeurs) {
        unread.clear();
        unread.putAll(valeurs);
    }

    public String idClient() {
        return idClient;
    }

    /** Incrémente le compteur de messages non lus d'une conversation. */
    public void marquerNonLu(String conversation) {
        if (conversation != null && !conversation.isBlank()) {
            unread.merge(conversation, 1, Integer::sum);
        }
    }

    public boolean isProf() {
        return prof;
    }

    public void setProf(boolean prof) {
        this.prof = prof;
    }

    public boolean isOnlineMode() {
        return onlineMode;
    }

    public void setOnlineMode(boolean onlineMode) {
        this.onlineMode = onlineMode;
    }

    public void toggleOnlineMode() {
        this.onlineMode = !this.onlineMode;
    }

    public boolean isDarkMode() {
        return darkMode;
    }

    public void setDarkMode(boolean darkMode) {
        this.darkMode = darkMode;
    }

    public void toggleDarkMode() {
        this.darkMode = !this.darkMode;
    }

    public double sidebarDividerPosition() {
        return sidebarDividerPosition;
    }

    public void setSidebarDividerPosition(double pos) {
        if (pos >= 0.14 && pos <= 0.36) {
            this.sidebarDividerPosition = pos;
        }
    }

    public double sidebarWidth() {
        return sidebarWidth;
    }

    public void setSidebarWidth(double width) {
        if (Double.isFinite(width) && width >= 185.0 && width <= 360.0) {
            this.sidebarWidth = width;
        }
    }

    public boolean isSidebarCollapsed() {
        return sidebarCollapsed;
    }

    public void setSidebarCollapsed(boolean sidebarCollapsed) {
        this.sidebarCollapsed = sidebarCollapsed;
    }

    public String teacherBanner() {
        return teacherBanner;
    }

    public void setTeacherBanner(String teacherBanner) {
        this.teacherBanner = teacherBanner;
    }

    public String activeRoute() {
        return activeRoute;
    }

    public void setActiveRoute(String activeRoute) {
        this.activeRoute = activeRoute;
    }

    public int unreadFor(String name) {
        return unread.getOrDefault(name, 0);
    }

    public int totalUnread() {
        return unread.values().stream().mapToInt(Integer::intValue).sum();
    }

    public void markRead(String name) {
        unread.remove(name);
    }

    public String niveau() {
        return niveau;
    }

    public String userName() {
        if (!nom.isEmpty()) return nom;
        return prof ? "Enseignant" : "Étudiant";
    }

    public String userRole() {
        String role = prof ? "Enseignant" : "Étudiant";
        return niveau.isEmpty() ? role : role + " · " + niveau;
    }

    public String userInitials() {
        String n = userName();
        int fin = n.offsetByCodePoints(0, Math.min(2, n.codePointCount(0, n.length())));
        return n.substring(0, fin).toUpperCase(Locale.ROOT);
    }

    /** Réinitialise les données propres à une session, sans toucher aux préférences locales. */
    public void resetSession() {
        teacherBanner = "";
        activeRoute = "Accueil";
        unread.clear();
        matricule = "";
        userId = null;
        nom = "";
        niveau = "";
        prof = false;
    }
}
