package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.Sujet;
import com.example.wybc.repository.ChatRepository;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class Modals {
    private Modals() {}

    private static <T> Dialog<T> dialog(Window owner, AppContext context, String title, Node content) {
        Dialog<T> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle(title);
        d.setHeaderText(null);
        d.getDialogPane().setContent(content);
        d.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        if (context != null && context.state().isDarkMode()) {
            d.getDialogPane().getStyleClass().add("dark");
        }
        return d;
    }

    private static boolean confirm(Window owner, AppContext context, String title, Node content, BooleanSupplier valid) {
        Dialog<ButtonType> d = dialog(owner, context, title, content);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (!valid.getAsBoolean()) e.consume();
        });
        return d.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    public static void info(Window owner, AppContext context, String title, String message) {
        VBox box = box(8, "", text(title, "h2"), text(message));
        box.setPrefWidth(420);
        Dialog<ButtonType> d = dialog(owner, context, title, box);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    public static void openProfileSettings(Window owner, AppContext context, Navigator nav) {
        var state = context.state();
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle("Paramètres du profil");
        d.setHeaderText(null);
        d.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        if (state.isDarkMode()) d.getDialogPane().getStyleClass().add("dark");

        HBox header = row(12,
                badge(state.userInitials(), "avatar"),
                grow(box(2, "", text(state.userName(), "h2"), text(state.userRole(), "petit"))),
                badge(state.isProf() ? "ENSEIGNANT" : "ÉTUDIANT", "pill"));

        ToggleGroup themeGroup = new ToggleGroup();
        ToggleButton lightBtn = new ToggleButton("Mode Clair", ikon(Feather.SUN, 14));
        ToggleButton darkBtn = new ToggleButton("Mode Sombre", ikon(Feather.MOON, 14));
        lightBtn.getStyleClass().add("profile-btn");
        darkBtn.getStyleClass().add("profile-btn");
        lightBtn.setToggleGroup(themeGroup);
        darkBtn.setToggleGroup(themeGroup);
        if (state.isDarkMode()) darkBtn.setSelected(true);
        else lightBtn.setSelected(true);

        themeGroup.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null && a != null) {
                a.setSelected(true);
                return;
            }
            boolean dark = b == darkBtn;
            d.getDialogPane().getStyleClass().remove("dark");
            if (dark) d.getDialogPane().getStyleClass().add("dark");
            nav.setDarkMode(dark);
        });

        VBox themeCard = box(8, "carte",
                text("Apparence", "micro"),
                text("Choisis entre le thème clair (Ivoire) et le thème sombre (Vert nuit).", "petit"),
                row(10, grow(lightBtn), grow(darkBtn)));

        Button netBtn = iconButton(
                state.isOnlineMode() ? "En ligne · Internet actif" : "Mode local · Wi-Fi « WhyBC-Salle »",
                state.isOnlineMode() ? Feather.WIFI : Feather.WIFI_OFF,
                14,
                () -> {});
        netBtn.setMaxWidth(Double.MAX_VALUE);
        netBtn.setDisable(true);
        netBtn.setOnAction(e -> {
            nav.toggleOnlineMode();
            boolean online = state.isOnlineMode();
            netBtn.setText(online ? "En ligne · Internet actif" : "Mode local · Wi-Fi « WhyBC-Salle »");
            netBtn.setGraphic(ikon(online ? Feather.WIFI : Feather.WIFI_OFF, 14));
        });

        VBox networkCard = box(8, "carte",
                text("Connexion et synchronisation", "micro"),
                netBtn);

        Button logoutBtn = iconButton("Se déconnecter", Feather.LOG_OUT, 14, () -> {
            d.close();
            nav.logout();
        });
        logoutBtn.setMaxWidth(Double.MAX_VALUE);

        VBox content = box(12, "", header, divider("divider-clair"), themeCard, networkCard, logoutBtn);
        content.setPrefWidth(440);
        d.getDialogPane().setContent(content);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    public static void openSujet(Window owner, AppContext context, Sujet initial, Navigator nav, Runnable onChanged) {
        if (context.state().isProf()) {
            publierSujet(owner, context, initial, onChanged);
            return;
        }
        final Sujet[] current = {initial};

        Label badgeMeta = badge(current[0].matiere().toUpperCase() + " · " + current[0].niveau() + " · " + current[0].annee(), "pill");
        Label authorLbl = text("Publié par " + current[0].auteur() + " · " + current[0].telechargements() + " téléchargements", "petit");

        VBox previewCard = box(6, "carte",
                text("Aperçu", "micro"),
                text(current[0].apercu()));

        VBox files = box(6, "sable",
                row(8, ikon(Feather.FILE_TEXT, 14), text("Sujet :", "fort"), space(),
                        text(current[0].sujet() ? (current[0].fichierSujet().isBlank() ? "Document prêt (hors ligne)" : current[0].fichierSujet()) : "Non inclus", "petit")),
                divider("divider-clair"),
                row(8, ikon(Feather.CHECK_CIRCLE, 14), text("Corrigé officiel :", "fort"), space(),
                        text(current[0].corrige() ? (current[0].fichierCorrige().isBlank() ? "Corrigé prêt (hors ligne)" : current[0].fichierCorrige()) : "Pas encore publié", "petit")));

        Button downloadBtn = iconButton(
                current[0].telecharge() ? "Sujet téléchargé" : "Télécharger hors ligne",
                current[0].telecharge() ? Feather.CHECK_CIRCLE : Feather.DOWNLOAD,
                13,
                () -> {},
                current[0].telecharge() ? "sauge" : "button");

        downloadBtn.setOnAction(e -> {
            if (!current[0].telecharge()) {
                current[0] = context.sujets().markDownloaded(current[0]);
                downloadBtn.setText("Sujet téléchargé");
                downloadBtn.setGraphic(ikon(Feather.CHECK_CIRCLE, 13));
                downloadBtn.getStyleClass().add("sauge");
                authorLbl.setText("Publié par " + current[0].auteur() + " · " + current[0].telechargements() + " téléchargements");
                onChanged.run();
            }
        });

        Button corrigeBtn = iconButton("Voir corrigé", Feather.CHECK_CIRCLE, 13, () ->
                PdfViewer.open(owner, current[0].fichierCorrige()));
        corrigeBtn.setDisable(!current[0].corrige());

        Button shareBtn = iconButton("Partager", Feather.SHARE_2, 13, () ->
                shareSujetModal(owner, context, current[0], nav));

        Button readBtn = iconButton("Lire le PDF", Feather.FILE_TEXT, 13, () ->
                PdfViewer.open(owner, current[0].fichierSujet()), "btn-primary");

        VBox content = box(10, "",
                row(8, badgeMeta, space(), badge(current[0].type(), "pill", "sauge")),
                text(current[0].titre(), "h2"),
                authorLbl,
                previewCard,
                files);
        if (!current[0].consigne().isBlank()) {
            content.getChildren().add(box(3, "carte", text("Consignes", "micro"), text(current[0].consigne(), "petit")));
        }
        content.getChildren().add(row(8, downloadBtn, corrigeBtn, shareBtn, space(), readBtn));
        content.setPrefWidth(560);

        Dialog<ButtonType> d = dialog(owner, context, current[0].titre(), content);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    private static void shareSujetModal(Window owner, AppContext context, Sujet sujet, Navigator nav) {
        var targets = context.chats().filterConversations("", "Toutes", context.state().isProf());
        var targetCombo = new ComboBox<String>();
        targetCombo.getItems().addAll(targets);
        if (!targets.isEmpty()) targetCombo.setValue(targets.get(0));
        targetCombo.setMaxWidth(Double.MAX_VALUE);

        TextField note = new TextField();
        note.setPromptText("Ajouter un message (ex. Voici le sujet pour réviser !)");

        VBox box = box(10, "",
                text("Partager dans une discussion", "h2"),
                text("Sujet : " + sujet.titre() + " (" + sujet.niveau() + " · " + sujet.annee() + ")", "petit"),
                text("Destination", "fort"),
                targetCombo,
                text("Message d'accompagnement", "fort"),
                note);
        box.setPrefWidth(420);

        if (confirm(owner, context, "Partager le sujet", box, () -> targetCombo.getValue() != null)) {
            String target = targetCombo.getValue();
            context.chats().shareSubject(context.state(), target, sujet, note.getText());
            if (nav != null) nav.openDiscussion(target);
        }
    }

    public static void nouvelleDiscussion(Window owner, AppContext context, Navigator nav) {
        TextField nom = new TextField();
        nom.setPromptText("Nom du contact ou du groupe");
        CheckBox groupe = new CheckBox("Discussion de groupe");
        if (confirm(owner, context, "Nouvelle discussion", box(10, "", nom, groupe), () -> !nom.getText().isBlank())) {
            String name = nom.getText().strip();
            context.chats().startConversation(name, groupe.isSelected()
                    ? com.example.wybc.repository.ChatRepository.Category.GROUPE
                    : com.example.wybc.repository.ChatRepository.Category.PRIVEE);
            nav.openDiscussion(name);
        }
    }

    public static void creerCompte(Window owner, AppContext context) {
        TextField prenom = champ("Ex. Awa");
        TextField nom = champ("Ex. Koné");
        TextField id = champ("Matricule ou e-mail universitaire");
        javafx.scene.control.PasswordField mdp = new javafx.scene.control.PasswordField();
        mdp.setPromptText("8 caractères minimum");
        javafx.scene.control.PasswordField confirmation = new javafx.scene.control.PasswordField();
        confirmation.setPromptText("Saisis-le à nouveau");
        ComboBox<String> profil = new ComboBox<>();
        profil.getItems().addAll("Étudiant", "Enseignant");
        profil.setValue("Étudiant");
        ComboBox<String> niveau = new ComboBox<>();
        niveau.getItems().addAll("L1", "L2", "L3", "M1", "M2");
        niveau.setPromptText("Choisir");
        niveau.disableProperty().bind(profil.valueProperty().isEqualTo("Enseignant"));
        profil.setMaxWidth(Double.MAX_VALUE);
        niveau.setMaxWidth(Double.MAX_VALUE);
        Label erreur = text("", "erreur");

        VBox form = box(14, "",
                box(2, "", text("Créer un compte", "h2"), text("Tous les champs sont obligatoires.", "petit")),
                text("Identité", "fort"), divider("divider-clair"),
                grid(2, 12, 0, List.of(saisie("Prénom", prenom), saisie("Nom", nom)), null),
                grid(2, 12, 0, List.of(saisie("Profil", profil), saisie("Niveau", niveau)), null),
                text("Accès", "fort"), divider("divider-clair"),
                saisie("Identifiant", id),
                grid(2, 12, 0, List.of(saisie("Mot de passe", mdp), saisie("Confirmation", confirmation)), null),
                erreur);
        form.setPrefWidth(520);

        Dialog<ButtonType> d = dialog(owner, context, "Créer un compte", form);
        ButtonType creer = new ButtonType("Créer mon compte", ButtonBar.ButtonData.OK_DONE);
        ButtonType annuler = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().addAll(creer, annuler);
        Button ok = (Button) d.getDialogPane().lookupButton(creer);
        ok.getStyleClass().add("btn-primary");
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            boolean prof = "Enseignant".equals(profil.getValue());
            String message;
            if (prenom.getText().isBlank() || nom.getText().isBlank() || id.getText().isBlank()) {
                message = "Renseigne ton prénom, ton nom et ton identifiant.";
            } else if (!prof && niveau.getValue() == null) {
                message = "Choisis ton niveau.";
            } else if (!mdp.getText().equals(confirmation.getText())) {
                message = "Les deux mots de passe sont différents.";
            } else {
                message = context.auth().register(prenom.getText().strip() + " " + nom.getText().strip(),
                        id.getText(), mdp.getText(), prof, prof ? "" : niveau.getValue());
            }
            if (message != null) {
                erreur.setText(message);
                e.consume();
            }
        });
        if (d.showAndWait().filter(b -> b == creer).isPresent()) {
            info(owner, context, "Compte créé", "Ton compte est prêt. Connecte-toi avec ton identifiant et ton mot de passe.");
        }
    }

    private static TextField champ(String invite) {
        TextField t = new TextField();
        t.setPromptText(invite);
        return t;
    }

    private static VBox saisie(String libelle, javafx.scene.control.Control control) {
        return box(4, "", text(libelle, "petit", "fort"), control);
    }

    public static void creerGroupe(Window owner, AppContext context, Navigator nav, Runnable onCreated) {
        TextField name = new TextField();
        name.setPromptText("Nom du groupe (unique)");
        var type = combo("Projet", "Révision", "Classe");
        type.setMaxWidth(Double.MAX_VALUE);

        List<CheckBox> memberChecks = new ArrayList<>();
        VBox membersList = box(4, "");
        for (String contact : context.groupes().availableContacts()) {
            CheckBox cb = new CheckBox(contact);
            memberChecks.add(cb);
            membersList.getChildren().add(cb);
        }
        ScrollPane membersScroll = scroll(membersList);
        membersScroll.setPrefHeight(125);

        Label countLbl = text("1 membre (toi)", "petit", "fort");
        for (CheckBox cb : memberChecks) {
            cb.selectedProperty().addListener((o, a, b) -> {
                long selected = memberChecks.stream().filter(CheckBox::isSelected).count();
                countLbl.setText((selected + 1) + " membre(s) au total");
            });
        }

        Label err = text("", "erreur");
        err.setVisible(false);
        err.managedProperty().bind(err.visibleProperty());

        VBox form = box(10, "",
                text("Créer un nouvel espace", "h2"),
                text("Nom du groupe", "fort"), name,
                text("Catégorie", "fort"), type,
                row(8, text("Ajouter des membres", "fort"), space(), countLbl),
                box(4, "carte", membersScroll),
                err);
        form.setPrefWidth(420);

        if (confirm(owner, context, "Créer un groupe", form, () -> {
            List<String> selected = memberChecks.stream()
                    .filter(CheckBox::isSelected)
                    .map(CheckBox::getText)
                    .toList();
            Optional<String> validationError = context.groupes().create(name.getText(), type.getValue(), selected);
            if (validationError.isPresent()) {
                err.setText(validationError.get());
                err.setVisible(true);
                return false;
            }
            String groupName = name.getText().strip();
            var cat = type.getValue().equals("Classe") ? ChatRepository.Category.CLASSE : ChatRepository.Category.GROUPE;
            context.chats().startConversation(groupName, cat);
            context.chats().addSystemMessage(groupName, context.state().userName() + " a créé le groupe");
            if (!selected.isEmpty()) {
                context.chats().addSystemMessage(groupName, context.state().userName() + " a ajouté " + String.join(", ", selected));
            }
            return true;
        })) {
            onCreated.run();
            if (nav != null) nav.openDiscussion(name.getText().strip());
        }
    }

    public static void publierSujet(Window owner, AppContext context, Sujet old, Runnable onSaved) {
        TextField title = new TextField(old == null ? "" : old.titre());
        title.setPromptText("ex. Programmation orientée objet");

        var subject = combo("Informatique", "Mathématiques", "Physique", "Génie logiciel", "Réseaux");
        var level = combo("L1", "L2", "L3");
        var year = combo("2026", "2025", "2024", "2023", "2022");
        var targetClass = combo(java.util.stream.Stream.concat(context.groupes().filterByType("Classe").stream().map(g -> g.nom()), java.util.stream.Stream.of("Aucune notification")).toArray(String[]::new));
        subject.setMaxWidth(Double.MAX_VALUE);
        level.setMaxWidth(Double.MAX_VALUE);
        year.setMaxWidth(Double.MAX_VALUE);
        targetClass.setMaxWidth(Double.MAX_VALUE);

        CheckBox paper = new CheckBox("Inclure le sujet");
        CheckBox answer = new CheckBox("Inclure la correction officielle");
        paper.setSelected(old == null || old.sujet());
        answer.setSelected(old != null && old.corrige());

        CheckBox notifyClass = new CheckBox("Notifier la classe dans la discussion");
        notifyClass.setSelected(true);

        String[] sujetFile = {old == null ? "" : old.fichierSujet()};
        String[] corrigeFile = {old == null ? "" : old.fichierCorrige()};

        Label sujetFileLbl = text(sujetFile[0].isBlank() ? "Aucun fichier joint" : sujetFile[0], "petit");
        Label corrigeFileLbl = text(corrigeFile[0].isBlank() ? "Aucun fichier joint" : corrigeFile[0], "petit");

        Button pickSujet = iconButton("Joindre le sujet…", Feather.PAPERCLIP, 13, () -> {
            File f = chooseDoc(owner, "Choisir le document du sujet");
            if (f != null) {
                sujetFile[0] = f.getAbsolutePath();
                sujetFileLbl.setText(f.getName());
                paper.setSelected(true);
            }
        });
        Button pickCorrige = iconButton("Joindre le corrigé…", Feather.PAPERCLIP, 13, () -> {
            File f = chooseDoc(owner, "Choisir le fichier de correction");
            if (f != null) {
                corrigeFile[0] = f.getAbsolutePath();
                corrigeFileLbl.setText(f.getName());
                answer.setSelected(true);
            }
        });

        TextField consigne = new TextField(old == null ? "" : old.consigne());
        consigne.setPromptText("Consignes ou remarques pour les étudiants (optionnel)");

        if (old != null) {
            if (!subject.getItems().contains(old.matiere())) subject.getItems().add(old.matiere());
            subject.setValue(old.matiere());
            level.setValue(old.niveau());
            year.setValue("" + old.annee());
        }

        Label error = text("", "erreur");
        error.setVisible(false);
        error.managedProperty().bind(error.visibleProperty());

        VBox sujetCard = box(6, "carte",
                row(10, paper, space(), pickSujet),
                sujetFileLbl);
        VBox corrigeCard = box(6, "carte",
                row(10, answer, space(), pickCorrige),
                corrigeFileLbl);

        VBox form = box(9, "",
                text(old == null ? "Publier un nouveau sujet" : "Modifier la publication", "h2"),
                text("Renseigne le sujet, sa correction officielle et les pièces jointes.", "petit"),
                text("Titre du sujet *", "fort"),
                title,
                grid(3, 10, 4, List.of(
                        box(4, "", text("Matière", "micro"), subject),
                        box(4, "", text("Niveau", "micro"), level),
                        box(4, "", text("Année", "micro"), year)), null),
                text("Documents associés", "fort"),
                sujetCard,
                corrigeCard,
                row(10, notifyClass, space(), targetClass),
                text("Consignes (optionnel)", "fort"),
                consigne,
                error);
        form.setPrefWidth(540);

        Dialog<ButtonType> d = dialog(owner, context, old == null ? "Nouvelle publication" : "Modifier le sujet", form);
        ButtonType publishType = new ButtonType(old == null ? "Publier maintenant" : "Enregistrer", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(publishType, ButtonType.CANCEL);
        Button okBtn = (Button) d.getDialogPane().lookupButton(publishType);
        okBtn.getStyleClass().add("or");
        okBtn.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (title.getText().isBlank()) {
                error.setText("Saisis le titre du sujet avant de publier.");
                error.setVisible(true);
                e.consume();
            } else if (!paper.isSelected() && !answer.isSelected()) {
                error.setText("Coche au moins le sujet ou la correction officielle.");
                error.setVisible(true);
                e.consume();
            }
        });

        if (d.showAndWait().filter(b -> b == publishType).isPresent()) {
            var s = new Sujet(
                    title.getText().strip(),
                    subject.getValue(),
                    level.getValue(),
                    Integer.parseInt(year.getValue()),
                    paper.isSelected(),
                    answer.isSelected(),
                    paper.isSelected() ? sujetFile[0] : "",
                    answer.isSelected() ? corrigeFile[0] : "",
                    consigne.getText().strip());
            context.sujets().save(context.state(), old, s);
            if (notifyClass.isSelected() && !"Aucune notification".equals(targetClass.getValue())) {
                String msg = s.corrige() && !s.sujet()
                        ? "Le corrigé est disponible : " + s.titre()
                        : s.corrige()
                        ? "Nouveau sujet + corrigé disponibles : " + s.titre()
                        : "Nouveau sujet publié : " + s.titre();
                context.chats().shareSubject(context.state(), targetClass.getValue(), s, msg);
                context.state().setTeacherBanner(context.state().teacherBanner() + " · Classe notifiée");
            }
            onSaved.run();
        }
    }

    private static File chooseDoc(Window owner, String dialogTitle) {
        FileChooser fc = new FileChooser();
        fc.setTitle(dialogTitle);
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Documents PDF", "*.pdf"));
        return fc.showOpenDialog(owner);
    }
}
