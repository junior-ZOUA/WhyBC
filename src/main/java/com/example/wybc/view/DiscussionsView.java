package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.Message;
import com.example.wybc.repository.ChatRepository;
import com.example.wybc.util.Formatters;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.List;

public final class DiscussionsView {
    private DiscussionsView() {}

    public static Node build(Window owner, AppContext context, String current, Navigator nav, Runnable refreshSidebar) {
        var state = context.state();
        context.chats().openConversation(state, current);
        refreshSidebar.run();

        TextField convSearch = new TextField();
        convSearch.setPromptText("Rechercher une discussion…");
        convSearch.getStyleClass().add("bare-input");
        HBox searchWrap = row(8, ikon(Feather.SEARCH, 13, "ikon-muted"), grow(convSearch));
        searchWrap.getStyleClass().add("input-shell");
        bindFocus(searchWrap, convSearch);

        String[] activeCat = {"Toutes"};
        List<Button> catButtons = new ArrayList<>();
        HBox catFilters = row(5);
        List<String> cats = state.isProf()
                ? List.of("Toutes", "Collègues", "Classes", "Étudiants")
                : List.of("Toutes", "Groupes", "Privées");

        ListView<String> convList = new ListView<>();
        convList.setStyle("-fx-background-color:transparent;-fx-border-width:0;-fx-padding:0;");
        VBox.setVgrow(convList, Priority.ALWAYS);

        String[] activeConv = {current};

        Runnable fillConvs = () -> {
            var list = context.chats().filterConversations(convSearch.getText(), activeCat[0], state.isProf());
            convList.getItems().setAll(list);
            if (list.contains(activeConv[0])) {
                convList.getSelectionModel().select(activeConv[0]);
            }
        };

        for (String c : cats) {
            Button b = button(c, () -> {
                activeCat[0] = c;
                for (Button cb : catButtons) {
                    cb.getStyleClass().remove("vert");
                    if (cb.getText().equals(activeCat[0])) cb.getStyleClass().add("vert");
                }
                fillConvs.run();
            }, "chip-btn");
            b.setPadding(new Insets(4, 9, 4, 9));
            if (c.equals("Toutes")) b.getStyleClass().add("vert");
            catButtons.add(b);
            catFilters.getChildren().add(b);
        }

        convList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                if (empty || name == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Message last = context.chats().lastMessageOrNull(name);
                Label preview = text(last == null ? "Aucun message" : last.contenu(), "petit");
                preview.setWrapText(false);
                VBox info = grow(box(2, "", text(name, "fort"), preview));
                info.setMinWidth(0);

                HBox item = row(10, badge(Formatters.initials(name), "avatar", "avatar-warm"), info);
                int unreadCount = state.unreadFor(name);
                if (unreadCount > 0) item.getChildren().add(badge("" + unreadCount, "compteur"));
                setGraphic(item);
                setText(null);
            }
        });

        convSearch.textProperty().addListener((o, a, b) -> fillConvs.run());
        fillConvs.run();

        Button newChatBtn = new Button();
        newChatBtn.setGraphic(ikon(Feather.PLUS, 14));
        newChatBtn.getStyleClass().add("btn-primary");
        newChatBtn.setPadding(new Insets(5, 8, 5, 8));
        newChatBtn.setTooltip(new Tooltip("Nouvelle discussion privée"));
        newChatBtn.setOnAction(e -> openNewChatModal(owner, context, activeConv, fillConvs, () -> nav.openDiscussion(activeConv[0])));

        VBox side = box(8, "chat-sidebar",
                row(8, text("Tes conversations", "h3"), space(), newChatBtn),
                searchWrap,
                catFilters,
                convList);
        side.setMinWidth(210);
        side.setPrefWidth(275);
        side.setMaxWidth(380);

        VBox messages = box(8, "");
        messages.setPadding(new Insets(4, 8, 4, 4));

        Label headerTitle = text(current, "h3");
        Label headerSub = text(memberSubtitle(context, current), "petit");
        Label headerAvatar = badge(Formatters.initials(current), "avatar", "avatar-warm");
        Label catBadge = badge(context.chats().categoryLabel(current), "pill-ivoire");

        Runnable fillMessages = () -> {
            messages.getChildren().setAll(row(8, space(), badge("AUJOURD’HUI", "pill"), space()));
            for (Message m : context.chats().messagesFor(activeConv[0])) {
                if (m.systeme()) {
                    messages.getChildren().add(row(8, space(), badge(m.contenu(), "pill-ivoire"), space()));
                    continue;
                }
                VBox bubbleBox = box(4, m.isMine() ? "bulle-moi" : "bulle-autre");
                bubbleBox.setMaxWidth(450);

                if (m.pieceJointeSujet() != null) {
                    var s = m.pieceJointeSujet();
                    HBox sujetCard = row(10,
                            badge("PDF", "pill"),
                            grow(box(1, "",
                                    text(s.titre(), "fort"),
                                    text(s.niveau() + " · " + s.annee() + " · " + s.type(), "petit"))),
                            ikon(Feather.ARROW_UP_RIGHT, 14));
                    sujetCard.getStyleClass().add("shared-sujet-card");
                    sujetCard.setOnMouseClicked(e -> Modals.openSujet(owner, context, s, nav, () -> nav.openDiscussion(activeConv[0])));
                    bubbleBox.getChildren().add(sujetCard);
                }
                if (!m.contenu().isBlank()) {
                    bubbleBox.getChildren().add(text(m.contenu()));
                }
                String meta = m.isMine() ? m.heure() + " · " + m.statut().label() : m.heure();
                bubbleBox.getChildren().add(text(meta, "micro"));

                VBox v = box(2, "", text(m.auteur(), "petit"), bubbleBox);
                v.setAlignment(m.isMine() ? Pos.TOP_RIGHT : Pos.TOP_LEFT);
                messages.getChildren().add(v);
            }
        };
        fillMessages.run();

        convList.getSelectionModel().selectedItemProperty().addListener((o, oldVal, newVal) -> {
            if (newVal != null && !newVal.equals(activeConv[0])) {
                activeConv[0] = newVal;
                context.chats().openConversation(state, newVal);
                refreshSidebar.run();
                headerAvatar.setText(Formatters.initials(newVal));
                headerTitle.setText(newVal);
                headerSub.setText(memberSubtitle(context, newVal));
                catBadge.setText(context.chats().categoryLabel(newVal));
                fillMessages.run();
                fillConvs.run();
            }
        });

        ScrollPane msgScroll = scroll(messages);
        messages.heightProperty().addListener((o, a, b) -> msgScroll.setVvalue(1));

        TextField input = new TextField();
        input.setPromptText("Écrire un message…");
        Runnable send = () -> {
            if (!input.getText().isBlank()) {
                context.chats().sendMessage(state, activeConv[0], input.getText());
                input.clear();
                fillMessages.run();
                fillConvs.run();
                input.requestFocus();
            }
        };
        input.setOnAction(e -> send.run());

        Button fileBtn = iconButton("Fichier", Feather.PAPERCLIP, 13, () -> {
            var f = new FileChooser().showOpenDialog(owner);
            if (f != null) {
                context.chats().attachFile(state, activeConv[0], f.getName());
                fillMessages.run();
                fillConvs.run();
            }
        });
        Button sendBtn = iconButton("Envoyer", Feather.SEND, 13, send, "vert");

        boolean online = state.isOnlineMode();
        HBox networkBanner = row(8,
                ikon(online ? Feather.WIFI : Feather.WIFI_OFF, 13),
                text(online
                        ? "En ligne · Messages livrés via Internet"
                        : "Mode local · Wi-Fi « WyBC-Salle » — Synchronisation auto au retour d'Internet", "petit", "fort"),
                space(),
                button(online ? "Simuler coupure" : "Rétablir Internet", nav::toggleOnlineMode, "lien-btn"));
        networkBanner.getStyleClass().add(online ? "banner-online" : "banner-local");

        HBox chatHeader = row(12,
                headerAvatar,
                grow(box(1, "", headerTitle, headerSub)),
                catBadge);

        VBox chat = grow(box(9, "",
                chatHeader,
                networkBanner,
                divider("divider-clair"),
                msgScroll,
                row(8, grow(input), fileBtn, sendBtn)));
        chat.setPadding(new Insets(14, 18, 14, 18));

        SplitPane chatShell = new SplitPane(side, chat);
        chatShell.getStyleClass().addAll("chat-shell", "inner-split");
        SplitPane.setResizableWithParent(side, false);
        chatShell.setDividerPositions(0.30);
        chatShell.setMinHeight(0);
        VBox.setVgrow(chatShell, Priority.ALWAYS);

        Label modeBadge = badge(online ? "EN LIGNE" : "MODE LOCAL ACTIF", "pill", online ? "sauge" : "or-pill");
        modeBadge.setGraphic(ikon(online ? Feather.WIFI : Feather.WIFI_OFF, 12));

        VBox body = box(10, "",
                row(12, text("Discussions", "titre"), modeBadge, space(),
                        text("Glisser la séparation pour ajuster la liste", "petit")),
                chatShell);
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);
        return body;
    }

    private static void openNewChatModal(Window owner, AppContext context, String[] activeConv,
                                         Runnable fillConvs, Runnable onSelected) {
        var combo = new ComboBox<String>();
        combo.getItems().addAll(context.groupes().availableContacts());
        if (!combo.getItems().isEmpty()) combo.setValue(combo.getItems().get(0));
        combo.setMaxWidth(Double.MAX_VALUE);

        VBox box = box(10, "",
                text("Démarrer une discussion", "h2"),
                text("Choisis un camarade ou contact :", "petit"),
                combo);
        box.setPrefWidth(360);

        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle("Nouvelle discussion");
        d.getDialogPane().setContent(box);
        d.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        if (d.showAndWait().filter(b -> b == ButtonType.OK).isPresent() && combo.getValue() != null) {
            String target = combo.getValue();
            context.chats().startConversation(target, ChatRepository.Category.PRIVEE);
            activeConv[0] = target;
            fillConvs.run();
            onSelected.run();
        }
    }

    private static String memberSubtitle(AppContext context, String name) {
        return context.groupes().memberCountFor(name) + " membres · " + context.chats().categoryLabel(name);
    }
}
