package com.example.wybc.repository;

import com.example.wybc.model.Groupe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GroupeRepository {
    private final List<Groupe> groupes = new ArrayList<>();
    private final List<String> contacts = List.of(
            "Koffi Yao",
            "Aminata Koné",
            "Mariam Diallo",
            "Ibrahim Coulibaly",
            "Fatou Bamba"
    );

    public GroupeRepository() {
        groupes.add(new Groupe("La promo L2 GL", "Classe", "L2 · Génie logiciel", 28,
                List.of("Aminata", "Koffi", "Mariam", "Ibrahim", "Fatou")));
        groupes.add(new Groupe("Révisions analyse", "Révision", "Mathématiques · L2", 12,
                List.of("Aminata", "Koffi", "Jordan")));
        groupes.add(new Groupe("Application mobile", "Projet", "Projet tutoré", 6,
                List.of("Mariam", "Koffi", "Jordan")));
        groupes.add(new Groupe("SQL sans stress", "Révision", "Bases de données", 9,
                List.of("Fatou", "Ibrahim", "Jordan")));
        groupes.add(new Groupe("Équipe Pixel", "Projet", "Hackathon IIT", 5,
                List.of("Koffi", "Mariam")));
        groupes.add(new Groupe("Les récursifs", "Révision", "Algorithmique · L2", 11,
                List.of("Aminata", "Ibrahim")));
        groupes.add(new Groupe("Physique L1", "Révision", "Physique", 14,
                List.of("Fatou")));
        groupes.add(new Groupe("Site du club", "Projet", "Projet associatif", 4,
                List.of("Mariam", "Jordan")));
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
