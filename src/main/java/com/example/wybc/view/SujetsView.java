package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import com.example.wybc.model.Sujet;
import com.example.wybc.util.Formatters;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.List;

public final class SujetsView {
    private SujetsView() {}

    public static Node build(Window owner, AppContext context, Navigator nav) {
        TextField search = new TextField();
        search.setPromptText("Matière, mot-clé, année, enseignant…");
        search.getStyleClass().add("bare-input");

        Label count = badge("", "pill-ivoire");
        HBox searchBar = row(10, ikon(Feather.SEARCH, 15, "ikon-muted"), grow(search), count);
        searchBar.getStyleClass().add("input-shell");
        bindFocus(searchBar, search);

        String[] selectedLevel = {"Tous les niveaux"};
        String[] selectedType = {"Tous"};
        String[] selectedYear = {"Toutes"};
        boolean[] cardViewMode = {true};
        var sort = combo("Plus récent", "Titre (A-Z)");

        VBox cardsList = box(8, "");
        cardsList.setPadding(new Insets(2, 4, 2, 0));
        ScrollPane cardsScroll = scroll(cardsList);

        TableView<Sujet> table = createTable(owner, context, nav);
        table.setMinHeight(240);
        VBox.setVgrow(table, Priority.ALWAYS);

        StackPane resultsHost = new StackPane(cardsScroll);
        resultsHost.setMinHeight(0);
        VBox.setVgrow(resultsHost, Priority.ALWAYS);

        Button cardsModeBtn = iconButton("Cartes", Feather.LIST, 13, () -> {});
        Button tableModeBtn = iconButton("Tableau", Feather.GRID, 13, () -> {});
        cardsModeBtn.getStyleClass().addAll("chip-btn", "vert");
        tableModeBtn.getStyleClass().add("chip-btn");

        List<HBox> levelRows = new ArrayList<>();
        List<Button> typeChips = new ArrayList<>();
        List<Button> yearChips = new ArrayList<>();

        Runnable refresh = () -> {
            var found = context.sujets().search(
                    search.getText(),
                    selectedLevel[0],
                    selectedType[0],
                    selectedYear[0],
                    sort.getValue().startsWith("Titre"));
            count.setText(Formatters.resultCount(found.size()));
            table.getItems().setAll(found);
            cardsList.getChildren().setAll(found.stream()
                    .map(s -> sujetCard(owner, context, nav, s))
                    .toList());
            if (found.isEmpty()) {
                cardsList.getChildren().add(text("Aucun document trouvé. Élargis tes filtres.", "carte"));
            }
        };

        cardsModeBtn.setOnAction(e -> {
            cardViewMode[0] = true;
            cardsModeBtn.getStyleClass().add("vert");
            tableModeBtn.getStyleClass().remove("vert");
            resultsHost.getChildren().setAll(cardsScroll);
        });
        tableModeBtn.setOnAction(e -> {
            cardViewMode[0] = false;
            tableModeBtn.getStyleClass().add("vert");
            cardsModeBtn.getStyleClass().remove("vert");
            resultsHost.getChildren().setAll(table);
            table.refresh();
        });

        VBox levelGroup = box(2, "");
        for (String[] opt : List.of(
                new String[]{"Tous les niveaux", "Tous les niveaux"},
                new String[]{"L1", "Licence 1"},
                new String[]{"L2", "Licence 2"},
                new String[]{"L3", "Licence 3"},
                new String[]{"M1", "Master 1"},
                new String[]{"M2", "Master 2"})) {
            Circle dot = new Circle(5, opt[0].equals(selectedLevel[0])
                    ? Color.web(AppConfig.COLOR_OR)
                    : Color.web(AppConfig.COLOR_PUCE_INACTIVE));
            Label lbl = text(opt[1], opt[0].equals(selectedLevel[0]) ? "fort" : "");
            HBox rowItem = row(10, dot, lbl);
            rowItem.getStyleClass().add("radio-row");
            rowItem.setPadding(new Insets(5, 10, 5, 10));
            if (opt[0].equals(selectedLevel[0])) rowItem.getStyleClass().add("active");
            rowItem.setUserData(opt[0]);
            rowItem.setOnMouseClicked(e -> {
                selectedLevel[0] = opt[0];
                updateLevelRows(levelRows, selectedLevel[0]);
                refresh.run();
            });
            levelRows.add(rowItem);
            levelGroup.getChildren().add(rowItem);
        }

        HBox typeGroup = row(6);
        for (String t : List.of("Tous", "Sujet", "Corrigé")) {
            Button b = button(t, () -> {
                selectedType[0] = t;
                updateChips(typeChips, selectedType[0]);
                refresh.run();
            }, "chip-btn");
            if (t.equals(selectedType[0])) b.getStyleClass().add("vert");
            typeChips.add(b);
            typeGroup.getChildren().add(b);
        }

        FlowPane yearGroup = new FlowPane(6, 6);
        int anneeCourante = java.time.Year.now().getValue();
        List<String> annees = new ArrayList<>();
        annees.add("Toutes");
        for (int i = 0; i < 5; i++) annees.add(String.valueOf(anneeCourante - i));
        for (String y : annees) {
            Button b = button(y, () -> {
                selectedYear[0] = y;
                updateChips(yearChips, selectedYear[0]);
                refresh.run();
            }, "chip-btn");
            if (y.equals(selectedYear[0])) b.getStyleClass().add("vert");
            yearChips.add(b);
            yearGroup.getChildren().add(b);
        }

        Button resetBtn = iconButton("Réinitialiser", Feather.ROTATE_CCW, 12, () -> {
            search.clear();
            selectedLevel[0] = "Tous les niveaux";
            selectedType[0] = "Tous";
            selectedYear[0] = "Toutes";
            sort.setValue("Plus récent");
            updateLevelRows(levelRows, selectedLevel[0]);
            updateChips(typeChips, selectedType[0]);
            updateChips(yearChips, selectedYear[0]);
            refresh.run();
        }, "lien-btn");

        search.textProperty().addListener((o, a, b) -> refresh.run());
        sort.setOnAction(e -> refresh.run());
        refresh.run();

        VBox sideContent = box(8, "sable",
                row(8, ikon(Feather.SLIDERS, 14), text("Affiner", "h3"), space(), resetBtn),
                text("Niveau", "micro"), levelGroup,
                text("Type", "micro"), typeGroup,
                text("Année", "micro"), yearGroup);
        sideContent.setPadding(new Insets(14, 14, 14, 14));

        ScrollPane sideScroll = scroll(sideContent);
        sideScroll.setMinWidth(195);
        sideScroll.setPrefWidth(240);
        sideScroll.setMaxWidth(340);

        VBox results = grow(box(8, "",
                row(8, text("Sujets récents", "h2"), space(), cardsModeBtn, tableModeBtn, sort),
                resultsHost));
        results.setPadding(new Insets(0, 0, 0, 12));
        results.setMinWidth(0);
        results.setMinHeight(0);

        SplitPane both = new SplitPane(sideScroll, results);
        both.getStyleClass().add("inner-split");
        SplitPane.setResizableWithParent(sideScroll, false);
        both.setMinWidth(0);
        both.setMinHeight(0);
        javafx.application.Platform.runLater(() -> both.setDividerPositions(0.24));
        VBox.setVgrow(both, Priority.ALWAYS);

        HBox top = row(16,
                grow(box(2, "",
                        
                        text("Sujets", "titre"),
                        text("Retrouve les documents par matière, niveau et année, puis consulte ou partage leur référence.", "petit"))));
        if (context.state().isProf()) {
            top.getChildren().add(iconButton("Publier un sujet", Feather.PLUS, 14,
                    () -> Modals.publierSujet(owner, context, null, () -> nav.go(AppConfig.ROUTE_SUJETS)), "btn-primary"));
        }

        HBox footer = row(10,
                text("Les documents récents apparaissent en premier.", "petit", "fort"),
                space(),
                text("Ouvre une fiche pour consulter le PDF ou partager une référence dans une discussion.", "petit"));
        footer.getStyleClass().add("sable-barre");

        VBox body = box(10, "", top, searchBar, both, footer);
        body.setPadding(new Insets(12, 28, 16, 28));
        body.setMinHeight(0);
        return body;
    }

