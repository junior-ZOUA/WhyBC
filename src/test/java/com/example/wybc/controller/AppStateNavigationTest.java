package com.example.wybc.controller;

import com.example.wybc.config.AppConfig;
import com.example.wybc.config.AppContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AppStateNavigationTest {
    @Test
    void contextInitializesServicesAndTracksSessionRoute() {
        AppContext context = new AppContext();
        assertEquals(AppConfig.ROUTE_ACCUEIL, context.state().activeRoute());
        assertNotNull(context.auth());
        assertNotNull(context.sujets());
        assertNotNull(context.groupes());
        assertNotNull(context.chats());

        context.state().setActiveRoute(AppConfig.ROUTE_SUJETS);
        assertEquals("Sujets", context.state().activeRoute());
        assertFalse(context.state().isDarkMode());
        context.state().toggleDarkMode();
        assertTrue(context.state().isDarkMode());

        context.auth().logout(context.state());
        assertEquals(AppConfig.ROUTE_ACCUEIL, context.state().activeRoute());
        assertTrue(context.state().isDarkMode());
    }
}
