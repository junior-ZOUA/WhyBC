package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Sujet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiAssistantServiceTest {
    @Test
    void respondsDifferentlyInOnlineVsLocalMode() {
        AiAssistantService ai = new AiAssistantService();
        AppState state = new AppState();
        Sujet sujet = new Sujet("Réseaux", "Informatique", "L2", 2025, true, false);

        state.setOnlineMode(true);
        String onlineReply = ai.reply(state, sujet, "Donne-moi un indice");
        assertTrue(onlineReply.contains("Indice"));

        state.setOnlineMode(false);
        String offlineReply = ai.reply(state, sujet, "Donne-moi un indice");
        assertTrue(offlineReply.contains("Mode local actif"));
    }
}
