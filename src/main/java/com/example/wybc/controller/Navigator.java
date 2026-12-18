package com.example.wybc.controller;

public interface Navigator {
    void go(String route);
    void openDiscussion(java.util.UUID conversation);
    void toggleSidebar();
    void toggleOnlineMode();
    void setDarkMode(boolean dark);
    void logout();
}
