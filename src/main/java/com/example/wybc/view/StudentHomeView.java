package com.example.wybc.view;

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
        var gl = context.sujets().findByLevel("L2");
        var latest = gl.get(0);
        long corriges = context.sujets().countWithCorrection(gl);

        Button openLatest = iconButton("Ouvrir", Feather.ARROW_UP_RIGHT, 14,
                () -> Modals.openSujet(owner, context, latest, nav, () -> nav.go(AppConfig.ROUTE_ACCUEIL)), "lien-btn");
        openLatest.setContentDisplay(ContentDisplay.RIGHT);

        VBox une = box(5, "sombre",
                badge("À LA UNE", "tag"),
                text("Sujets de niveau L2", "h2"),
                text(gl.size() + " ressources · " + corriges + " corrigés officiels", "sage-texte"),
                vspace(),
                divider("divider-sombre"),
                row(10,
                        box(2, "",
                                text("Le dernier sujet ajouté", "or-texte", "petit"),
                                text(latest.titre() + " · session " + latest.annee(), "fort")),
                        space(),
                        openLatest));
        une.setPadding(new Insets(16, 20, 16, 20));
        une.setMinHeight(Region.USE_PREF_SIZE);

        int unreadCount = state.unreadFor("La promo L2 GL");
        var lastMsg = context.chats().lastMessageOrNull("La promo L2 GL");
        String lastSender = lastMsg == null ? "Aminata" : lastMsg.auteur();
        String lastText = lastMsg == null ? "Quelqu’un a le sujet d’analyse numérique ?" : lastMsg.contenu();

        Button openChat = iconButton("Ouvrir", Feather.ARROW_RIGHT, 14,
                () -> nav.openDiscussion("La promo L2 GL"), "vert");
        openChat.setContentDisplay(ContentDisplay.RIGHT);

        HBox previewRow = row(10,
                badge(Formatters.initials(lastSender), "avatar", "avatar-warm"),
                grow(box(1, "", text(lastSender, "fort"), text(lastText, "petit"))));
        if (unreadCount > 0) {
            previewRow.getChildren().add(badge("" + unreadCount, "compteur", "compteur-vert"));
        }
        previewRow.getChildren().add(openChat);

        VBox classe = box(5, "sable",
                row(10, text("TES ESPACES", "micro"), space(), badge("CLASSE · 28", "pill-blanc")),
                text("La promo L2 GL", "h2"),
                text(unreadCount > 0 ? unreadCount + " messages non lus" : "À jour · discussion locale", "fort"),
                vspace(),
                divider("divider-clair"),
                previewRow);
        classe.setPadding(new Insets(16, 20, 16, 20));
        classe.setMinHeight(Region.USE_PREF_SIZE);
        classe.setCursor(Cursor.HAND);
        classe.setOnMouseClicked(e -> {
            if (!(e.getTarget() instanceof Button)) nav.openDiscussion("La promo L2 GL");
        });

        Button exploreBtn = iconButton("Explorer les sujets", Feather.ARROW_UP_RIGHT, 14,
                () -> nav.go(AppConfig.ROUTE_SUJETS), "btn-primary");
        exploreBtn.setContentDisplay(ContentDisplay.RIGHT);

        HBox top = row(16,
                grow(box(3, "",
                        badge("TON CAMPUS · " + Formatters.todayCampusLabel(), "pill"),
                        text("Bonjour " + state.userName() + ", on révise quoi aujourd’hui ?", "titre"),
                        text("Retrouve tes groupes et reprends là où tu en étais.", "petit"))),
                exploreBtn);

        var allRecent = context.sujets().findAll();
        List<VBox> cards = new ArrayList<>();
        for (int i = 0; i < Math.min(3, allRecent.size()); i++) {
            var d = allRecent.get(i);
            VBox c = box(5, "carte",
                    row(8, badge("0" + (i + 1), "pill"), space(), text(d.type().toUpperCase(), "micro")),
                    text(d.titre(), "h3"),
                    text(d.niveau() + " · " + d.matiere() + " · " + d.annee(), "petit"));
            c.getStyleClass().add("carte-interactive");
            c.setCursor(Cursor.HAND);
            c.setOnMouseClicked(e -> Modals.openSujet(owner, context, d, nav, () -> nav.go(AppConfig.ROUTE_ACCUEIL)));
            cards.add(c);
        }

        StackPane heroContainer = new StackPane();
        heroContainer.setMinHeight(Region.USE_PREF_SIZE);
        VBox.setVgrow(heroContainer, Priority.ALWAYS);

        StackPane recentContainer = new StackPane();
        recentContainer.setMinHeight(Region.USE_PREF_SIZE);

        Button seeAll = iconButton("Voir tout", Feather.ARROW_RIGHT, 14,
                () -> nav.go(AppConfig.ROUTE_SUJETS), "lien-btn");
        seeAll.setContentDisplay(ContentDisplay.RIGHT);

        VBox body = box(12, "",
                top,
                heroContainer,
                row(10, text("Reprendre récemment", "h2"), space(), seeAll),
                recentContainer,
                text("WyBC  ·  La vie de campus organisée", "petit"));
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);

        Runnable layoutResponsive = () -> {
            double w = body.getWidth();
            boolean compact = w > 0 && w < 640;
            GridPane heroGrid = compact
                    ? grid(1, 12, 12, List.of(une, classe), null)
                    : grid(2, 16, 0, List.of(une, classe), new double[]{49, 51});
            heroContainer.getChildren().setAll(heroGrid);

            GridPane recentGrid = compact
                    ? grid(1, 10, 10, cards, null)
                    : grid(3, 14, 0, cards, null);
            recentContainer.getChildren().setAll(recentGrid);
        };
        layoutResponsive.run();
        body.widthProperty().addListener((o, a, b) -> {
            boolean wasCompact = a.doubleValue() > 0 && a.doubleValue() < 640;
            boolean isCompact = b.doubleValue() > 0 && b.doubleValue() < 640;
            if (wasCompact != isCompact) layoutResponsive.run();
        });

        return body;
    }
}
