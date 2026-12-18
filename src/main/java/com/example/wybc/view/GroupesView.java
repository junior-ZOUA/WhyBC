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
                    VBox info = grow(box(2, "", text(g.nom(), "fort"), text(g.detail(), "petit")));
                    info.setMinWidth(0);
                    VBox card = box(10, "tuile",
                            row(10, com.example.wybc.util.Ui.avatar(g.nom()), info),
                            row(8, badge(g.type(), "pill", "sauge"), space(), text(g.membres() + " membres", "petit")));
                    card.setMinWidth(0);
                    card.setCursor(Cursor.HAND);
                    card.setOnMouseClicked(e -> nav.openDiscussion(g.id()));
                    return card;
                })
                .toList();

        Button createBtn = iconButton("Créer un groupe", Feather.PLUS, 14,
                () -> Modals.creerGroupe(owner, context, nav), "btn-primary");
        createBtn.setContentDisplay(ContentDisplay.LEFT);

        createBtn.setVisible(context.state().isProf());
        createBtn.setManaged(context.state().isProf());

        HBox top = row(16,
                grow(box(2, "",
                        
                        text("Groupes", "titre"),
                        text("Un groupe pour le cours, un autre pour le projet — à toi de choisir.", "petit"))),
                createBtn);

        HBox sub = row(10,
                filters,
                space(),
                text(cards.size() + " espace(s) au total", "petit"));

        StackPane gridHost = new StackPane();
        gridHost.setMinWidth(0);
        ScrollPane gridScroll = scroll(gridHost);

        int[] lastCols = {0};
        Runnable relayout = () -> {
            double w = gridScroll.getViewportBounds().getWidth();
            if (w <= 0) w = 900;
            int cols = w >= 980 ? 3 : w >= 620 ? 2 : 1;
            if (cols != lastCols[0]) {
                lastCols[0] = cols;
                GridPane grid = grid(cols, 12, 12, cards, null);
                gridHost.getChildren().setAll(grid);
            }
        };
        relayout.run();
        gridScroll.viewportBoundsProperty().addListener((o, a, b) -> {
            if (b.getWidth() > 0) javafx.application.Platform.runLater(relayout);
        });

        HBox footer = row(10,
                text("Les groupes de classe sont créés automatiquement.", "fort"),
                space(),
                text("Seuls les enseignants créent des groupes.", "petit"));
        

        VBox body = box(10, "", top, sub, gridScroll, footer);
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);
        return body;
    }
}