    private static Region sujetCard(Window owner, AppContext context, Navigator nav, Sujet s) {
        boolean prof = context.state().isProf();
        String meta = s.niveau() + " · " + s.annee() + " · " + s.auteur()
                + (s.telecharge() ? " · Favori" : "");

        Button actionBtn = iconButton(
                prof ? "Modifier" : "Ouvrir",
                prof ? Feather.EDIT_2 : Feather.ARROW_UP_RIGHT,
                13,
                () -> Modals.openSujet(owner, context, s, nav, () -> nav.go(AppConfig.ROUTE_SUJETS)),
                prof ? "button" : "btn-primary");

        HBox h = row(12,
                ikon(Feather.FILE_TEXT, 16),
                grow(box(2, "",
                        text(s.matiere(), "micro"),
                        text(s.titre(), "fort"),
                        text(meta, "petit"))),
                badge(s.type(), "pill", "sauge"),
                actionBtn);
        h.getStyleClass().addAll("carte", "carte-interactive");
        h.setCursor(Cursor.HAND);
        h.setOnMouseClicked(e -> {
            if (!(e.getTarget() instanceof Button)) {
                Modals.openSujet(owner, context, s, nav, () -> nav.go(AppConfig.ROUTE_SUJETS));
            }
        });
        return h;
    }

