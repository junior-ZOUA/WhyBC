package com.example.wybc.view;

import com.example.wybc.util.Ui;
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
        var sujets = context.sujets().findAll();
        var mesClasses = context.groupes().filterByType("Classe");
        VBox classes = box(8, "", text("Mes classes", "h2"));
        mesClasses.forEach(g -> {
            HBox line = row(12, Ui.avatar(g.nom()), grow(box(2, "", text(g.nom(), "fort"), text(g.membres() + " étudiants", "petit"))), ikon(Feather.CHEVRON_RIGHT, 14));
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> nav.openDiscussion(g.nom()));
            classes.getChildren().add(line);
        });
        VBox pubs = box(8, "", row(8, text("Dernières publications", "h2"), space(),
                button("Gérer", () -> nav.go(AppConfig.ROUTE_SUJETS), "lien-btn")));
        sujets.stream().limit(4).forEach(s -> {
            HBox line = row(12, ikon(Feather.FILE_TEXT, 18), grow(box(2, "", text(s.titre(), "fort"), text(s.niveau() + " · " + s.annee() + " · " + s.type(), "petit"))));
            line.getStyleClass().add("ligne");
            line.setOnMouseClicked(e -> Modals.publierSujet(owner, context, s, () -> nav.go(AppConfig.ROUTE_ACCUEIL)));
            pubs.getChildren().add(line);
        });
        HBox top = row(10, grow(box(2, "", text("Accueil", "titre"), text(state.userName() + " · " + state.userRole(), "petit"))),
                iconButton("Écrire à une classe", Feather.MESSAGE_CIRCLE, 14, () -> nav.go(AppConfig.ROUTE_DISCUSSIONS)),
                iconButton("Publier un sujet", Feather.PLUS, 14,
                        () -> Modals.publierSujet(owner, context, null, () -> nav.go(AppConfig.ROUTE_ACCUEIL)), "btn-primary"));
        VBox body = box(16, "", top,
                grid(2, 16, 0, List.of(
                        box(4, "tuile", text("" + sujets.size(), "chiffre"), text("Sujets publiés", "petit")),
                        box(4, "tuile", text("" + mesClasses.size(), "chiffre"), text("Classes suivies", "petit"))), null),
                grid(2, 24, 0, List.of(classes, pubs), new double[]{45, 55}));
        body.setPadding(new Insets(20, 28, 20, 28));
        return Ui.scroll(body);
    }
}
