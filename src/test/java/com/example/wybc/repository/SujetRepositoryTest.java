package com.example.wybc.repository;

import com.example.wybc.model.Sujet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SujetRepositoryTest {
    @Test
    void seedsInitialSubjectsAndSupportsPrependAndReplace() {
        SujetRepository repo = new SujetRepository();
        int initialCount = repo.findAll().size();
        assertEquals(12, initialCount);

        Sujet added = new Sujet("Test", "Informatique", "L1", 2026, true, false);
        repo.addFirst(added);
        assertEquals(initialCount + 1, repo.findAll().size());
        assertEquals(added, repo.findAll().get(0));

        Sujet replacement = new Sujet("Test Modifié", "Informatique", "L1", 2026, true, true);
        assertTrue(repo.replace(added, replacement));
        assertEquals("Sujet + corrigé", repo.findAll().get(0).type());
    }
}
