package com.example.wybc.service;

import com.example.wybc.repository.GroupeRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroupeServiceTest {
    @Test
    void validatesUniqueGroupCreationAndFilters() {
        GroupeService service = new GroupeService(new GroupeRepository());

        assertTrue(service.create("   ", "Révision").isPresent());
        assertTrue(service.create("la promo l2 gl", "Classe").isPresent());

        assertTrue(service.create("JavaFX Mastery", "Projet", java.util.List.of("Koffi Yao", "Aminata Koné")).isEmpty());
        assertEquals(4, service.countByType("Projet"));
        assertEquals(3, service.memberCountFor("JavaFX Mastery"));
        assertEquals(28, service.memberCountFor("La promo L2 GL"));
    }
}
