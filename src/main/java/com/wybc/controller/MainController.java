package com.wybc.controller;

import com.wybc.model.Data;
import static com.wybc.view.Ui.*;

import java.util.*;
import javafx.animation.FadeTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.stage.*;
import javafx.util.Duration;

public class MainController {
    @FXML private BorderPane root;
    private boolean prof;
    private final Map<String, Integer> unread = new HashMap<>(Map.of("La promo L2 GL", 3));

    @FXML
    private void initialize() {
        if (Font.getFamilies().contains("Manrope")) root.setStyle("-fx-font-family:'Manrope';");
        login();
    }

    private void show(Node page) {
        root.setCenter(page);
        FadeTransition f = new FadeTransition(Duration.millis(160), page); f.setFromValue(0); f.setToValue(1); f.play();
    }

    private Label badge(String t, String style) {
        Label l = text(t, style); l.setWrapText(false); l.setMinWidth(Region.USE_PREF_SIZE); l.setAlignment(javafx.geometry.Pos.CENTER); return l;
    }

    private String initials(String name) {
        String[] w = name.split(" ");
        return w.length > 1 ? "" + w[0].charAt(0) + w[w.length - 1].charAt(0) : name.substring(0, 2).toUpperCase();
    }

    private HBox logo() { return row(10, badge("W", "logo"), text("WyBC", "h2")); }

    private void nav(String active) {
        HBox menu = row(6); menu.getStyleClass().add("menu"); menu.setMaxHeight(Region.USE_PREF_SIZE);
        for (String n : List.of("Accueil", "Discussions", "Sujets", "Groupes"))
            menu.getChildren().add(button(n, () -> go(n), n.equals(active) ? "vert" : "button"));
        String name = prof ? "Mme Traoré" : "Jordan";
        MenuButton account = new MenuButton(name + (prof ? "\nEnseignante" : "\nÉtudiant · L2"), badge(prof ? "MT" : "JD", "avatar"));
        MenuItem out = new MenuItem("Déconnexion"); out.setOnAction(e -> login()); account.getItems().add(out);
        HBox nav = row(12, logo(), space(), menu, space(), badge(prof ? "ENSEIGNANT" : "● En ligne", "pill"), account);
        nav.getStyleClass().add("entete");
        root.setTop(nav);
    }

    private void page(String active, Node... nodes) {
        nav(active);
        VBox body = box(22, "", nodes); body.setPadding(new Insets(14, 44, 30, 44));
        ScrollPane sp = new ScrollPane(body); sp.setFitToWidth(true);
        show(sp);
    }

    private void go(String name) {
        switch (name) {
            case "Sujets" -> sujets();
            case "Groupes" -> groupes("Tous");
            case "Discussions" -> discussions("La promo L2 GL");
            default -> { if (prof) enseignant(); else etudiant(); }
        }
    }

    private void login() {
        root.setTop(null);
        VBox left = box(18, "sombre", logo(), badge("CAMPUS CONNECTÉ", "tag"), text("La vie de campus,\nenfin réunie.", "titre"),
            text("Les bons sujets. Les bons groupes. Les bonnes personnes, même sans Internet."),
            box(8, "encart", text("01   BANQUE DE SUJETS", "or-texte"), text("Trouve un ancien sujet", "h2"), text("et ouvre-le en moins de 3 clics."), badge("L1 · L2 · L3", "tag")),
            text("●  Pensé pour les universités ivoiriennes"));
        ToggleGroup profile = new ToggleGroup();
        ToggleButton student = new ToggleButton("Étudiant"), teacher = new ToggleButton("Enseignant");
        student.setToggleGroup(profile); teacher.setToggleGroup(profile); student.setSelected(true);
        profile.selectedToggleProperty().addListener((o, a, b) -> { if (b == null) a.setSelected(true); });
        TextField id = new TextField(); id.setPromptText("ex. 22-GL-0457");
        PasswordField hidden = new PasswordField(); hidden.setPromptText("Mot de passe");
        TextField clear = new TextField(); clear.textProperty().bindBidirectional(hidden.textProperty());
        CheckBox reveal = new CheckBox("Afficher le mot de passe");
        clear.visibleProperty().bind(reveal.selectedProperty()); hidden.visibleProperty().bind(reveal.selectedProperty().not());
        Label error = text("", "fort");
        Button enter = button("Entrer dans mon campus", () -> {
            if (id.getText().isBlank() || hidden.getText().isBlank()) { error.setText("Saisis ton identifiant et ton mot de passe."); return; }
            prof = teacher.isSelected(); go("Accueil");
        }, "or");
        enter.setMaxWidth(Double.MAX_VALUE); enter.setDefaultButton(true);
        VBox right = box(14, "sable", text("Ravi de te retrouver", "titre"), text("Connecte-toi avec ton identifiant universitaire.", "petit"),
            row(10, student, teacher), text("Identifiant universitaire", "fort"), id,
            text("Mot de passe", "fort"), new StackPane(hidden, clear), reveal, error, enter,
            text("Tes accès sont fournis par ton université.", "petit"));
        left.setAlignment(javafx.geometry.Pos.CENTER_LEFT); right.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        GridPane g = grid(2, List.of(left, right)); g.setPadding(new Insets(36));
        RowConstraints r = new RowConstraints(); r.setPercentHeight(100); g.getRowConstraints().add(r);
        show(g);
    }

