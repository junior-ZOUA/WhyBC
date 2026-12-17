package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.Message;
import com.example.wybc.util.Ui;
import java.util.HashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

/** Messagerie : liste des conversations à gauche, fil de discussion à droite. */
public final class DiscussionsView {
    private static final Map<String, String> BROUILLONS = new HashMap<>();

    private DiscussionsView() {}

    public static Node build(Window owner, AppContext context, String current, Navigator nav, Runnable refreshSidebar) {
        var state = context.state();
        var chats = context.chats();
        chats.openConversation(state, current);
        refreshSidebar.run();

        // Liste des conversations
        TextField search = new TextField();
        search.setPromptText("Rechercher une discussion");
        ComboBox<String> filter = new ComboBox<>();
        filter.getItems().addAll("Toutes", "Privées", "Groupes");
        filter.setValue("Toutes");
        filter.setMaxWidth(Double.MAX_VALUE);
        VBox list = box(2, "");
        Runnable fill = () -> {
            list.getChildren().clear();
            for (String name : chats.filterConversations(search.getText(), filter.getValue(), state.isProf())) {
                Message last = chats.lastMessageOrNull(name);
                Label preview = text(last == null ? "Aucun message" : (last.isMine() ? "Vous : " : "") + last.contenu().replace('\n', ' '), "petit");
                preview.setWrapText(false);
                VBox info = box(2, "", text(name, "fort"), preview);
                info.setMinWidth(0);
                info.setPrefWidth(150);
                HBox item = row(10, Ui.avatar(name), grow(info), text(last == null ? "" : last.heure(), "petit"));
                if (state.unreadFor(name) > 0) item.getChildren().add(badge("" + state.unreadFor(name), "compteur"));
                item.getStyleClass().add("conversation");
                if (name.equals(current)) item.getStyleClass().add("active");
                item.setOnMouseClicked(e -> nav.openDiscussion(name));
                list.getChildren().add(item);
            }
            if (list.getChildren().isEmpty()) list.getChildren().add(text("Aucune discussion trouvée", "petit"));
        };
        search.textProperty().addListener((o, a, b) -> fill.run());
        filter.setOnAction(e -> fill.run());
        fill.run();
        ScrollPane listScroll = Ui.scroll(list);
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        VBox left = box(8, "chat-sidebar",
                row(8, text("Discussions", "h2"), space(), iconButton("Nouvelle", Feather.EDIT, 14,
                        () -> Modals.nouvelleDiscussion(owner, context, nav), "btn-primary")),
                search, filter, listScroll);
        left.setPadding(new Insets(12));
        left.setPrefWidth(320);
        left.setMinWidth(280);

        // Fil de discussion
        VBox thread = box(6, "");
        thread.setPadding(new Insets(12, 24, 12, 24));
        ScrollPane threadScroll = Ui.scroll(thread);
        VBox.setVgrow(threadScroll, Priority.ALWAYS);
        TextArea input = new TextArea(BROUILLONS.getOrDefault(current, ""));
        input.setPromptText("Écrire un message");
        input.setWrapText(true);
        input.setPrefRowCount(2);
        input.textProperty().addListener((o, a, b) -> BROUILLONS.put(current, b));
        Runnable send = () -> {
            if (input.getText().isBlank()) return;
            chats.sendMessage(state, current, input.getText());
            input.clear();
            nav.openDiscussion(current);
        };
        input.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() != KeyCode.ENTER) return;
            e.consume();
            if (e.isShiftDown()) input.insertText(input.getCaretPosition(), "\n");
            else send.run();
        });

        TextField find = new TextField();
        find.setPromptText("Rechercher dans la discussion");
        Runnable messages = () -> {
            thread.getChildren().clear();
            String q = find.getText().toLowerCase();
            for (Message m : chats.messagesFor(current)) {
                if (!m.contenu().toLowerCase().contains(q)) continue;
                VBox bubble = box(4, m.isMine() ? "bulle-moi" : "bulle-autre");
                if (!m.isMine()) bubble.getChildren().add(text(m.auteur(), "petit", "fort"));
                bubble.getChildren().add(text(m.contenu()));
                if (m.pieceJointeSujet() != null) {
                    bubble.getChildren().add(iconButton(m.pieceJointeSujet().titre(), Feather.FILE_TEXT, 14,
                            () -> Modals.openSujet(owner, context, m.pieceJointeSujet(), nav, () -> nav.openDiscussion(current))));
                }
                String status = m.isMine() ? (m.statut() == Message.Status.ENVOI ? " · En attente" : " · " + m.statut().label()) : "";
                bubble.getChildren().add(text(m.heure() + status, "petit"));
                bubble.setMaxWidth(460);
                MenuItem reply = new MenuItem("Répondre");
                reply.setOnAction(e -> {
                    input.setText("« " + m.contenu() + " »\n");
                    input.requestFocus();
                    input.positionCaret(input.getLength());
                });
                MenuItem copy = new MenuItem("Copier");
                copy.setOnAction(e -> {
                    var content = new ClipboardContent();
                    content.putString(m.contenu());
                    Clipboard.getSystemClipboard().setContent(content);
                });
                ContextMenu menu = new ContextMenu(reply, copy);
                bubble.setOnContextMenuRequested(e -> menu.show(bubble, e.getScreenX(), e.getScreenY()));
                HBox line = new HBox(bubble);
                line.setAlignment(m.isMine() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                thread.getChildren().add(line);
            }
        };
        find.textProperty().addListener((o, a, b) -> messages.run());
        messages.run();
        thread.heightProperty().addListener((o, a, b) -> threadScroll.setVvalue(1));

        HBox header = row(10, Ui.avatar(current),
                box(2, "", text(current, "fort"), text(chats.categoryLabel(current), "petit")), space(), find);
        header.setPadding(new Insets(10, 16, 10, 16));
        Button attach = iconButton("Joindre", Feather.PAPERCLIP, 14, () -> {
            var file = new FileChooser().showOpenDialog(owner);
            if (file != null) {
                chats.attachFile(state, current, file.getName());
                nav.openDiscussion(current);
            }
        });
        HBox composer = row(8, attach, grow(input), iconButton("Envoyer", Feather.SEND, 14, send, "btn-primary"));
        composer.setPadding(new Insets(10, 16, 12, 16));
        VBox right = box(0, "", header, divider("divider-clair"), threadScroll, composer);
        HBox.setHgrow(right, Priority.ALWAYS);
        javafx.application.Platform.runLater(input::requestFocus);
        HBox shell = new HBox(left, right);
        shell.getStyleClass().add("chat-shell");
        return shell;
    }
}
