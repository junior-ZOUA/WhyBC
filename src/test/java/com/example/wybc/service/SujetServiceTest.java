package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Sujet;
import com.example.wybc.repository.SujetRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SujetServiceTest {
    @Test
    void filtersAndSortsSubjects() {
        SujetService service = new SujetService(new SujetRepository());

        var l2 = service.findByLevel("L2");
        assertFalse(l2.isEmpty());
        assertTrue(l2.stream().allMatch(s -> s.niveau().equals("L2")));

        var search = service.search("analyse", "L2", "Corrigé", "2025", false);
        assertEquals(1, search.size());
        assertEquals("Analyse numérique", search.get(0).titre());

        var sortedByTitle = service.search("", "Tous les niveaux", "Tous", "Toutes", true);
        assertEquals("Algèbre linéaire", sortedByTitle.get(0).titre());
    }

    @Test
    void publishesAndUpdatesSubjectWithCorrection() {
        SujetService service = new SujetService(new SujetRepository());
        AppState state = new AppState();

        Sujet published = new Sujet("Architecture Java", "Génie logiciel", "L3", 2026,
                true, true, "sujet.pdf", "corrige.pdf", "Durée 2h");
        service.save(state, null, published);

        assertEquals(published, service.findAll().get(0));
        assertTrue(state.teacherBanner().contains("Architecture Java"));

        Sujet updated = new Sujet("Architecture Java v2", "Génie logiciel", "L3", 2026,
                true, true, "sujet_v2.pdf", "corrige_v2.pdf", "Durée 3h");
        service.save(state, published, updated);

        assertEquals("Architecture Java v2", service.findAll().get(0).titre());
        assertTrue(state.teacherBanner().contains("mis à jour"));

        int beforeDl = updated.telechargements();
        Sujet downloaded = service.markDownloaded(updated);
        assertTrue(downloaded.telecharge());
        assertEquals(beforeDl + 1, downloaded.telechargements());
    }
}
