package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.Sujet;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;

public final class TeacherHomeView {
    private TeacherHomeView() {}

    public static Node build(Window owner, AppContext context, Navigator nav) {
        var state = context.state();
        var allSujets = context.sujets().findAll();
        long pending = context.sujets().countPendingCorrection();
        long corriges = context.sujets().countWithCorrection(allSujets);

        VBox hero = box(8, "sombre",
                row(10, text("VOTRE ESPACE", "or-texte", "micro"), space(), badge("VOTRE CLASSE", "tag")),
                text("Les ressources font grandir la promo.", "h2"),
                text(allSujets.size() + " publications · " + corriges + " avec corrigé · " + pending + " à compléter", "sage-texte"));
        hero.setPadding(new Insets(16, 20, 16, 20));
        hero.setMinHeight(Region.USE_PREF_SIZE);

        HBox l1 = classRow("L1 · Mathématiques", "32 étudiants", () -> nav.openDiscussion("Physique L1"));
        HBox l2 = classRow("L2 · Génie logiciel", "28 étudiants", () -> nav.openDiscussion("La promo L2 GL"));
        HBox l3 = classRow("L3 · Informatique", "24 étudiants", () -> nav.openDiscussion("Salle des profs"));

        VBox classes = box(6, "sable",
                row(8, text("VOS CLASSES", "micro"), space(), text("3 classes suivies", "petit", "fort")),
                divider("divider-clair"),
                l1, l2, l3);
        classes.setPadding(new Insets(14, 18, 14, 18));
        classes.setMinHeight(Region.USE_PREF_SIZE);

        StackPane cardsWrap = new StackPane();
        cardsWrap.setMinHeight(Region.USE_PREF_SIZE);
        cardsWrap.setMaxHeight(Region.USE_PREF_SIZE);

        VBox pubs = box(8, "");
        pubs.setPadding(new Insets(2, 4, 2, 0));
        allSujets.forEach(s -> pubs.getChildren().add(publicationRow(owner, context, nav, s)));
        ScrollPane pubScroll = scroll(pubs);
        pubScroll.setMinHeight(120);

        HBox badgesRow = row(8, badge("ESPACE ENSEIGNANT", "pill"));
        if (!state.teacherBanner().isBlank()) {
            Label status = badge(state.teacherBanner(), "pill", "sauge");
            status.setGraphic(ikon(Feather.CHECK_CIRCLE, 12));
            badgesRow.getChildren().add(status);
        }

        VBox topLeft = grow(box(3, "",
                badgesRow,
                text("Bonjour " + state.userName() + ", vos classes avancent.", "titre"),
                text("Publiez vos sujets et échangez avec vos classes au même endroit.", "petit")));

        Button writeBtn = iconButton("Écrire à une classe", Feather.MESSAGE_CIRCLE, 14,
                () -> nav.openDiscussion("La promo L2 GL"));
        Button publishBtn = iconButton("Publier un sujet", Feather.PLUS, 14,
                () -> Modals.publierSujet(owner, context, null, () -> nav.go(AppConfig.ROUTE_ACCUEIL)), "btn-primary");

        HBox top = row(10, topLeft, writeBtn, publishBtn);

        Button manageBtn = iconButton("Gérer mes sujets", Feather.ARROW_RIGHT, 14,
                () -> nav.go(AppConfig.ROUTE_SUJETS), "lien-btn");
        manageBtn.setContentDisplay(ContentDisplay.RIGHT);

        HBox pubHeader = row(10, text("Dernières publications", "h2"), space(), manageBtn);

        VBox body = box(12, "",
                top,
                cardsWrap,
                pubHeader,
                pubScroll,
                text("Publication : titre · matière · niveau · année · fichier sujet · correction officielle", "petit"));
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);

        Runnable layoutCards = () -> {
            boolean compact = body.getWidth() > 0 && body.getWidth() < 640;
            GridPane cardsGrid = compact
                    ? grid(1, 12, 12, List.of(hero, classes), null)
                    : grid(2, 16, 0, List.of(hero, classes), new double[]{60, 40});
            cardsWrap.getChildren().setAll(cardsGrid);
        };
        layoutCards.run();
        body.widthProperty().addListener((o, a, b) -> {
            boolean wasCompact = a.doubleValue() > 0 && a.doubleValue() < 640;
            boolean isCompact = b.doubleValue() > 0 && b.doubleValue() < 640;
            if (wasCompact != isCompact) layoutCards.run();
        });

        return body;
    }

    private static HBox classRow(String title, String meta, Runnable onClick) {
        HBox r = row(8, text(title, "fort"), space(), text(meta, "petit"), ikon(Feather.CHEVRON_RIGHT, 12, "ikon-muted"));
        r.setCursor(Cursor.HAND);
        r.setOnMouseClicked(e -> onClick.run());
        return r;
    }

    private static Region publicationRow(Window owner, AppContext context, Navigator nav, Sujet s) {
        String sub = s.niveau() + " · " + s.annee() + " · " + s.type();
        if (!s.fichierSujet().isBlank() || !s.fichierCorrige().isBlank()) {
            sub += " · Pièce(s) jointe(s)";
        }

        HBox actions = row(8, badge(s.type(), "pill", "sauge"));
        if (!s.corrige()) {
            actions.getChildren().add(iconButton("Corrigé", Feather.PLUS, 12,
                    () -> Modals.publierSujet(owner, context, s, () -> nav.go(AppConfig.ROUTE_ACCUEIL)), "btn-primary"));
        }
        actions.getChildren().add(iconButton("Modifier", Feather.EDIT_2, 12,
                () -> Modals.publierSujet(owner, context, s, () -> nav.go(AppConfig.ROUTE_ACCUEIL))));

        HBox h = row(12,
                badge("W", "vignette"),
                grow(box(2, "",
                        text(s.matiere().toUpperCase(), "micro"),
                        text(s.titre(), "fort"),
                        text(sub, "petit"))),
                actions);
        h.getStyleClass().addAll("carte", "carte-interactive");
        h.setCursor(Cursor.HAND);
        h.setOnMouseClicked(e -> {
            if (!(e.getTarget() instanceof Button)) {
                Modals.publierSujet(owner, context, s, () -> nav.go(AppConfig.ROUTE_ACCUEIL));
            }
        });
        return h;
    }
}
