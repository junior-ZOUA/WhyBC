package com.example.wybc.config;

import com.example.wybc.model.AppState;
import com.example.wybc.repository.ChatRepository;
import com.example.wybc.repository.GroupeRepository;
import com.example.wybc.repository.SujetRepository;
import com.example.wybc.service.*;

public final class AppContext {
    private final AppState state = new AppState();
    private final SujetRepository sujetRepository = new SujetRepository();
    private final GroupeRepository groupeRepository = new GroupeRepository();
    private final ChatRepository chatRepository = new ChatRepository();

    private final AuthService authService = new AuthService();
    private final SujetService sujetService = new SujetService(sujetRepository);
    private final GroupeService groupeService = new GroupeService(groupeRepository);
    private final ChatService chatService = new ChatService(chatRepository);
    private final AiAssistantService aiService = new AiAssistantService();

    public AppState state() {
        return state;
    }

    public AuthService auth() {
        return authService;
    }

    public SujetService sujets() {
        return sujetService;
    }

    public GroupeService groupes() {
        return groupeService;
    }

    public ChatService chats() {
        return chatService;
    }

    public AiAssistantService ai() {
        return aiService;
    }
}
