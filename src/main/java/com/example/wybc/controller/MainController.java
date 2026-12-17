package com.example.wybc.controller;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.util.Ui;
import com.example.wybc.view.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Window;

public class MainController implements Navigator {
    @FXML private BorderPane shell;
    @FXML private SplitPane workspace;
    @FXML private VBox sidebar;
    @FXML private StackPane contentHost;

    private final AppContext context = new AppContext();
    private SidebarComponent sidebarComponent;
    private String currentDiscussion = "";
    private boolean dividerHooked;

    @FXML
    private void initialize() {
        if (Font.getFamilies().contains(AppConfig.primaryFont())) {
            shell.setStyle("-fx-font-family:'" + AppConfig.primaryFont() + "','DM Sans','Segoe UI',sans-serif;");
        }
        SplitPane.setResizableWithParent(sidebar, false);
        sidebarComponent = new SidebarComponent(
                sidebar,
                context,
                this,
                () -> Modals.publierSujet(window(), context, null, () -> go(context.state().activeRoute())));
        logout();
    }

    public void attachStage(Stage stage) {
        Ui.attachWindowChrome(stage, shell);
    }

    private Window window() {
        return shell.getScene().getWindow();
    }

    private void show(Node view) {
        contentHost.getChildren().setAll(view);
        Ui.animateIn(view);
    }

    private void ensureSidebarLayout() {
        var state = context.state();
        if (workspace.getItems().size() != 2) {
            workspace.getItems().setAll(sidebar, contentHost);
            SplitPane.setResizableWithParent(sidebar, false);
            dividerHooked = false;
        }
        if (!dividerHooked && !workspace.getDividers().isEmpty()) {
            dividerHooked = true;
            var divider = workspace.getDividers().get(0);
            divider.positionProperty().addListener((o, oldVal, newVal) -> {
                if (!state.isSidebarCollapsed() && workspace.getItems().size() == 2) {
                    state.setSidebarDividerPosition(newVal.doubleValue());
                }
            });
            Platform.runLater(() -> workspace.setDividerPositions(
                    state.isSidebarCollapsed() ? 0.05 : state.sidebarDividerPosition()));
        }
    }

    @Override
    public void logout() {
        context.auth().logout(context.state());
        shell.getStyleClass().remove("prof");
        context.state().setSidebarCollapsed(false);
        workspace.getItems().setAll(contentHost);
        show(LoginView.build(context, this));
    }

    @Override
    public void go(String route) {
        context.state().setActiveRoute(route);
        applyRole();
        ensureSidebarLayout();
        sidebarComponent.render();
        Node view = switch (route) {
            case AppConfig.ROUTE_SUJETS -> SujetsView.build(window(), context, this);
            case AppConfig.ROUTE_GROUPES -> showGroupesView("Tous");
            case AppConfig.ROUTE_DISCUSSIONS -> discussions();
            default -> context.state().isProf()
                    ? TeacherHomeView.build(window(), context, this)
                    : StudentHomeView.build(window(), context, this);
        };
        show(view);
    }

    @Override
    public void openDiscussion(String groupOrContact) {
        currentDiscussion = groupOrContact;
        context.state().setActiveRoute(AppConfig.ROUTE_DISCUSSIONS);
        ensureSidebarLayout();
        sidebarComponent.render();
        show(DiscussionsView.build(window(), context, groupOrContact, this, sidebarComponent::render));
    }

    @Override
    public void toggleSidebar() {
        var state = context.state();
        state.setSidebarCollapsed(!state.isSidebarCollapsed());
        ensureSidebarLayout();
        sidebarComponent.render();
        Platform.runLater(() -> workspace.setDividerPositions(
                state.isSidebarCollapsed() ? 0.05 : state.sidebarDividerPosition()));
    }

    @Override
    public void toggleOnlineMode() {
        context.state().toggleOnlineMode();
        go(context.state().activeRoute());
    }

    @Override
    public void setDarkMode(boolean dark) {
        boolean inSession = workspace.getItems().size() == 2;
        context.state().setDarkMode(dark);
        shell.getStyleClass().remove("dark");
        if (dark) {
            shell.getStyleClass().add("dark");
        }
        if (inSession) {
            go(context.state().activeRoute());
        } else {
            show(LoginView.build(context, this));
        }
    }

    /** Couleur d'accent selon le profil connecté : indigo (étudiant) ou sarcelle (enseignant). */
    private void applyRole() {
        shell.getStyleClass().remove("prof");
        if (context.state().isProf()) shell.getStyleClass().add("prof");
    }

    private Node discussions() {
        var names = context.chats().filterConversations("", "Toutes", context.state().isProf());
        if (currentDiscussion.isBlank() && !names.isEmpty()) currentDiscussion = names.get(0);
        if (currentDiscussion.isBlank()) {
            var empty = new javafx.scene.control.Label("Aucune conversation pour le moment.");
            var start = new javafx.scene.control.Button("Nouvelle discussion");
            start.getStyleClass().add("btn-primary");
            start.setOnAction(e -> com.example.wybc.view.Modals.nouvelleDiscussion(window(), context, this));
            return new StackPane(new javafx.scene.layout.VBox(12, empty, start) {{ setAlignment(javafx.geometry.Pos.CENTER); }});
        }
        return DiscussionsView.build(window(), context, currentDiscussion, this, sidebarComponent::render);
    }

    private Node showGroupesView(String filter) {
        return GroupesView.build(window(), filter, f -> show(showGroupesView(f)), context, this);
    }
}
