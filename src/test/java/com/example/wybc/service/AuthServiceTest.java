package com.example.wybc.service;

import com.example.wybc.model.AppState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    private final AuthService authService = new AuthService();

    @Test
    void rejectsBlankCredentials() {
        AppState state = new AppState();
        assertFalse(authService.authenticate(state, "", "secret", false));
        assertFalse(authService.authenticate(state, "22-GL-0457", "   ", true));
    }

    @Test
    void authenticatesStudentAndTeacherProfiles() {
        AppState state = new AppState();
        state.setTeacherBanner("Ancien message");

        assertTrue(authService.authenticate(state, "ENS-TRAORE-04", "secret", true));
        assertTrue(state.isProf());
        assertEquals("Mme Traoré", state.userName());
        assertEquals("", state.teacherBanner());

        assertTrue(authService.authenticate(state, "22-GL-0457", "secret", false));
        assertFalse(state.isProf());
        assertEquals("Jordan", state.userName());
    }
}
