package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.db.Database;
import com.example.wybc.model.Contact;
import com.example.wybc.model.Conversation;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.Sujet;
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

        VBox networkCard = box(8, "carte",
                text("Connexion et synchronisation", "micro"),
                text("Les données sont enregistrées dans PostgreSQL. Le WebSocket accélère seulement l'actualisation des discussions.", "petit"));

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

    public static void openSujet(Window owner, AppContext context, Sujet s, Navigator nav, Runnable onChanged) {
        if (context.state().isProf()) {
            publierSujet(owner, context, s, onChanged);
            return;
        }
        Button favori = iconButton(s.telecharge() ? "Retirer des favoris" : "Ajouter aux favoris",
                Feather.STAR, 13, () -> {});
        Button corrige = iconButton("Voir corrigé", Feather.CHECK_CIRCLE, 13,
                () -> PdfViewer.open(owner, context.sujets().telecharger(s, true).toFile()));
        corrige.setDisable(!s.corrige());
        Button partager = iconButton("Partager", Feather.SHARE_2, 13, () -> partager(owner, context, s, nav));
        Button lire = iconButton("Lire le PDF", Feather.FILE_TEXT, 13,
                () -> PdfViewer.open(owner, context.sujets().telecharger(s, false).toFile()), "btn-primary");
        lire.setDisable(!s.sujet());

        VBox content = box(10, "",
                row(8, badge(s.matiere() + " · " + s.niveau() + " · " + s.annee(), "pill"), space(),
                        badge(s.type(), "pill", "sauge")),
                text(s.titre(), "h2"),
                text("Publié par " + s.auteur(), "petit"));
        if (!s.consigne().isBlank()) {
            content.getChildren().add(box(3, "carte", text("Consignes", "micro"), text(s.consigne(), "petit")));
        }
        content.getChildren().add(row(8, favori, corrige, partager, space(), lire));
        content.setPrefWidth(560);

        Dialog<ButtonType> d = dialog(owner, context, s.titre(), content);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        favori.setOnAction(e -> {
            context.sujets().basculerFavori(s);
            d.close();
            javafx.application.Platform.runLater(onChanged);
        });
        d.showAndWait();
    }

    private static void partager(Window owner, AppContext context, Sujet sujet, Navigator nav) {
        ComboBox<Conversation> cible = new ComboBox<>();
        cible.getItems().addAll(context.chats().conversations());
        cible.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Conversation c) { return c == null ? "" : c.nom(); }
            @Override public Conversation fromString(String s) { return null; }
        });
        if (!cible.getItems().isEmpty()) cible.getSelectionModel().select(0);
        TextField note = new TextField();
        note.setPromptText("Message d'accompagnement");
        VBox contenu = box(10, "", text("Partager dans une discussion", "h2"), cible, note);
        contenu.setPrefWidth(420);
        if (confirm(owner, context, "Partager le sujet", contenu, () -> cible.getValue() != null)) {
            String reference = "Épreuve à consulter dans l'onglet Sujets : " + sujet.titre();
            context.chats().envoyer(cible.getValue().id(),
                    note.getText().isBlank() ? reference : note.getText().strip() + "\n" + reference, null);
            nav.openDiscussion(cible.getValue().id());
        }
    }

    public static void nouvelleDiscussion(Window owner, AppContext context, Navigator nav) {
        ComboBox<Contact> cible = new ComboBox<>();
        cible.getItems().addAll(context.chats().destinataires());
        cible.setPromptText("Choisir un contact");
        cible.setMaxWidth(Double.MAX_VALUE);
        VBox contenu = box(10, "", text("Discussion privée", "h2"),
                text("Tous les comptes activés (étudiants et enseignants) apparaissent ici.", "petit"), cible);
        contenu.setPrefWidth(420);
        if (confirm(owner, context, "Nouvelle discussion", contenu, () -> cible.getValue() != null)) {
            nav.openDiscussion(context.chats().discussionPrivee(cible.getValue().id()));
        }
    }

    public static void creerCompte(Window owner, AppContext context) {
        TextField id = champ("IIT-XXXX ou ENSXXX");
        TextField email = champ("Adresse e-mail");
        PasswordField mdp = new PasswordField();
        mdp.setPromptText("8+ caractères (lettre + chiffre ou symbole)");
        PasswordField confirmation = new PasswordField();
        Label erreur = text("", "erreur");
        VBox form = box(10, "", text("Activer mon compte", "h2"),
                text("Ton nom et ta classe viennent de la scolarité.", "petit"),
                saisie("Matricule ou code enseignant", id), saisie("E-mail", email),
                saisie("Mot de passe", mdp), saisie("Confirmation", confirmation), erreur);
        form.setPrefWidth(440);
        if (confirm(owner, context, "Activer mon compte", form, () -> {
            String message = mdp.getText().equals(confirmation.getText())
                    ? context.auth().activer(id.getText(), email.getText(), mdp.getText())
                    : "Les deux mots de passe sont différents.";
            erreur.setText(message == null ? "" : message);
            return message == null;
        })) {
            info(owner, context, "Compte activé", "Connecte-toi avec ton identifiant et ton mot de passe.");
        }
    }

    public static void configurerBase(Window owner, AppContext context, Runnable onSaved) {
        TextField url = champ("postgresql://user:pass@ep-...neon.tech/neondb?sslmode=require");
        url.setText(context.database().url());
        TextField user = champ("Laisse vide si inclus dans l'URL Neon");
        user.setText(context.database().user());
        PasswordField password = new PasswordField();
        password.setPromptText("Laisse vide si inclus dans l'URL Neon");
        Label statut = text("", "petit");
        Label erreur = text("", "erreur");

        Button tester = iconButton("Tester la connexion", Feather.CHECK_CIRCLE, 13, () -> {});
        tester.setOnAction(e -> {
            tester.setDisable(true);
            erreur.setText("");
            statut.setText("Connexion en cours…");
            String u = url.getText(), usr = user.getText(), pwd = password.getText();
            Thread t = new Thread(() -> {
                String ko = null;
                try {
                    Database.testerConnexion(u, usr, pwd);
                } catch (RuntimeException ex) {
                    ko = ex.getMessage();
                }
                String msg = ko;
                javafx.application.Platform.runLater(() -> {
                    tester.setDisable(false);
                    if (msg == null) {
                        statut.setText("Connexion réussie : la base WyBC est prête.");
                    } else {
                        statut.setText("");
                        erreur.setText(msg);
                    }
                });
            }, "test-bd");
            t.setDaemon(true);
            t.start();
        });

        VBox form = box(10, "",
                text("Connexion PostgreSQL / Neon", "h2"),
                text("Colle l'URL Neon (postgresql://... ou jdbc:postgresql://...) pour partager la même base entre tous les postes. "
                        + "Enregistré dans " + Database.fichierConfigurationUtilisateur() + ".", "petit"),
                saisie("URL de connexion", url),
                saisie("Utilisateur (optionnel si dans l'URL)", user),
                saisie("Mot de passe (optionnel si dans l'URL)", password),
                row(8, tester, grow(statut)),
                erreur);
        form.setPrefWidth(520);
        if (confirm(owner, context, "Configurer la base de données", form, () -> {
            try {
                Database.enregistrerConfigurationLocale(url.getText(), user.getText(), password.getText());
                context.rechargerBase();
                return true;
            } catch (DonneesException ex) {
                erreur.setText(ex.getMessage());
                return false;
            }
        })) {
            if (onSaved != null) onSaved.run();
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

    public static void creerGroupe(Window owner, AppContext context, Navigator nav) {
        TextField name = champ("Nom du groupe");
        var type = combo("Projet", "Révision");
        List<CheckBox> cases = new ArrayList<>();
        List<Contact> contacts = context.groupes().membresPossibles();
        VBox membres = box(4, "");
        for (Contact c : contacts) {
            CheckBox cb = new CheckBox(c.nom());
            cases.add(cb);
            membres.getChildren().add(cb);
        }
        ScrollPane defilement = scroll(membres);
        defilement.setPrefHeight(160);
        Label err = text("", "erreur");
        VBox form = box(10, "", text("Créer un groupe", "h2"), name, type,
                text("Membres", "fort"), defilement, err);
        form.setPrefWidth(420);
        java.util.UUID[] cree = {null};
        if (confirm(owner, context, "Créer un groupe", form, () -> {
            List<Contact> choisis = new ArrayList<>();
            for (int i = 0; i < cases.size(); i++) if (cases.get(i).isSelected()) choisis.add(contacts.get(i));
            try {
                cree[0] = context.groupes().creer(name.getText(), type.getValue(), choisis);
                return true;
            } catch (DonneesException e) {
                err.setText(e.getMessage());
                return false;
            }
        })) {
            nav.openDiscussion(cree[0]);
        }
    }

    public static void publierSujet(Window owner, AppContext context, Sujet old, Runnable onSaved) {
        TextField title = new TextField(old == null ? "" : old.titre());
        title.setPromptText("Titre de l'épreuve");
        var matiere = combo(context.sujets().matieres().toArray(String[]::new));
        matiere.setEditable(true);
        var level = combo("L1", "L2", "L3", "M1", "M2");
        int maintenant = java.time.Year.now().getValue();
        var year = combo(java.util.stream.IntStream.rangeClosed(0, 6)
                .mapToObj(i -> String.valueOf(maintenant - i)).toArray(String[]::new));
        ComboBox<Contact> classe = new ComboBox<>();
        classe.getItems().addAll(context.sujets().mesClasses());
        if (!classe.getItems().isEmpty()) classe.getSelectionModel().select(0);
        level.setValue("L2");
        if (old != null) {
            matiere.setValue(old.matiere());
            level.setValue(old.niveau());
            year.setValue("" + old.annee());
        }
        TextField consigne = new TextField(old == null ? "" : old.consigne());
        consigne.setPromptText("Consignes (optionnel)");
        CheckBox avecCorrige = new CheckBox("Inclure la correction");
        avecCorrige.setSelected(old != null && old.corrige());
        CheckBox notifier = new CheckBox("Annoncer dans le groupe de classe");
        notifier.setSelected(old == null);

        File[] sujet = {null};
        File[] corrige = {null};
        Label sujetLbl = text(old != null && old.sujet() ? old.fichierSujet() : "Aucun fichier joint", "petit");
        Label corrigeLbl = text(old != null && old.corrige() ? old.fichierCorrige() : "Aucun fichier joint", "petit");
        Button pickSujet = iconButton("Joindre le sujet…", Feather.PAPERCLIP, 13, () -> {
            File f = choisirPdf(owner);
            if (f != null) { sujet[0] = f; sujetLbl.setText(f.getName()); }
        });
        Button pickCorrige = iconButton("Joindre le corrigé…", Feather.PAPERCLIP, 13, () -> {
            File f = choisirPdf(owner);
            if (f != null) { corrige[0] = f; corrigeLbl.setText(f.getName()); avecCorrige.setSelected(true); }
        });
        Label error = text("", "erreur");

        VBox form = box(9, "",
                text(old == null ? "Publier une épreuve" : "Modifier l'épreuve", "h2"),
                text("Titre", "fort"), title,
                grid(3, 10, 4, List.of(
                        box(4, "", text("Matière", "micro"), matiere),
                        box(4, "", text("Niveau", "micro"), level),
                        box(4, "", text("Année", "micro"), year)), null),
                text("Classe autorisée", "fort"), classe,
                box(6, "carte", row(10, text("Sujet (obligatoire)", "fort"), space(), pickSujet), sujetLbl),
                box(6, "carte", row(10, avecCorrige, space(), pickCorrige), corrigeLbl),
                notifier, consigne, error);
        form.setPrefWidth(540);

        if (confirm(owner, context, old == null ? "Nouvelle publication" : "Modifier", form, () -> {
            String probleme = null;
            if (title.getText().isBlank()) probleme = "Saisis le titre.";
            else if (matiere.getEditor().getText().isBlank()) probleme = "Indique la matière.";
            else if (classe.getValue() == null) probleme = "Aucune classe ne t'est affectée.";
            else if (sujet[0] == null && (old == null || !old.sujet())) probleme = "Joins le PDF du sujet.";
            else if (avecCorrige.isSelected() && corrige[0] == null && (old == null || !old.corrige()))
                probleme = "Joins le PDF du corrigé.";
            if (probleme == null) {
                try {
                    context.sujets().publier(old == null ? "" : old.id(), title.getText().strip(),
                            matiere.getEditor().getText(), level.getValue(), Integer.parseInt(year.getValue()),
                            consigne.getText().strip(), copie(sujet[0]), avecCorrige.isSelected(),
                            copie(corrige[0]), classe.getValue().id());
                } catch (DonneesException | java.io.UncheckedIOException e) {
                    probleme = e.getMessage();
                }
            }
            error.setText(probleme == null ? "" : probleme);
            return probleme == null;
        })) {
            if (notifier.isSelected()) {
                context.chats().conversations().stream()
                        .filter(c -> c.type().equals("classe") && classe.getValue().nom().equals(c.nom()))
                        .findFirst()
                        .ifPresent(c -> context.chats().envoyer(c.id(), "Épreuve disponible : " + title.getText().strip(), null));
            }
            onSaved.run();
        }
    }

    private static File choisirPdf(Window owner) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Choisir un PDF");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documents PDF", "*.pdf"));
        return fc.showOpenDialog(owner);
    }

    /** Vérifie le PDF (signature, taille) avant de l'envoyer à la base. */
    private static java.nio.file.Path copie(File f) {
        if (f == null) return null;
        try {
            return com.example.wybc.util.Fichiers.copierVersBibliotheque(f).toPath();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e.getMessage(), e);
        }
    }
}
