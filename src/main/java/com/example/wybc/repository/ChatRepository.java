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
        register("La promo L2 GL", Category.CLASSE);
        append("La promo L2 GL", new Message("Aminata", "Quelqu’un a le sujet d’analyse numérique ?"));

        register("Aminata Koné", Category.PRIVEE);
        append("Aminata Koné", new Message("Aminata", "Merci beaucoup !"));

        register("Application mobile", Category.GROUPE);
        append("Application mobile", new Message("Mariam", "Je pousse le prototype."));

        register("Koffi Yao", Category.PRIVEE);
        append("Koffi Yao", new Message("Koffi", "Tu as le sujet de Java ?"));

        register("Salle des profs", Category.COLLEGUE);
        append("Salle des profs", new Message("Mme Traoré", "Réunion pédagogique jeudi à 10h."));

        register("M. Kouassi", Category.COLLEGUE);
        append("M. Kouassi", new Message("M. Kouassi", "On harmonise les barèmes de l'examen ?"));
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
        register(conversation, Category.GROUPE);
    }

    public void append(String conversation, Message message) {
        ensureConversation(conversation);
        chats.get(conversation).add(message);
    }
}
