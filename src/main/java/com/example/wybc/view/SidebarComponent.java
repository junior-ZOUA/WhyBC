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

        Button collapseBtn = new Button();
        collapseBtn.setGraphic(ikon(Feather.CHEVRON_LEFT, 14, "ikon-muted"));
        collapseBtn.getStyleClass().add("btn-ghost");
        collapseBtn.setTooltip(new Tooltip("Réduire le menu latéral"));
        collapseBtn.setOnAction(e -> nav.toggleSidebar());

        HBox brand = row(10,
                badge("W", "logo"),
                grow(box(1, "", text(AppConfig.appName(), "h2"),
                        text(state.isProf() ? "Espace enseignant" : "Campus connecté", "micro"))),
                collapseBtn);
        brand.getStyleClass().add("sidebar-brand");

        VBox navItems = box(4, "");
        for (NavItem item : List.of(
                new NavItem(AppConfig.ROUTE_ACCUEIL, Feather.HOME, 0),
                new NavItem(AppConfig.ROUTE_DISCUSSIONS, Feather.MESSAGE_CIRCLE, state.totalUnread()),
                new NavItem(AppConfig.ROUTE_SUJETS, Feather.BOOK_OPEN, context.sujets().findAll().size()),
                new NavItem(AppConfig.ROUTE_GROUPES, Feather.USERS, context.groupes().findAll().size()))) {
            boolean active = item.route.equals(state.activeRoute());
            Button btn = new Button();
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            btn.getStyleClass().add("nav-item");
            if (active) btn.getStyleClass().add("active");
            btn.setOnAction(e -> nav.go(item.route));

            HBox content = row(10,
                    ikon(item.icon, 15),
                    text(item.route, active ? "fort" : ""));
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
        themeBtn.setTooltip(new Tooltip(dark ? "Passer en mode clair" : "Passer en mode sombre"));
        themeBtn.setOnAction(e -> nav.setDarkMode(!dark));

        Button settingsBtn = new Button();
        settingsBtn.setGraphic(ikon(Feather.SETTINGS, 14, "ikon-muted"));
        settingsBtn.getStyleClass().add("btn-ghost");
        settingsBtn.setTooltip(new Tooltip("Paramètres du profil & thème"));
        settingsBtn.setOnAction(e -> Modals.openProfileSettings(container.getScene().getWindow(), context, nav));

        Button logoutBtn = new Button();
        logoutBtn.setGraphic(ikon(Feather.LOG_OUT, 14, "ikon-muted"));
        logoutBtn.getStyleClass().add("btn-ghost");
        logoutBtn.setTooltip(new Tooltip("Déconnexion"));
        logoutBtn.setOnAction(e -> nav.logout());

        HBox profileCard = row(8,
                badge(state.userInitials(), "avatar"),
                grow(box(1, "",
                        text(state.userName(), "fort"),
                        text(state.userRole(), "petit"))),
                themeBtn,
                settingsBtn,
                logoutBtn);
        profileCard.getStyleClass().add("sidebar-profile");
        profileCard.setOnMouseClicked(e -> {
            if (!(e.getTarget() instanceof Button)) {
                Modals.openProfileSettings(container.getScene().getWindow(), context, nav);
            }
        });

        container.setSpacing(6);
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

    private record NavItem(String route, Feather icon, int count) {}
}
