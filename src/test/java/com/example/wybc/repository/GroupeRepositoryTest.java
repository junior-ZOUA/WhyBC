package com.example.wybc.repository;

import com.example.wybc.model.Groupe;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroupeRepositoryTest {
    @Test
    void checksCaseInsensitiveUniqueness() {
        GroupeRepository repo = new GroupeRepository();
        assertTrue(repo.existsByNameIgnoreCase("LA PROMO L2 GL"));
        assertFalse(repo.existsByNameIgnoreCase("Inconnu"));

        repo.add(new Groupe("Nouveau Club", "Projet", "Club dev", 3));
        assertTrue(repo.existsByNameIgnoreCase("nouveau club"));
    }
}
