package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Message;
import com.example.wybc.model.Sujet;
import com.example.wybc.repository.ChatRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatServiceTest {
    @Test
    void filtersConversationsByRoleAndTracksHybridDeliveryStatus() {
        ChatService service = new ChatService(new ChatRepository());
        AppState state = new AppState();

        var studentConvs = service.filterConversations("", "Toutes", false);
        assertFalse(studentConvs.contains("Salle des profs"));

        var teacherColleagues = service.filterConversations("", "Collègues", true);
        assertTrue(teacherColleagues.contains("Salle des profs"));

        assertEquals(3, state.unreadFor("La promo L2 GL"));
        service.openConversation(state, "La promo L2 GL");
        assertEquals(0, state.unreadFor("La promo L2 GL"));

        state.setOnlineMode(true);
        service.sendMessage(state, "La promo L2 GL", "  Bonjour l'équipe  ");
        state.setOnlineMode(false);
        service.shareSubject(state, "La promo L2 GL", new Sujet("Java", "Informatique", "L2", 2025, true, true), "Révisez ça");

        var msgs = service.messagesFor("La promo L2 GL");
        Message onlineMsg = msgs.get(msgs.size() - 2);
        Message localSharedMsg = msgs.get(msgs.size() - 1);
        assertEquals(Message.Status.DISTRIBUE, onlineMsg.statut());
        assertEquals(Message.Status.LOCAL, localSharedMsg.statut());
        assertNotNull(localSharedMsg.pieceJointeSujet());
    }
}
