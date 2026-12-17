package com.example.wybc.repository;

import com.example.wybc.model.Sujet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SujetRepository {
    private final List<Sujet> sujets = new ArrayList<>();

    public SujetRepository() {
        // Vide : à alimenter par le backend (replaceAll).
    }

    public void replaceAll(List<Sujet> values) {
        sujets.clear();
        sujets.addAll(values);
    }

    public List<Sujet> findAll() {
        return Collections.unmodifiableList(sujets);
    }

    public void addFirst(Sujet sujet) {
        sujets.add(0, sujet);
    }

    public boolean replace(Sujet oldSujet, Sujet updatedSujet) {
        int index = sujets.indexOf(oldSujet);
        if (index < 0) return false;
        sujets.set(index, updatedSujet);
        return true;
    }
}