    private Region sujetRow(Data.Sujet s) {
        HBox h = row(14, badge("W", "vignette"), box(3, "", text(s.matiere().toUpperCase(), "petit"), text(s.titre(), "fort"),
            text(s.niveau() + " · " + s.annee(), "petit")), space(), text(s.type(), "pill", "sauge"),
            button(prof ? "Modifier" : "Ouvrir ↗", () -> { if (prof) publier(s); else info(s.titre(), s.type() + " · " + s.niveau() + " · " + s.annee() + "\nAucun fichier joint dans cette démonstration."); }));
        h.getStyleClass().add("carte"); return h;
    }

    private void etudiant() {
        var gl = Data.SUJETS.stream().filter(s -> s.niveau().equals("L2")).toList();
        VBox une = box(12, "sombre", text("À la une"), text("Sujets de niveau L2", "h2"),
            text(gl.size() + " ressources · " + gl.stream().filter(Data.Sujet::corrige).count() + " corrigés officiels"),
            text("Dernier ajout : " + gl.get(0).titre() + " · " + gl.get(0).annee()), button("Explorer les sujets", this::sujets, "or"));
        VBox classe = box(12, "sable", text("Tes espaces", "petit"), text("La promo L2 GL", "h2"), text("Classe · 28 membres"),
            text("Aminata : Quelqu’un a le sujet d’analyse numérique ?"), button("Ouvrir la discussion", () -> discussions("La promo L2 GL"), "vert"));
        String date = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)).toUpperCase();
        List<VBox> cards = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            var d = gl.get(i);
            VBox c = box(8, "carte", badge("0" + (i + 1), "pill"), text(d.titre(), "h2"), text(d.niveau() + " · " + d.matiere() + " · " + d.annee(), "petit"), text(d.type().toUpperCase(), "fort"));
            c.setOnMouseClicked(e -> sujets()); c.setCursor(javafx.scene.Cursor.HAND); cards.add(c);
        }
        HBox top = row(10, box(8, "", badge("TON CAMPUS · " + date, "pill"), text("Bonjour Jordan,\non révise quoi aujourd’hui ?", "titre"),
            text("Retrouve tes groupes et reprends là où tu en étais.", "petit")), space(), button("Explorer les sujets ↗", this::sujets, "or"));
        page("Accueil", top, grid(2, List.of(une, classe)), row(10, text("Reprendre récemment", "h2"), space(), button("Voir tout →", this::sujets)), grid(3, cards));
    }

    private ComboBox<String> combo(String... values) {
        ComboBox<String> c = new ComboBox<>(); c.getItems().addAll(values); c.setValue(values[0]); return c;
    }

    private void sujets() {
        TextField search = new TextField(); search.setPromptText("Matière, mot-clé, année…");
        var level = combo("Tous les niveaux", "L1", "L2", "L3");
        var type = combo("Tous les types", "Sujet", "Corrigé");
        var year = combo("Toutes les années", "2026", "2025", "2024", "2023", "2022");
        var sort = combo("Plus récent", "Titre A → Z");
        Label count = text("", "pill"); VBox list = box(10, "");
        Runnable refresh = () -> {
            String q = search.getText().toLowerCase();
            Comparator<Data.Sujet> order = sort.getValue().startsWith("Titre")
                ? Comparator.comparing(Data.Sujet::titre, java.text.Collator.getInstance(Locale.FRENCH))
                : Comparator.comparingInt(Data.Sujet::annee).reversed();
            var found = Data.SUJETS.stream()
                .filter(s -> (s.titre() + " " + s.matiere() + " " + s.annee()).toLowerCase().contains(q))
                .filter(s -> level.getValue().startsWith("Tous") || s.niveau().equals(level.getValue()))
                .filter(s -> type.getValue().startsWith("Tous") || (type.getValue().equals("Sujet") ? s.sujet() : s.corrige()))
                .filter(s -> year.getValue().startsWith("Toutes") || String.valueOf(s.annee()).equals(year.getValue()))
                .sorted(order).toList();
            count.setText(found.size() + " résultat(s)");
            list.getChildren().setAll(found.stream().map(this::sujetRow).toList());
            if (found.isEmpty()) list.getChildren().add(text("Aucun document. Élargis les filtres.", "carte"));
        };
        search.textProperty().addListener((o, a, b) -> refresh.run());
        for (var c : List.of(level, type, year, sort)) c.setOnAction(e -> refresh.run());
        refresh.run();
        for (var c : List.of(level, type, year)) c.setMaxWidth(Double.MAX_VALUE);
        VBox side = box(10, "sable", text("Affiner la recherche", "h2"), text("NIVEAU", "petit"), level,
            text("TYPE DE DOCUMENT", "petit"), type, text("ANNÉE", "petit"), year);
        side.setPrefWidth(270); side.setMinWidth(250); side.setMaxHeight(Region.USE_PREF_SIZE);
        VBox results = grow(box(12, "", row(10, text("Sujets récents", "h2"), space(), sort), list));
        HBox both = new HBox(24, side, results);
        page("Sujets", badge("LA BIBLIOTHÈQUE", "pill"), text("Les sujets qui font\navancer.", "titre"),
            row(10, grow(search), count), both, text("Les documents récents apparaissent en premier.  ·  Assistant IA bientôt", "pill"));
    }

    private void groupes(String filter) {
        HBox filters = row(8);
        for (String f : List.of("Tous", "Classe", "Révision", "Projet")) {
            long n = Data.GROUPES.stream().filter(g -> f.equals("Tous") || g.type().equals(f)).count();
            filters.getChildren().add(button(f + "  " + n, () -> groupes(f), f.equals(filter) ? "vert" : "button"));
        }
        List<VBox> cards = Data.GROUPES.stream().filter(g -> filter.equals("Tous") || g.type().equals(filter))
            .map(g -> box(10, g.type().equals("Projet") ? "bande-or" : "bande-verte", text(g.type().toUpperCase(), "pill"), text(g.nom(), "h2"), text(g.detail(), "petit"),
                text(g.membres() + " membre(s)", "petit"), button("Ouvrir le groupe →", () -> discussions(g.nom())))).toList();
        page("Groupes", text("On travaille mieux ensemble.", "titre"),
            row(10, filters, space(), button("＋ Créer un groupe", this::creerGroupe, "or")), grid(3, cards),
            text("Le groupe de ta classe est créé automatiquement.", "petit"));
    }

    private void discussions(String current) {
        Data.CHATS.computeIfAbsent(current, k -> new ArrayList<>());
        unread.remove(current);
        VBox list = box(8, "sable", text("Tes conversations", "h2"));
        for (var chat : Data.CHATS.entrySet()) {
            String name = chat.getKey();
            var last = chat.getValue().isEmpty() ? "" : chat.getValue().get(chat.getValue().size() - 1)[1];
            Label preview = text(last, "petit"); preview.setWrapText(false);
            VBox info = box(2, "", text(name, "fort"), preview); info.setMinWidth(0); info.setPrefWidth(150);
            HBox item = row(10, badge(initials(name), "avatar"), info, space());
            if (unread.containsKey(name)) item.getChildren().add(badge("" + unread.get(name), "compteur"));
            item.getStyleClass().add("conversation"); if (name.equals(current)) item.getStyleClass().add("active");
            item.setOnMouseClicked(e -> discussions(name)); item.setCursor(javafx.scene.Cursor.HAND);
            list.getChildren().add(item);
        }
        list.setPrefWidth(300); list.setMinWidth(260);
        VBox messages = box(10, "");
        for (String[] m : Data.CHATS.get(current)) {
            boolean me = m[0].equals("Moi");
            Label bubble = text(m[1], "pill"); bubble.setMaxWidth(420);
            if (me) bubble.setStyle("-fx-background-color:#E9F0EA;");
            VBox v = box(3, "", text(m[0], "petit"), bubble);
            v.setAlignment(me ? javafx.geometry.Pos.TOP_RIGHT : javafx.geometry.Pos.TOP_LEFT); messages.getChildren().add(v);
        }
        ScrollPane scroll = new ScrollPane(messages); scroll.setFitToWidth(true); scroll.setPrefHeight(100);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        messages.heightProperty().addListener((o, a, b) -> scroll.setVvalue(1));
        TextField input = new TextField(); input.setPromptText("Écrire un message…");
        Runnable send = () -> { if (!input.getText().isBlank()) { Data.chat(current, "Moi", input.getText().strip()); discussions(current); } };
        input.setOnAction(e -> send.run());
        Button file = button("＋ Fichier", () -> {
            var f = new FileChooser().showOpenDialog(root.getScene().getWindow());
            if (f != null) { Data.chat(current, "Moi", "Fichier : " + f.getName()); discussions(current); }
        });
        VBox chat = grow(box(12, "carte", text(current, "h2"), text("Mode local · démonstration, aucun envoi réseau", "pill"),
            scroll, row(8, grow(input), file, button("Envoyer", send, "vert"))));
        nav("Discussions");
        HBox layout = row(16, list, chat); layout.setFillHeight(true); VBox.setVgrow(layout, Priority.ALWAYS);
        VBox view = box(14, "", text("Discussions", "titre"), layout); view.setPadding(new Insets(0, 44, 30, 44));
        show(view);
        input.requestFocus();
    }

    private void enseignant() {
        VBox hero = box(10, "sombre", text("Votre espace"), text("Les ressources font grandir la promo.", "h2"), text("L2 Génie logiciel"));
        VBox classes = box(10, "sable", text("Vos classes", "petit"), text("3 classes suivies", "h2"),
            text("L1 · Mathématiques — 32 étudiants"), text("L2 · Génie logiciel — 28 étudiants"), text("L3 · Informatique — 24 étudiants"));
        VBox pubs = box(10, "", text("Dernières publications", "h2"));
        Data.SUJETS.stream().limit(4).forEach(s -> pubs.getChildren().add(sujetRow(s)));
        page("Accueil", row(10, text("Bonjour Mme Traoré,\nvos classes avancent.", "titre"), space(),
            button("＋ Publier un sujet", () -> publier(null), "or")), grid(2, List.of(hero, classes)), pubs);
    }

    private <T> Dialog<T> dialog(String title, Node content) {
        Dialog<T> d = new Dialog<>(); d.initOwner(root.getScene().getWindow()); d.setTitle(title); d.setHeaderText(null);
        d.getDialogPane().setContent(content);
        d.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
        return d;
    }

    private boolean confirm(String title, Node content, java.util.function.BooleanSupplier valid) {
        Dialog<ButtonType> d = dialog(title, content);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> { if (!valid.getAsBoolean()) e.consume(); });
        return d.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    private void info(String title, String message) {
        Dialog<ButtonType> d = dialog(title, text(message));
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); d.showAndWait();
    }

    private void creerGroupe() {
        TextField name = new TextField(); name.setPromptText("Nom du groupe (unique)");
        var type = combo("Révision", "Projet");
        if (confirm("Créer un groupe", box(10, "", name, type),
                () -> !name.getText().isBlank() && Data.GROUPES.stream().noneMatch(g -> g.nom().equalsIgnoreCase(name.getText().strip())))) {
            Data.GROUPES.add(new Data.Groupe(name.getText().strip(), type.getValue(), "Nouveau groupe", 1));
            groupes("Tous");
        }
    }

    private void publier(Data.Sujet old) {
        TextField title = new TextField(old == null ? "" : old.titre()); title.setPromptText("Titre");
        var subject = combo("Informatique", "Mathématiques", "Physique");
        var level = combo("L1", "L2", "L3");
        var year = combo("2026", "2025", "2024", "2023", "2022");
        CheckBox paper = new CheckBox("Sujet"), answer = new CheckBox("Corrigé officiel"); paper.setSelected(true);
        if (old != null) {
            subject.setValue(old.matiere()); level.setValue(old.niveau()); year.setValue("" + old.annee());
            paper.setSelected(old.sujet()); answer.setSelected(old.corrige());
        }
        if (confirm("Publication", box(10, "", title, subject, level, year, paper, answer),
                () -> !title.getText().isBlank() && (paper.isSelected() || answer.isSelected()))) {
            var s = new Data.Sujet(title.getText().strip(), subject.getValue(), level.getValue(), Integer.parseInt(year.getValue()), paper.isSelected(), answer.isSelected());
            if (old == null) Data.SUJETS.add(0, s); else Data.SUJETS.set(Data.SUJETS.indexOf(old), s);
            enseignant();
        }
    }
}
