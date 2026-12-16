package com.example.wybc.controller;

public interface Navigator {
    void go(String route);
    void openDiscussion(String groupOrContact);
    void toggleSidebar();
    void toggleOnlineMode();
    void setDarkMode(boolean dark);
    void logout();
}
