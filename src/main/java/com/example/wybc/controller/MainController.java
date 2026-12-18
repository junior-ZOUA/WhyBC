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
    private java.util.UUID currentDiscussion;
    private Runnable veilleBarre;
    private boolean dividerHooked;
    private boolean updatingDivider;
    private boolean resizingWorkspace;

    @FXML
    private void initialize() {
        if (Font.getFamilies().contains(AppConfig.primaryFont())) {
            shell.setStyle("-fx-font-family:'" + AppConfig.primaryFont() + "','DM Sans','Segoe UI',sans-serif;");
        }
        SplitPane.setResizableWithParent(sidebar, false);
        workspace.widthProperty().addListener((o, oldW, newW) -> {
            if (newW.doubleValue() > 0 && workspace.getItems().size() == 2) {
                resizingWorkspace = true;
                try {
                    appliquerLargeurSidebar();
                } finally {
                    resizingWorkspace = false;
                }
            }
        });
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

    /** Nettoyage appelé à la fermeture de la fenêtre principale. */
    public void shutdown() {
        context.fermer();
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
                if (!updatingDivider && !resizingWorkspace && !state.isSidebarCollapsed()
                        && workspace.getItems().size() == 2 && workspace.getWidth() > 0) {
                    state.setSidebarWidth(newVal.doubleValue() * workspace.getWidth());
                }
            });
            Platform.runLater(this::appliquerLargeurSidebar);
        }
    }

    private void appliquerLargeurSidebar() {
        if (workspace.getItems().size() != 2 || workspace.getDividers().isEmpty()) return;
        double w = workspace.getWidth();
        if (w <= 0) return;
        var state = context.state();
        double cible = state.isSidebarCollapsed() ? 66.0 : state.sidebarWidth();
        double ratio = Math.max(0.02, Math.min(0.45, cible / w));
        updatingDivider = true;
        try {
            workspace.setDividerPositions(ratio);
        } finally {
            updatingDivider = false;
        }
    }

    @Override
    public void logout() {
        context.fermerSession(); // déconnexion + fermeture du client WebSocket
        currentDiscussion = null;
        if (veilleBarre != null) context.chats().retirerAuditeur(veilleBarre);
        veilleBarre = null;
        com.example.wybc.view.DiscussionsView.oublierBrouillons();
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
        ecouter();
        afficher(() -> switch (route) {
            case AppConfig.ROUTE_SUJETS -> SujetsView.build(window(), context, this);
            case AppConfig.ROUTE_GROUPES -> showGroupesView("Tous");
            case AppConfig.ROUTE_UTILISATEURS -> UtilisateursView.build(context, this);
            case AppConfig.ROUTE_DISCUSSIONS -> discussions();
            default -> context.state().isProf()
                    ? TeacherHomeView.build(window(), context, this)
                    : StudentHomeView.build(window(), context, this);
        });
    }

    @Override
    public void openDiscussion(java.util.UUID conversation) {
        currentDiscussion = conversation;
        go(AppConfig.ROUTE_DISCUSSIONS);
    }

    /** Une erreur de base affiche un écran « Réessayer » au lieu d'interrompre l'application. */
    private void afficher(java.util.function.Supplier<Node> vue) {
        try {
            show(vue.get());
        } catch (com.example.wybc.db.DonneesException e) {
            var message = new javafx.scene.control.Label(e.getMessage());
            message.setWrapText(true);
            var retry = new javafx.scene.control.Button("Réessayer");
            retry.getStyleClass().add("btn-primary");
            retry.setOnAction(x -> go(context.state().activeRoute()));
            var boite = new VBox(12, message, retry);
            boite.setAlignment(javafx.geometry.Pos.CENTER);
            boite.setPadding(new javafx.geometry.Insets(30));
            show(boite);
        }
    }

    /** Démarre la veille de la messagerie et tient le compteur de la barre latérale à jour. */
    private void ecouter() {
        if (veilleBarre != null) return;
        veilleBarre = () -> Platform.runLater(() -> {
            if (context.state().userId() == null) return;
            try {
                context.chats().conversations();
                sidebarComponent.render();
            } catch (com.example.wybc.db.DonneesException e) {
                System.err.println("[Barre] " + e.getMessage());
            }
        });
        context.chats().ajouterAuditeur(veilleBarre);
        context.chats().demarrer();
        try {
            context.chats().conversations();
            sidebarComponent.render();
        } catch (com.example.wybc.db.DonneesException e) {
            System.err.println(e.getMessage());
        }
    }

    @Override
    public void toggleSidebar() {
        var state = context.state();
        state.setSidebarCollapsed(!state.isSidebarCollapsed());
        ensureSidebarLayout();
        sidebarComponent.render();
        Platform.runLater(this::appliquerLargeurSidebar);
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
        var liste = context.chats().conversations();
        if (currentDiscussion == null || liste.stream().noneMatch(c -> c.id().equals(currentDiscussion))) {
            currentDiscussion = liste.isEmpty() ? null : liste.get(0).id();
        }
        return DiscussionsView.build(window(), context, currentDiscussion, this);
    }

    private Node showGroupesView(String filter) {
        return GroupesView.build(window(), filter, f -> afficher(() -> showGroupesView(f)), context, this);
    }
}
