package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.UtilisateurInscrit;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;
import java.util.Locale;

/** Annuaire de tous les comptes activés dans PostgreSQL, avec accès direct à la discussion privée. */
public final class UtilisateursView {
    private UtilisateursView() {}

    public static Node build(AppContext context, Navigator nav) {
        List<UtilisateurInscrit> tous = context.chats().utilisateursInscrits();
        String[] filtreRole = {"Tous"};

        TextField search = new TextField();
        search.setPromptText("Rechercher par nom ou e-mail");
        search.setPrefWidth(260);

        HBox filters = row(8);
        StackPane gridHost = new StackPane();
        ScrollPane gridScroll = scroll(gridHost);
        Label compteur = text("", "petit");

        Runnable[] rebuild = {null};
        rebuild[0] = () -> {
            filters.getChildren().clear();
            for (String f : List.of("Tous", "Étudiant", "Enseignant")) {
                long n = tous.stream()
                        .filter(u -> f.equals("Tous") || u.libelleRole().equals(f))
                        .count();
                String label = switch (f) {
                    case "Étudiant" -> "Étudiants";
                    case "Enseignant" -> "Enseignants";
                    default -> "Tous";
                };
                filters.getChildren().add(button(label + "  " + n, () -> {
                    filtreRole[0] = f;
                    rebuild[0].run();
                }, f.equals(filtreRole[0]) ? "vert" : "button"));
            }

            String q = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
            List<UtilisateurInscrit> visibles = tous.stream()
                    .filter(u -> filtreRole[0].equals("Tous") || u.libelleRole().equals(filtreRole[0]))
                    .filter(u -> q.isEmpty()
                            || u.nom().toLowerCase(Locale.ROOT).contains(q)
                            || u.email().toLowerCase(Locale.ROOT).contains(q)
                            || u.libelleRole().toLowerCase(Locale.ROOT).contains(q))
                    .toList();

            compteur.setText(visibles.size() + " utilisateur(s) affiché(s)");

            List<VBox> cards = visibles.stream().map(u -> {
                HBox bas = row(8, badge(u.libelleRole(), "pill", "sauge"), space());
                if (u.moi()) {
                    bas.getChildren().add(badge("Toi", "pill"));
                } else {
                    Button discuter = iconButton("Discuter", Feather.MESSAGE_SQUARE, 13,
                            () -> nav.openDiscussion(context.chats().discussionPrivee(u.id())), "btn-primary");
                    bas.getChildren().add(discuter);
                }
                VBox identite = grow(box(2, "", text(u.nom(), "fort"), text(u.email(), "petit")));
                identite.setMinWidth(0);
                VBox card = box(10, "tuile",
                        row(10, avatar(u.nom()), identite),
                        bas);
                card.setMinWidth(0);
                return card;
            }).toList();

            double w = gridScroll.getViewportBounds().getWidth();
            if (w <= 0) w = 900;
            int cols = w >= 980 ? 3 : w >= 620 ? 2 : 1;
            if (cards.isEmpty()) {
                gridHost.getChildren().setAll(box(8, "carte",
                        text("Aucun utilisateur trouvé", "fort"),
                        text("Modifie ta recherche ou change de filtre.", "petit")));
            } else {
                GridPane grid = grid(cols, 12, 12, cards, null);
                gridHost.getChildren().setAll(grid);
            }
        };

        search.textProperty().addListener((o, a, b) -> rebuild[0].run());
        int[] lastCols = {0};
        gridScroll.viewportBoundsProperty().addListener((o, a, b) -> {
            double w = b.getWidth();
            if (w <= 0) return;
            int cols = w >= 980 ? 3 : w >= 620 ? 2 : 1;
            if (cols != lastCols[0]) {
                lastCols[0] = cols;
                javafx.application.Platform.runLater(rebuild[0]);
            }
        });
        rebuild[0].run();

        HBox top = row(16,
                grow(box(2, "",
                        text("Utilisateurs inscrits", "titre"),
                        text("Tous les comptes activés sur cette base PostgreSQL.", "petit"))),
                search);
        HBox sub = row(10, filters, space(), compteur);

        VBox body = box(10, "", top, sub, gridScroll);
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);
        return body;
    }
}
