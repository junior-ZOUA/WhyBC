package com.example.wybc.view;

import static com.example.wybc.util.Ui.*;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import com.example.wybc.controller.Navigator;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;

public final class SidebarComponent {
    private final VBox container;
    private final AppContext context;
    private final Navigator nav;
    private final Runnable onQuickPublish;

    public SidebarComponent(VBox container, AppContext context, Navigator nav, Runnable onQuickPublish) {
        this.container = container;
        this.context = context;
        this.nav = nav;
        this.onQuickPublish = onQuickPublish;
    }

    public void render() {
        var state = context.state();
        if (state.isSidebarCollapsed()) {
            renderCollapsed();
        } else {
            renderExpanded();
        }
    }

    private void renderCollapsed() {
        var state = context.state();
        container.getStyleClass().remove("collapsed");
        container.getStyleClass().add("collapsed");
        container.setAlignment(Pos.TOP_CENTER);
        container.setSpacing(8);

        Label logo = badge("W", "logo");
        Button expandBtn = new Button();
        expandBtn.setGraphic(ikon(Feather.CHEVRON_RIGHT, 15, "ikon-muted"));
        expandBtn.getStyleClass().addAll("btn-ghost", "sidebar-rail-btn");
        expandBtn.setTooltip(new Tooltip("Déplier le menu latéral"));
        expandBtn.setOnAction(e -> nav.toggleSidebar());

        VBox navIcons = box(6, "");
        navIcons.setAlignment(Pos.CENTER);
        for (NavItem item : navItems(state.totalUnread())) {
            boolean active = item.route.equals(state.activeRoute());
            Button btn = new Button();
            btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            btn.getStyleClass().add("nav-item");
            if (active) btn.getStyleClass().add("active");

            String tip = item.count > 0 ? item.route + " (" + item.count + ")" : item.route;
            btn.setTooltip(new Tooltip(tip));
            btn.setOnAction(e -> nav.go(item.route));

            if (item.route.equals(AppConfig.ROUTE_DISCUSSIONS) && item.count > 0) {
                Label dot = badge("" + item.count, "compteur");
                dot.setStyle("-fx-min-width:16;-fx-min-height:16;-fx-max-width:16;-fx-max-height:16;-fx-font-size:9.5px;");
                StackPane.setAlignment(dot, Pos.TOP_RIGHT);
                StackPane graphic = new StackPane(ikon(item.icon, 16), dot);
                graphic.setPrefSize(28, 22);
                btn.setGraphic(graphic);
            } else {
                btn.setGraphic(ikon(item.icon, 16));
            }
            navIcons.getChildren().add(btn);
        }

        VBox bottomIcons = box(6, "");
        bottomIcons.setAlignment(Pos.CENTER);

        if (state.isProf()) {
            Button pubBtn = new Button();
            pubBtn.setGraphic(ikon(Feather.PLUS, 15));
            pubBtn.getStyleClass().addAll("btn-primary", "sidebar-rail-btn");
            pubBtn.setTooltip(new Tooltip("Publier un sujet"));
            pubBtn.setOnAction(e -> onQuickPublish.run());
            bottomIcons.getChildren().add(pubBtn);
        }

        boolean online = state.isOnlineMode();
        Button modeBtn = new Button();
        modeBtn.setGraphic(ikon(online ? Feather.WIFI : Feather.WIFI_OFF, 14));
        modeBtn.getStyleClass().addAll("status-pill", "sidebar-rail-btn");
        if (!online) modeBtn.getStyleClass().add("offline");
        modeBtn.setTooltip(new Tooltip(online ? "En ligne · Cliquer pour passer en mode local" : "Mode local Wi-Fi · Cliquer pour rétablir"));
        modeBtn.setOnAction(e -> nav.toggleOnlineMode());

        boolean dark = state.isDarkMode();
        Button themeBtn = new Button();
        themeBtn.setGraphic(ikon(dark ? Feather.SUN : Feather.MOON, 15, "ikon-muted"));
        themeBtn.getStyleClass().addAll("btn-ghost", "sidebar-rail-btn");
        themeBtn.setTooltip(new Tooltip(dark ? "Passer en mode clair" : "Passer en mode sombre"));
        themeBtn.setOnAction(e -> nav.setDarkMode(!dark));

        Button profileBtn = new Button(state.userInitials());
        profileBtn.getStyleClass().add("avatar");
        profileBtn.setPadding(javafx.geometry.Insets.EMPTY);
        profileBtn.setAlignment(Pos.CENTER);
        profileBtn.setTooltip(new Tooltip(state.userName() + " · Paramètres du profil"));
        profileBtn.setOnAction(e -> Modals.openProfileSettings(container.getScene().getWindow(), context, nav));

        Button logoutBtn = new Button();
        logoutBtn.setGraphic(ikon(Feather.LOG_OUT, 14, "ikon-muted"));
        logoutBtn.getStyleClass().addAll("btn-ghost", "sidebar-rail-btn");
        logoutBtn.setTooltip(new Tooltip("Déconnexion"));
        logoutBtn.setOnAction(e -> nav.logout());

        bottomIcons.getChildren().addAll(modeBtn, themeBtn, profileBtn, logoutBtn);

        container.getChildren().setAll(
                logo,
                expandBtn,
                divider("divider-clair"),
                navIcons,
                vspace(),
                divider("divider-clair"),
                bottomIcons);
    }

