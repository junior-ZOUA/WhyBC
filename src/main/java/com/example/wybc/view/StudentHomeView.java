package com.example.wybc.view;

import com.example.wybc.util.Ui;
import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.util.Formatters;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.layout.*;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.List;

public final class StudentHomeView {
    private StudentHomeView() {}

    public static Node build(Window owner, AppContext context, Navigator nav) {
        var state = context.state();
        var sujets = context.sujets().findAll();
        VBox recents = box(8, "", row(8, text("Messages récents", "h2"), space(),
                button("Tout voir", () -> nav.go(AppConfig.ROUTE_DISCUSSIONS), "lien-btn")));
        context.chats().filterConversations("", "Toutes", false).stream().limit(4).forEach(n -> {
            var last = context.chats().lastMessageOrNull(n);
            HBox line = row(12, Ui.avatar(n), grow(box(2, "", text(n, "fort"), text(last == null ? "Aucun message" : last.contenu(), "petit"))));
            if (state.unreadFor(n) > 0) line.getChildren().add(badge("" + state.unreadFor(n), "compteur"));
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> nav.openDiscussion(n));
            recents.getChildren().add(line);
        });
        VBox derniers = box(8, "", row(8, text("Sujets récents", "h2"), space(),
                button("Tout voir", () -> nav.go(AppConfig.ROUTE_SUJETS), "lien-btn")));
        sujets.stream().limit(4).forEach(s -> {
            HBox line = row(12, ikon(Feather.FILE_TEXT, 18), grow(box(2, "", text(s.titre(), "fort"), text(s.niveau() + " · " + s.annee() + " · " + s.type(), "petit"))));
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> Modals.openSujet(owner, context, s, nav, () -> nav.go(AppConfig.ROUTE_ACCUEIL)));
            derniers.getChildren().add(line);
        });
        VBox body = box(16, "",
                box(2, "", text("Bonjour, " + state.userName(), "titre"), text(state.userRole() + (state.isOnlineMode() ? " · En ligne" : " · Mode local"), "petit")),
                grid(2, 16, 0, List.of(
                        box(4, "tuile", text("" + state.totalUnread(), "chiffre"), text("Messages non lus", "petit")),
                        box(4, "tuile", text("" + sujets.size(), "chiffre"), text("Sujets disponibles", "petit"))), null),
                grid(2, 24, 0, List.of(recents, derniers), new double[]{50, 50}));
        body.setPadding(new Insets(20, 28, 20, 28));
        return Ui.scroll(body);
    }
}
