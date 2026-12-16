package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;
import java.util.function.Consumer;

public final class GroupesView {
    private GroupesView() {}

    public static Node build(Window owner, String filter, Consumer<String> onFilter, AppContext context, Navigator nav) {
        HBox filters = row(8);
        for (String f : List.of("Tous", "Classe", "Révision", "Projet")) {
            long n = context.groupes().countByType(f);
            String label = f.equals("Classe") ? "Ma classe" : f;
            filters.getChildren().add(button(label + "  " + n, () -> onFilter.accept(f), f.equals(filter) ? "vert" : "button"));
        }

        List<VBox> cards = context.groupes().filterByType(filter).stream()
                .map(g -> {
                    boolean isOr = g.type().equals("Projet") || g.type().equals("Révision");
                    Label cat = badge(g.type().toUpperCase(), "pill");
                    if (isOr) cat.getStyleClass().add("texte-or");

                    Label openLbl = text("Ouvrir le groupe", "petit", "fort");
                    HBox linkRow = row(6, openLbl, space(), ikon(Feather.ARROW_RIGHT, 13));

                    VBox card = box(5, g.type().equals("Projet") ? "bande-or" : "bande-verte",
                            cat,
                            text(g.nom(), "h3"),
                            text(g.detail(), "petit"),
                            text(g.membres() + " membre(s)", "petit"),
                            vspace(),
                            divider("divider-clair"),
                            linkRow);
                    card.setCursor(Cursor.HAND);
                    card.setOnMouseClicked(e -> nav.openDiscussion(g.nom()));
                    return card;
                })
                .toList();

        Button createBtn = iconButton("Créer un groupe", Feather.PLUS, 14,
                () -> Modals.creerGroupe(owner, context, nav, () -> onFilter.accept("Tous")), "btn-primary");
        createBtn.setContentDisplay(ContentDisplay.LEFT);

        HBox top = row(16,
                grow(box(2, "",
                        badge("TES ESPACES", "pill"),
                        text("On travaille mieux ensemble.", "titre"),
                        text("Un groupe pour le cours, un autre pour le projet — à toi de choisir.", "petit"))),
                createBtn);

        HBox sub = row(10,
                filters,
                space(),
                text(cards.size() + " espace(s) au total", "petit"));

        StackPane gridHost = new StackPane();
        ScrollPane gridScroll = scroll(gridHost);

        int[] lastCols = {0};
        Runnable relayout = () -> {
            double w = gridScroll.getViewportBounds().getWidth();
            if (w <= 0) w = 900;
            int cols = w >= 1040 ? 4 : w >= 680 ? 3 : w >= 430 ? 2 : 1;
            if (cols != lastCols[0]) {
                lastCols[0] = cols;
                GridPane grid = grid(cols, 12, 12, cards, null);
                gridHost.getChildren().setAll(grid);
            }
        };
        relayout.run();
        gridScroll.viewportBoundsProperty().addListener((o, a, b) -> relayout.run());

        HBox footer = row(10,
                text("Le groupe de ta classe est créé automatiquement.", "fort"),
                space(),
                text("Tu peux rejoindre ou quitter les autres à tout moment.", "sage-texte", "petit"));
        footer.getStyleClass().add("sombre-barre");

        VBox body = box(10, "", top, sub, gridScroll, footer);
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);
        return body;
    }
}
