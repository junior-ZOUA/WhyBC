package com.example.wybc.repository;

import com.example.wybc.model.Message;

import java.util.*;

public final class ChatRepository {
    public enum Category {
        CLASSE("Classe"),
        GROUPE("Groupe"),
        PRIVEE("Privée"),
        COLLEGUE("Collègue");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final Map<String, List<Message>> chats = new LinkedHashMap<>();
    private final Map<String, Category> categories = new LinkedHashMap<>();

    public ChatRepository() {
        // Vide : à alimenter par le backend (register / append).
    }

    public void register(String conversation, Category category) {
        chats.computeIfAbsent(conversation, k -> new ArrayList<>());
        categories.putIfAbsent(conversation, category);
    }

    public Set<String> conversationNames() {
        return Collections.unmodifiableSet(chats.keySet());
    }

    public Category categoryOf(String conversation) {
        return categories.getOrDefault(conversation, Category.GROUPE);
    }

    public List<Message> messagesFor(String conversation) {
        return Collections.unmodifiableList(chats.getOrDefault(conversation, List.of()));
    }

    public void ensureConversation(String conversation) {
        if (conversation == null || conversation.isBlank()) return;
        register(conversation, Category.GROUPE);
    }

    public void append(String conversation, Message message) {
        ensureConversation(conversation);
        chats.get(conversation).add(message);
    }
}
