package com.example.wybc.view;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.Conversation;
import com.example.wybc.model.Message;
import com.example.wybc.util.Ui;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.wybc.util.Ui.*;

/** Messagerie : liste des conversations à gauche, fil de discussion à droite. */
public final class DiscussionsView {
    private static final Map<UUID, String> BROUILLONS = new HashMap<>();

    private DiscussionsView() {}

    public static void oublierBrouillons() { BROUILLONS.clear(); }

    public static Node build(Window owner, AppContext context, UUID current, Navigator nav) {
        var chats = context.chats();
        TextField search = new TextField();
        search.setPromptText("Rechercher une discussion");
        VBox list = box(2, "");
        VBox thread = box(6, "");
        thread.setPadding(new Insets(12, 24, 12, 24));
        ScrollPane threadScroll = Ui.scroll(thread);
        VBox.setVgrow(threadScroll, Priority.ALWAYS);
        TextField find = new TextField();
        find.setPromptText("Rechercher dans la discussion");
        TextArea input = new TextArea(current == null ? "" : BROUILLONS.getOrDefault(current, ""));
        input.setPromptText("Écrire un message");
        input.setWrapText(true);
        input.setPrefRowCount(2);
        Label titre = text("Aucune conversation", "fort");
        Label sousTitre = text("Crée une nouvelle discussion", "petit");
        Label statut = text("", "petit", "fort");
        String[] affiche = {null};

        Runnable rafraichir = () -> {
            List<Conversation> toutes = chats.conversations();
            list.getChildren().clear();
            String q = search.getText().toLowerCase();
            for (Conversation c : toutes) {
                if (c.id().equals(current)) {
                    titre.setText(c.nom());
                    sousTitre.setText(c.libelle());
                }
                if (!c.nom().toLowerCase().contains(q)) continue;
                Label preview = text(c.apercu().isEmpty() ? "Aucun message" : c.apercu().replace('\n', ' '), "petit");
                preview.setWrapText(false);
                preview.setMinWidth(0);
                Label nomConv = text(c.nom(), "fort");
                nomConv.setWrapText(false);
                nomConv.setMinWidth(0);
                VBox info = box(2, "", nomConv, preview);
                info.setMinWidth(0);
                info.setPrefWidth(0);
                Label heure = text(c.heure(), "petit");
                heure.setWrapText(false);
                heure.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                HBox item = row(10, Ui.avatar(c.nom()), grow(info), heure);
                if (c.nonLus() > 0 && !c.id().equals(current)) item.getChildren().add(badge("" + c.nonLus(), "compteur"));
                item.getStyleClass().add("conversation");
                if (c.id().equals(current)) item.getStyleClass().add("active");
                item.setOnMouseClicked(e -> nav.openDiscussion(c.id()));
                list.getChildren().add(item);
            }
            statut.setText(chats.etatReseau().titre());
            if (current == null) return;
            List<Message> messages = chats.messages(current);
            String filtre = find.getText().toLowerCase();
            String empreinte = messages.toString() + filtre;
            if (empreinte.equals(affiche[0])) return;
            affiche[0] = empreinte;
            thread.getChildren().clear();
            for (Message m : messages) {
                if (m.contenu().toLowerCase().contains(filtre)) thread.getChildren().add(bulle(owner, context, current, m, input));
            }
            if (toutes.stream().anyMatch(c -> c.id().equals(current) && c.nonLus() > 0)) chats.marquerLu(current);
        };

        Runnable envoyer = () -> {
            if (current == null || input.getText().isBlank()) return;
            chats.envoyer(current, input.getText(), null);
            input.clear();
        };
        input.textProperty().addListener((o, a, b) -> { if (current != null) BROUILLONS.put(current, b); });
        input.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() != KeyCode.ENTER) return;
            e.consume();
            if (e.isShiftDown()) input.insertText(input.getCaretPosition(), "\n");
            else envoyer.run();
        });
        Button joindre = iconButton("Joindre", Feather.PAPERCLIP, 14, () -> {
            File f = new FileChooser().showOpenDialog(owner);
            if (f == null) return;
            chats.envoyer(current, input.getText(), f.toPath());
            input.clear();
        });
        Button bouton = iconButton("Envoyer", Feather.SEND, 14, envoyer, "btn-primary");
        input.setDisable(current == null);
        joindre.setDisable(current == null);
        bouton.setDisable(current == null);

        search.textProperty().addListener((o, a, b) -> rafraichir.run());
        find.textProperty().addListener((o, a, b) -> rafraichir.run());
        ScrollPane listScroll = Ui.scroll(list);
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        VBox left = box(8, "chat-sidebar",
                row(8, text("Discussions", "h2"), space(), iconButton("Nouvelle", Feather.EDIT, 14,
                        () -> Modals.nouvelleDiscussion(owner, context, nav), "btn-primary")),
                search, listScroll);
        left.setPadding(new Insets(12));
        left.setPrefWidth(300);
        left.setMinWidth(240);

        HBox header = row(10, box(2, "", titre, sousTitre), space(), find);
        header.setPadding(new Insets(10, 16, 10, 16));
        HBox statutBox = row(8, ikon(Feather.RADIO, 13), statut);
        statutBox.setPadding(new Insets(6, 16, 6, 16));
        HBox composer = row(8, joindre, grow(input), bouton);
        composer.setPadding(new Insets(10, 16, 12, 16));
        VBox right = box(0, "", header, divider("divider-clair"), statutBox, divider("divider-clair"), threadScroll, composer);
        right.setMinWidth(0);
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox shell = new HBox(left, right);
        shell.setMinWidth(0);
        shell.getStyleClass().add("chat-shell");

        thread.heightProperty().addListener((o, a, b) -> threadScroll.setVvalue(1));
        rafraichir.run();
        Platform.runLater(input::requestFocus);

        Runnable auditeur = () -> Platform.runLater(() -> {
            if (shell.getScene() == null || context.state().userId() == null) return;
            try {
                rafraichir.run();
            } catch (DonneesException e) {
                statut.setText(e.getMessage());
            }
        });
        chats.ajouterAuditeur(auditeur);
        shell.sceneProperty().addListener((o, ancienne, scene) -> {
            if (scene == null) chats.retirerAuditeur(auditeur);
        });
        return shell;
    }

    private static Node bulle(Window owner, AppContext context, UUID groupe, Message m, TextArea input) {
        VBox bubble = box(4, m.mine() ? "bulle-moi" : "bulle-autre");
        if (!m.mine()) bubble.getChildren().add(text(m.auteur(), "petit", "fort"));
        if (m.supprime()) bubble.getChildren().add(text("Message supprimé", "petit"));
        else if (!m.contenu().isEmpty()) bubble.getChildren().add(text(m.contenu()));
        if (m.pieceId() != null) {
            bubble.getChildren().add(iconButton(m.pieceNom(), Feather.DOWNLOAD, 14, () -> {
                FileChooser fc = new FileChooser();
                fc.setInitialFileName(m.pieceNom());
                File destination = fc.showSaveDialog(owner);
                if (destination != null) context.chats().enregistrerPiece(m.pieceId(), destination.toPath());
            }));
        }
        bubble.getChildren().add(text(m.heure(), "petit"));
        bubble.setMaxWidth(460);
        if (!m.supprime()) {
            ContextMenu menu = new ContextMenu();
            MenuItem repondre = new MenuItem("Répondre");
            repondre.setOnAction(e -> {
                input.setText("« " + m.contenu() + " »\n");
                input.requestFocus();
                input.positionCaret(input.getLength());
            });
            MenuItem copier = new MenuItem("Copier");
            copier.setOnAction(e -> {
                var contenu = new ClipboardContent();
                contenu.putString(m.contenu());
                Clipboard.getSystemClipboard().setContent(contenu);
            });
            menu.getItems().addAll(repondre, copier);
            if (m.mine()) {
                MenuItem supprimer = new MenuItem("Supprimer");
                supprimer.setOnAction(e -> context.chats().supprimer(groupe, m.id()));
                menu.getItems().add(supprimer);
            }
            bubble.setOnContextMenuRequested(e -> menu.show(bubble, e.getScreenX(), e.getScreenY()));
        }
        HBox ligne = new HBox(bubble);
        ligne.setAlignment(m.mine() ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        return ligne;
    }
}