    private static TableView<Sujet> createTable(Window owner, AppContext context, Navigator nav) {
        TableView<Sujet> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setFixedCellSize(56);
        table.setPlaceholder(text("Aucun document trouvé. Élargis tes filtres.", "petit"));

        TableColumn<Sujet, Sujet> titleCol = new TableColumn<>("SUJET & ENSEIGNANT");
        titleCol.setMinWidth(190);
        titleCol.setPrefWidth(260);
        titleCol.setCellValueFactory(p -> new SimpleObjectProperty<>(p.getValue()));
        titleCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Sujet s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) {
                    setGraphic(null);
                    return;
                }
                Label titleLbl = text(s.titre(), "fort");
                titleLbl.setWrapText(false);
                String meta = s.matiere() + " · " + s.auteur() + (s.telecharge() ? " · Favori" : "");
                Label metaLbl = text(meta, "petit");
                metaLbl.setWrapText(false);
                setGraphic(box(1, "", titleLbl, metaLbl));
            }
        });

        TableColumn<Sujet, String> levelCol = new TableColumn<>("Niveau");
        levelCol.setMaxWidth(85);
        levelCol.setMinWidth(68);
        levelCol.setCellValueFactory(p -> new SimpleStringProperty(p.getValue().niveau()));
        levelCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String lvl, boolean empty) {
                super.updateItem(lvl, empty);
                setGraphic(empty || lvl == null ? null : badge(lvl, "pill-ivoire"));
            }
        });

        TableColumn<Sujet, String> yearCol = new TableColumn<>("Année");
        yearCol.setMaxWidth(80);
        yearCol.setMinWidth(64);
        yearCol.setCellValueFactory(p -> new SimpleStringProperty("" + p.getValue().annee()));

        TableColumn<Sujet, String> typeCol = new TableColumn<>("FORMAT");
        typeCol.setMinWidth(125);
        typeCol.setMaxWidth(160);
        typeCol.setCellValueFactory(p -> new SimpleStringProperty(p.getValue().type()));
        typeCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                setGraphic(empty || type == null ? null : badge(type, "pill", "sauge"));
            }
        });

        TableColumn<Sujet, Sujet> actionCol = new TableColumn<>("ACTION");
        actionCol.setMinWidth(110);
        actionCol.setMaxWidth(130);
        actionCol.setSortable(false);
        actionCol.setCellValueFactory(p -> new SimpleObjectProperty<>(p.getValue()));
        actionCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Sujet s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) {
                    setGraphic(null);
                    return;
                }
                boolean prof = context.state().isProf();
                Button b = iconButton(
                        prof ? "Modifier" : "Ouvrir",
                        prof ? Feather.EDIT_2 : Feather.ARROW_UP_RIGHT,
                        12,
                        () -> Modals.openSujet(owner, context, s, nav, () -> nav.go(AppConfig.ROUTE_SUJETS)));
                b.setPadding(new Insets(5, 10, 5, 10));
                setGraphic(b);
            }
        });

        table.getColumns().addAll(List.of(titleCol, levelCol, yearCol, typeCol, actionCol));
        table.setRowFactory(tv -> {
            TableRow<Sujet> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    Modals.openSujet(owner, context, row.getItem(), nav, () -> nav.go(AppConfig.ROUTE_SUJETS));
                }
            });
            return row;
        });
        return table;
    }

    private static void updateLevelRows(List<HBox> levelRows, String selected) {
        for (HBox r : levelRows) {
            boolean active = r.getUserData().equals(selected);
            r.getStyleClass().remove("active");
            if (active) r.getStyleClass().add("active");
            ((Circle) r.getChildren().get(0)).setFill(Color.web(active ? AppConfig.COLOR_OR : AppConfig.COLOR_PUCE_INACTIVE));
            Label textLbl = (Label) r.getChildren().get(1);
            textLbl.getStyleClass().remove("fort");
            if (active) textLbl.getStyleClass().add("fort");
        }
    }

    private static void updateChips(List<Button> chips, String selected) {
        for (Button c : chips) {
            c.getStyleClass().remove("vert");
            if (c.getText().equals(selected)) c.getStyleClass().add("vert");
        }
    }
}
