package com.example.wybc.service;

import com.example.wybc.model.AppState;

public final class AuthService {
    public boolean authenticate(AppState state, String identifiant, String motDePasse, boolean asTeacher) {
        if (identifiant == null || identifiant.isBlank() || motDePasse == null || motDePasse.isBlank()) {
            return false;
        }
        state.setProf(asTeacher);
        state.resetSession();
        return true;
    }

    public void logout(AppState state) {
        state.resetSession();
    }
}
