package com.example.wybc.model;

import java.util.HashMap;
import java.util.Map;

public final class AppState {
    private boolean prof;
    private boolean onlineMode = true;
    private boolean darkMode;
    private double sidebarDividerPosition = 0.21;
    private boolean sidebarCollapsed;
    private String teacherBanner = "";
    private String activeRoute = "Accueil";
    private final Map<String, Integer> unread = new HashMap<>(Map.of(
            "La promo L2 GL", 3,
            "Koffi Yao", 1
    ));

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

    public String userName() {
        return prof ? "Mme Traoré" : "Jordan";
    }

    public String userRole() {
        return prof ? "Enseignante" : "Étudiant · L2";
    }

    public String userInitials() {
        return prof ? "MT" : "JD";
    }

    public void resetSession() {
        teacherBanner = "";
        activeRoute = "Accueil";
    }
}
