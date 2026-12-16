package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Message;
import com.example.wybc.model.Sujet;
import com.example.wybc.repository.ChatRepository;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class ChatService {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private final ChatRepository repository;

    public ChatService(ChatRepository repository) {
        this.repository = repository;
    }

    public List<String> filterConversations(String query) {
        return filterConversations(query, "Toutes", false);
    }

    public List<String> filterConversations(String query, String categoryFilter, boolean prof) {
        String q = query == null ? "" : query.toLowerCase().trim();
        return repository.conversationNames().stream()
                .filter(n -> {
                    var cat = repository.categoryOf(n);
                    if (!prof && cat == ChatRepository.Category.COLLEGUE) return false;
                    if (categoryFilter == null || categoryFilter.equals("Toutes")) return true;
                    return switch (categoryFilter) {
                        case "Groupes", "Classes" ->
                                cat == ChatRepository.Category.CLASSE || cat == ChatRepository.Category.GROUPE;
                        case "Privées", "Étudiants" -> cat == ChatRepository.Category.PRIVEE;
                        case "Collègues" -> cat == ChatRepository.Category.COLLEGUE;
                        default -> true;
                    };
                })
                .filter(n -> q.isEmpty() || n.toLowerCase().contains(q))
                .toList();
    }

    public String categoryLabel(String conversation) {
        return repository.categoryOf(conversation).label();
    }

    public void openConversation(AppState state, String conversation) {
        repository.ensureConversation(conversation);
        state.markRead(conversation);
    }

    public void startConversation(String name, ChatRepository.Category category) {
        repository.register(name, category);
    }

    public void addSystemMessage(String conversation, String text) {
        repository.append(conversation, new Message("Système", text, now(), Message.Status.DISTRIBUE, null, true));
    }

    public List<Message> messagesFor(String conversation) {
        repository.ensureConversation(conversation);
        return repository.messagesFor(conversation);
    }

    public Message lastMessageOrNull(String conversation) {
        var msgs = repository.messagesFor(conversation);
        return msgs.isEmpty() ? null : msgs.get(msgs.size() - 1);
    }

    public void sendMessage(String conversation, String text) {
        sendMessage(true, conversation, text);
    }

    public void sendMessage(AppState state, String conversation, String text) {
        sendMessage(state.isOnlineMode(), conversation, text);
    }

    private void sendMessage(boolean online, String conversation, String text) {
        if (text == null || text.isBlank()) return;
        var status = online ? Message.Status.DISTRIBUE : Message.Status.LOCAL;
        repository.append(conversation, new Message("Moi", text.strip(), now(), status, null, false));
    }

    public void attachFile(String conversation, String fileName) {
        attachFile(true, conversation, fileName);
    }

    public void attachFile(AppState state, String conversation, String fileName) {
        attachFile(state.isOnlineMode(), conversation, fileName);
    }

    private void attachFile(boolean online, String conversation, String fileName) {
        if (fileName == null || fileName.isBlank()) return;
        var status = online ? Message.Status.DISTRIBUE : Message.Status.LOCAL;
        repository.append(conversation, new Message("Moi", "Fichier : " + fileName.strip(), now(), status, null, false));
    }

    public void shareSubject(AppState state, String conversation, Sujet sujet, String note) {
        if (sujet == null) return;
        var status = state.isOnlineMode() ? Message.Status.DISTRIBUE : Message.Status.LOCAL;
        String text = (note == null || note.isBlank())
                ? "Partage du sujet : " + sujet.titre()
                : note.strip();
        repository.append(conversation, new Message("Moi", text, now(), status, sujet, false));
    }

    private static String now() {
        return LocalTime.now().format(TIME_FMT);
    }
}
