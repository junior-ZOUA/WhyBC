package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;

public final class LoginView {
    private LoginView() {}

    public static Node build(AppContext context, Navigator nav) {
        VBox left = box(16, "login-aside",
                brandLogo(),
                vspace(),
                text("Espace universitaire", "login-titre"),
                row(10, ikon(Feather.FILE_TEXT, 16), text("Sujets et corrigés par niveau")),
                row(10, ikon(Feather.MESSAGE_SQUARE, 16), text("Discussions de classe et de groupe")),
                row(10, ikon(Feather.DATABASE, 16), text("Données conservées dans PostgreSQL")),
                vspace());
        left.setPrefWidth(360);
        left.setMinWidth(300);

        TextField id = new TextField();
        id.setPromptText("Matricule universitaire ou identifiant");
        id.getStyleClass().add("bare-input");
        HBox idWrap = row(8, ikon(Feather.USER, 14, "ikon-muted"), grow(id));
        idWrap.getStyleClass().add("input-shell");
        bindFocus(idWrap, id);

        PasswordField hidden = new PasswordField();
        hidden.setPromptText("Mot de passe");
        hidden.getStyleClass().add("bare-input");

        TextField clear = new TextField();
        clear.setPromptText("Mot de passe");
        clear.getStyleClass().add("bare-input");
        clear.textProperty().bindBidirectional(hidden.textProperty());

        boolean[] shown = {false};
        clear.setVisible(false);
        clear.setManaged(false);

        StackPane passStack = new StackPane(hidden, clear);
        grow(passStack);

        Button togglePass = new Button("Afficher", ikon(Feather.EYE, 13));
        togglePass.getStyleClass().add("inline-toggle");
        togglePass.setFocusTraversable(false);
        togglePass.setOnAction(e -> {
            shown[0] = !shown[0];
            clear.setVisible(shown[0]);
            clear.setManaged(shown[0]);
            hidden.setVisible(!shown[0]);
            hidden.setManaged(!shown[0]);
            togglePass.setText(shown[0] ? "Masquer" : "Afficher");
            togglePass.setGraphic(ikon(shown[0] ? Feather.EYE_OFF : Feather.EYE, 13));
            (shown[0] ? clear : hidden).requestFocus();
        });

        HBox passWrap = row(8, ikon(Feather.LOCK, 14, "ikon-muted"), passStack, togglePass);
        passWrap.getStyleClass().add("input-shell");
        bindFocus(passWrap, hidden, clear);

        Label error = text("", "erreur");
        error.setVisible(false);
        error.managedProperty().bind(error.visibleProperty());

        Button enter = new Button("Se connecter", ikon(Feather.LOG_IN, 15));
        enter.getStyleClass().add("btn-primary");
        enter.setOnAction(e -> {
            enter.setDisable(true);
            error.setVisible(false);
            String saisie = id.getText(), secret = hidden.getText();
            // La base peut mettre quelques secondes à répondre : hors du thread JavaFX.
            Thread t = new Thread(() -> {
                String refus;
                try {
                    refus = context.auth().authenticate(context.state(), saisie, secret);
                } catch (RuntimeException ex) {
                    com.example.wybc.util.Erreurs.signaler(ex);
                    refus = "Connexion impossible.";
                }
                String message = refus;
                javafx.application.Platform.runLater(() -> {
                    enter.setDisable(false);
                    if (message == null) {
                        nav.go(AppConfig.ROUTE_ACCUEIL);
                    } else {
                        error.setText(message);
                        error.setVisible(true);
                    }
                });
            }, "connexion");
            t.setDaemon(true);
            t.start();
        });
                enter.setMaxWidth(Double.MAX_VALUE);
        enter.setMinHeight(42);
        enter.setDefaultButton(true);

        Button helpBtn = button("Mot de passe oublié ?", () ->
                Modals.info(id.getScene().getWindow(), context, "Activation & mot de passe",
                        "Tes accès sont liés à ta fiche de scolarité (matricule ou code enseignant).\n\nEn cas d'oubli, rapproche-toi du secrétariat pédagogique pour réinitialiser ton mot de passe."),
                "lien-btn");

        VBox form = box(10, "",
                text("Connexion", "titre"),
                text("Étudiants et enseignants", "petit"),
                text("Identifiant universitaire", "fort"),
                idWrap,
                text("Matricule IIT-XXXX, code ENSXXX ou e-mail", "petit"),
                text("Mot de passe", "fort"),
                passWrap,
                error,
                enter,
                helpBtn,
                button("Première connexion : activer mon compte", () -> Modals.creerCompte(id.getScene().getWindow(), context), "lien-btn"),
                button("Configurer la base de données", () -> Modals.configurerBase(id.getScene().getWindow(), context, nav::logout), "lien-btn"));
        form.setMaxSize(380, Region.USE_PREF_SIZE);
        StackPane right = new StackPane(form);
        right.getStyleClass().add("login-form");
        HBox.setHgrow(right, Priority.ALWAYS);
        return new HBox(left, right);
    }
}
