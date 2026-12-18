package com.example.wybc.view;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.util.Ui;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;

import static com.example.wybc.util.Ui.*;

public final class TeacherHomeView {
    private TeacherHomeView() {}

    public static Node build(Window owner, AppContext context, Navigator nav) {
        var state = context.state();
        var sujets = context.sujets().findAll();
        var conversations = context.chats().conversations();

        VBox recents = box(8, "", row(8, text("Messages récents", "h2"), space(),
                button("Tout voir", () -> nav.go(AppConfig.ROUTE_DISCUSSIONS), "lien-btn")));
        recents.setMinWidth(0);
        conversations.stream().limit(4).forEach(c -> {
            VBox meta = grow(box(2, "", text(c.nom(), "fort"),
                    text(c.apercu().isEmpty() ? "Aucun message" : c.apercu(), "petit")));
            meta.setMinWidth(0);
            HBox line = row(12, Ui.avatar(c.nom()), meta);
            if (c.nonLus() > 0) line.getChildren().add(badge("" + c.nonLus(), "compteur"));
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> nav.openDiscussion(c.id()));
            recents.getChildren().add(line);
        });
        VBox derniers = box(8, "", row(8, text("Sujets récents", "h2"), space(),
                button("Tout voir", () -> nav.go(AppConfig.ROUTE_SUJETS), "lien-btn")));
        derniers.setMinWidth(0);
        sujets.stream().limit(4).forEach(s -> {
            VBox meta = grow(box(2, "", text(s.titre(), "fort"),
                    text(s.niveau() + " · " + s.annee() + " · " + s.type(), "petit")));
            meta.setMinWidth(0);
            HBox line = row(12, ikon(Feather.FILE_TEXT, 18), meta);
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> Modals.openSujet(owner, context, s, nav, () -> nav.go(AppConfig.ROUTE_ACCUEIL)));
            derniers.getChildren().add(line);
        });
        if (sujets.isEmpty()) derniers.getChildren().add(text("Aucune épreuve publiée pour le moment.", "petit"));
        VBox presences = box(6, "carte", text("Présences", "h2"));
        var lignes = context.sujets().presences();
        lignes.forEach(l -> presences.getChildren().add(text(l, "petit")));
        if (lignes.isEmpty()) presences.getChildren().add(text("Aucune présence enregistrée.", "petit"));

        VBox body = box(16, "",
                box(2, "", text("Bonjour, " + state.userName(), "titre"), text(state.userRole(), "petit")),
                grid(2, 16, 0, List.of(
                        box(4, "tuile", text("" + state.totalUnread(), "chiffre"), text("Messages non lus", "petit")),
                        box(4, "tuile", text("" + sujets.size(), "chiffre"), text("Mes épreuves publiées", "petit"))), null),
                grid(2, 24, 0, List.of(recents, derniers), new double[]{50, 50}),
                presences);
        body.setPadding(new Insets(20, 28, 20, 28));
        return Ui.scroll(body);
    }
}
