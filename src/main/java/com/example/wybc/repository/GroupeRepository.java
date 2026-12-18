package com.example.wybc.repository;

import com.example.wybc.model.Groupe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GroupeRepository {
    private final List<Groupe> groupes = new ArrayList<>();
    private final List<String> contacts = new ArrayList<>();

    /** À appeler avec les contacts reçus du backend. */
    public void setContacts(List<String> values) {
        contacts.clear();
        contacts.addAll(values);
    }

    public List<Groupe> findAll() {
        return Collections.unmodifiableList(groupes);
    }

    public List<String> availableContacts() {
        return contacts;
    }

    public boolean existsByNameIgnoreCase(String nom) {
        return groupes.stream().anyMatch(g -> g.nom().equalsIgnoreCase(nom));
    }

    public void add(Groupe groupe) {
        groupes.add(groupe);
    }
}
