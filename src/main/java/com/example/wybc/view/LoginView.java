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
        HBox encartHead = row(10,
                text("01   BANQUE DE SUJETS", "or-texte", "micro"),
                space(),
                badge("L1 · L2 · L3", "tag-clair"));

        VBox encart = box(5, "encart",
                encartHead,
                text("Trouve un ancien sujet", "h2"),
                text("et ouvre-le en moins de 3 clics.", "sage-texte"));
        encart.setPadding(new Insets(14, 18, 14, 18));

        HBox leftFooter = row(8,
                space(),
                new Circle(4, Color.web(AppConfig.COLOR_OR)),
                text("Pensé pour les universités ivoiriennes", "sage-texte", "petit"));

        VBox left = box(10, "sombre",
                brandLogo(),
                vspace(),
                badge("CAMPUS CONNECTÉ", "tag"),
                text("La vie de campus,\nenfin réunie.", "titre-login"),
                text("Les bons sujets. Les bons groupes. Les bonnes personnes, même sans Internet.", "sage-texte"),
                vspace(),
                encart,
                vspace(),
                leftFooter);
        left.setPadding(new Insets(22, 28, 20, 28));
        left.setMinHeight(0);

        ToggleGroup profile = new ToggleGroup();
        ToggleButton student = new ToggleButton("Étudiant", ikon(Feather.USER, 14));
        ToggleButton teacher = new ToggleButton("Enseignant", ikon(Feather.AWARD, 14));
        student.getStyleClass().add("profile-btn");
        teacher.getStyleClass().add("profile-btn");
        student.setToggleGroup(profile);
        teacher.setToggleGroup(profile);
        student.setSelected(true);
        profile.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null && a != null) a.setSelected(true);
        });

        TextField id = new TextField();
        id.setPromptText("ex. 22-GL-0457");
        id.getStyleClass().add("bare-input");
        teacher.selectedProperty().addListener((o, a, b) ->
                id.setPromptText(b ? "ex. ENS-TRAORE-04" : "ex. 22-GL-0457"));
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

        Button enter = iconButton("Entrer dans mon campus", Feather.ARROW_RIGHT, 15, () -> {
            if (!context.auth().authenticate(context.state(), id.getText(), hidden.getText(), teacher.isSelected())) {
                error.setText("Saisis ton identifiant et ton mot de passe.");
                error.setVisible(true);
                return;
            }
            nav.go(AppConfig.ROUTE_ACCUEIL);
        }, "btn-primary");
        enter.setContentDisplay(ContentDisplay.RIGHT);
        enter.setMaxWidth(Double.MAX_VALUE);
        enter.setMinHeight(42);
        enter.setDefaultButton(true);

        Button helpBtn = button("Mot de passe oublié ?", () ->
                Modals.info(id.getScene().getWindow(), context, "Activation & mot de passe",
                        "Tes accès (matricule universitaire ou identifiant enseignant) sont générés par la scolarité de ton établissement.\n\nEn cas d'oubli, rapproche-toi du secrétariat pédagogique pour réinitialiser ton mot de passe."),
                "lien-btn");

        HBox firstTime = row(6,
                text("Une première fois ici ?", "petit"),
                text("Tes accès sont fournis par ton université.", "petit", "fort"),
                space(),
                helpBtn);

        Label terms = text("En continuant, tu acceptes les conditions d’utilisation.", "petit");
        terms.setMaxWidth(Double.MAX_VALUE);
        terms.setAlignment(Pos.CENTER);

        VBox right = box(8, "sable",
                vspace(),
                text("Ravi de te retrouver", "titre"),
                text("Connecte-toi avec ton identifiant universitaire.", "petit"),
                text("TON PROFIL", "micro"),
                row(12, grow(student), grow(teacher)),
                text("Identifiant universitaire", "fort"),
                idWrap,
                text("Mot de passe", "fort"),
                passWrap,
                firstTime,
                error,
                enter,
                terms,
                vspace(),
                text("Besoin d’aide ? Contacte l’administration de ton établissement.", "petit"));
        right.setPadding(new Insets(18, 34, 16, 34));
        right.setMinHeight(0);

        GridPane g = grid(2, 18, 0, List.of(left, right), new double[]{49, 51});
        g.setPadding(new Insets(8, 24, 16, 24));
        RowConstraints r = new RowConstraints();
        r.setPercentHeight(100);
        g.getRowConstraints().add(r);
        return g;
    }
}