    private void renderExpanded() {
        var state = context.state();
        container.getStyleClass().remove("collapsed");
        container.setAlignment(Pos.TOP_LEFT);
        container.setSpacing(6);

        Button collapseBtn = new Button();
        collapseBtn.setGraphic(ikon(Feather.CHEVRON_LEFT, 14, "ikon-muted"));
        collapseBtn.getStyleClass().add("btn-ghost");
        collapseBtn.setTooltip(new Tooltip("Réduire le menu latéral (icônes uniquement)"));
        collapseBtn.setOnAction(e -> nav.toggleSidebar());

        HBox brand = row(10,
                badge("W", "logo"),
                grow(box(1, "", text(AppConfig.appName(), "h2"),
                        text(state.isProf() ? "Espace enseignant" : "Campus connecté", "micro"))),
                collapseBtn);
        brand.getStyleClass().add("sidebar-brand");

        VBox navItems = box(4, "");
        navItems.setFillWidth(true);
        for (NavItem item : navItems(state.totalUnread())) {
            boolean active = item.route.equals(state.activeRoute());
            Button btn = new Button();
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setMinHeight(40);
            btn.setPrefHeight(40);
            btn.setMaxHeight(40);
            btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            btn.getStyleClass().add("nav-item");
            if (active) btn.getStyleClass().add("active");
            btn.setOnAction(e -> nav.go(item.route));

            Label routeLbl = text(item.route, active ? "fort" : "");
            routeLbl.setWrapText(false);
            HBox content = row(10, ikon(item.icon, 15), routeLbl);
            content.setMinHeight(24);
            content.setPrefHeight(24);
            content.setMaxHeight(24);
            content.prefWidthProperty().bind(btn.widthProperty().subtract(26));
            content.getChildren().add(space());
            if (item.count > 0) {
                Label countBadge = badge("" + item.count,
                        item.route.equals(AppConfig.ROUTE_DISCUSSIONS) ? "compteur" : "pill-ivoire");
                content.getChildren().add(countBadge);
            }
            btn.setGraphic(content);
            navItems.getChildren().add(btn);
        }

        VBox actionsBox = box(6, "");
        if (state.isProf()) {
            Button publishBtn = iconButton("Publier un sujet", Feather.PLUS, 14, onQuickPublish, "btn-primary");
            publishBtn.setMaxWidth(Double.MAX_VALUE);
            actionsBox.getChildren().addAll(
                    text("ACTIONS", "sidebar-section-label"),
                    publishBtn);
        }

        boolean online = state.isOnlineMode();
        Button modeToggle = new Button(online ? "En ligne · Internet" : "Mode local · Wi-Fi");
        modeToggle.setGraphic(ikon(online ? Feather.WIFI : Feather.WIFI_OFF, 12));
        modeToggle.getStyleClass().add("status-pill");
        if (!online) modeToggle.getStyleClass().add("offline");
        modeToggle.setMaxWidth(Double.MAX_VALUE);
        modeToggle.setAlignment(Pos.CENTER_LEFT);
        modeToggle.setTooltip(new Tooltip("Cliquer pour basculer En ligne / Mode local sans Internet"));
        modeToggle.setOnAction(e -> nav.toggleOnlineMode());

        boolean dark = state.isDarkMode();
        Button themeBtn = new Button();
        themeBtn.setGraphic(ikon(dark ? Feather.SUN : Feather.MOON, 14, "ikon-muted"));
        themeBtn.getStyleClass().add("btn-ghost");
        themeBtn.setPadding(new javafx.geometry.Insets(4, 5, 4, 5));
        themeBtn.setTooltip(new Tooltip(dark ? "Passer en mode clair" : "Passer en mode sombre"));
        themeBtn.setOnAction(e -> nav.setDarkMode(!dark));

        Button settingsBtn = new Button();
        settingsBtn.setGraphic(ikon(Feather.SETTINGS, 14, "ikon-muted"));
        settingsBtn.getStyleClass().add("btn-ghost");
        settingsBtn.setPadding(new javafx.geometry.Insets(4, 5, 4, 5));
        settingsBtn.setTooltip(new Tooltip("Paramètres du profil & thème"));
        settingsBtn.setOnAction(e -> Modals.openProfileSettings(container.getScene().getWindow(), context, nav));

        Button logoutBtn = new Button();
        logoutBtn.setGraphic(ikon(Feather.LOG_OUT, 14, "ikon-muted"));
        logoutBtn.getStyleClass().add("btn-ghost");
        logoutBtn.setPadding(new javafx.geometry.Insets(4, 5, 4, 5));
        logoutBtn.setTooltip(new Tooltip("Déconnexion"));
        logoutBtn.setOnAction(e -> nav.logout());

        Label nameLbl = text(state.userName(), "fort");
        nameLbl.setWrapText(false);
        Label roleLbl = text(state.userRole(), "petit");
        roleLbl.setWrapText(false);

        HBox profileCard = row(6,
                badge(state.userInitials(), "avatar"),
                grow(box(1, "", nameLbl, roleLbl)),
                themeBtn,
                settingsBtn,
                logoutBtn);
        profileCard.getStyleClass().add("sidebar-profile");
        profileCard.setOnMouseClicked(e -> {
            if (!(e.getTarget() instanceof Button)) {
                Modals.openProfileSettings(container.getScene().getWindow(), context, nav);
            }
        });

        container.getChildren().setAll(
                brand,
                divider("divider-clair"),
                text("NAVIGATION", "sidebar-section-label"),
                navItems,
                actionsBox,
                vspace(),
                modeToggle,
                profileCard);
    }

    private List<NavItem> navItems(int unreadCount) {
        return List.of(
                new NavItem(AppConfig.ROUTE_ACCUEIL, Feather.HOME, 0),
                new NavItem(AppConfig.ROUTE_DISCUSSIONS, Feather.MESSAGE_CIRCLE, unreadCount),
                new NavItem(AppConfig.ROUTE_SUJETS, Feather.BOOK_OPEN, context.sujets().findAll().size()),
                new NavItem(AppConfig.ROUTE_GROUPES, Feather.USERS, context.groupes().findAll().size()));
    }

    private record NavItem(String route, Feather icon, int count) {}
}
