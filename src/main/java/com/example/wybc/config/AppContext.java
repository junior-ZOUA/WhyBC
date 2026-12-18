package com.example.wybc.config;

import com.example.wybc.db.Database;
import com.example.wybc.model.AppState;
import com.example.wybc.service.AuthService;
import com.example.wybc.service.ChatService;
import com.example.wybc.service.GroupeService;
import com.example.wybc.service.SujetService;

public final class AppContext {
    private final AppState state = new AppState();
    private final Database database = Database.depuisConfiguration();
    private final AuthService authService = new AuthService(database);
    private final SujetService sujetService = new SujetService(database, state);
    private final GroupeService groupeService = new GroupeService(database, state);
    private final ChatService chatService = new ChatService(database, state);

    public AppState state() { return state; }
    public Database database() { return database; }
    public AuthService auth() { return authService; }
    public SujetService sujets() { return sujetService; }
    public GroupeService groupes() { return groupeService; }
    public ChatService chats() { return chatService; }

    public void rechargerBase() {
        database.rechargerConfiguration();
    }

    public void fermerSession() {
        chatService.arreter();
        authService.logout(state);
    }

    public void fermer() {
        fermerSession();
        database.close();
    }
}
