package com.example.wybc.controller;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.util.Ui;
import com.example.wybc.view.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.kordamp.ikonli.feather.Feather;

public class MainController implements Navigator {
    @FXML private BorderPane shell;
    @FXML private SplitPane workspace;
    @FXML private VBox sidebar;
    @FXML private StackPane contentHost;

    private final AppContext context = new AppContext();
    private SidebarComponent sidebarComponent;
    private String currentDiscussion = "La promo L2 GL";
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

    private void show(Node view, boolean allowExpandButton) {
        contentHost.getChildren().setAll(view);
        if (allowExpandButton && context.state().isSidebarCollapsed()) {
            Button expandBtn = new Button();
            expandBtn.setGraphic(Ui.ikon(Feather.SIDEBAR, 14));
            expandBtn.getStyleClass().add("btn-ghost");
            expandBtn.setTooltip(new Tooltip("Afficher le menu latéral"));
            expandBtn.setOnAction(e -> toggleSidebar());
            StackPane.setAlignment(expandBtn, Pos.TOP_LEFT);
            StackPane.setMargin(expandBtn, new Insets(8, 0, 0, 8));
            contentHost.getChildren().add(expandBtn);
        }
        Ui.animateIn(view);
    }

    private void ensureSidebarLayout() {
        var state = context.state();
        if (state.isSidebarCollapsed()) {
            workspace.getItems().setAll(contentHost);
            return;
        }
        boolean added = workspace.getItems().size() != 2;
        if (added) {
            workspace.getItems().setAll(sidebar, contentHost);
            SplitPane.setResizableWithParent(sidebar, false);
            dividerHooked = false;
        }
        if (!dividerHooked && !workspace.getDividers().isEmpty()) {
            dividerHooked = true;
            var divider = workspace.getDividers().get(0);
            divider.positionProperty().addListener((o, oldVal, newVal) -> {
                if (workspace.getItems().size() == 2) {
                    state.setSidebarDividerPosition(newVal.doubleValue());
                }
            });
            Platform.runLater(() -> workspace.setDividerPositions(state.sidebarDividerPosition()));
        }
    }

    @Override
    public void logout() {
        context.auth().logout(context.state());
        context.state().setSidebarCollapsed(false);
        workspace.getItems().setAll(contentHost);
        show(LoginView.build(context, this), false);
    }

    @Override
    public void go(String route) {
        context.state().setActiveRoute(route);
        ensureSidebarLayout();
        sidebarComponent.render();
        Node view = switch (route) {
            case AppConfig.ROUTE_SUJETS -> SujetsView.build(window(), context, this);
            case AppConfig.ROUTE_GROUPES -> showGroupesView("Tous");
            case AppConfig.ROUTE_DISCUSSIONS ->
                    DiscussionsView.build(window(), context, currentDiscussion, this, sidebarComponent::render);
            default -> context.state().isProf()
                    ? TeacherHomeView.build(window(), context, this)
                    : StudentHomeView.build(window(), context, this);
        };
        show(view, true);
    }

    @Override
    public void openDiscussion(String groupOrContact) {
        currentDiscussion = groupOrContact;
        context.state().setActiveRoute(AppConfig.ROUTE_DISCUSSIONS);
        ensureSidebarLayout();
        sidebarComponent.render();
        show(DiscussionsView.build(window(), context, groupOrContact, this, sidebarComponent::render), true);
    }

    @Override
    public void toggleSidebar() {
        var state = context.state();
        state.setSidebarCollapsed(!state.isSidebarCollapsed());
        ensureSidebarLayout();
        if (!state.isSidebarCollapsed()) {
            sidebarComponent.render();
        }
        go(state.activeRoute());
    }

    @Override
    public void toggleOnlineMode() {
        context.state().toggleOnlineMode();
        go(context.state().activeRoute());
    }

    @Override
    public void setDarkMode(boolean dark) {
        boolean inSession = workspace.getItems().size() == 2 || context.state().isSidebarCollapsed();
        context.state().setDarkMode(dark);
        shell.getStyleClass().remove("dark");
        if (dark) {
            shell.getStyleClass().add("dark");
        }
        if (inSession) {
            go(context.state().activeRoute());
        } else {
            show(LoginView.build(context, this), false);
        }
    }

    private Node showGroupesView(String filter) {
        return GroupesView.build(window(), filter, f -> show(showGroupesView(f), true), context, this);
    }
}
