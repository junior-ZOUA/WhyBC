package com.example.wybc;

import com.example.wybc.db.Database;
import com.example.wybc.model.AppState;
import com.example.wybc.service.AuthService;
import com.example.wybc.service.ChatService;
import com.example.wybc.service.GroupeService;
import com.example.wybc.service.SujetService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Parcours complet contre une VRAIE base. À lancer uniquement sur une base de test
 * fraîchement créée avec 01_base_wybc.sql : le test y crée des comptes.
 * Activation : WYBC_TEST_DB=oui et WYBC_DB_URL / USER / PASSWORD.
 */
@EnabledIfEnvironmentVariable(named = "WYBC_TEST_DB", matches = "oui")
class ScenarioBaseTest {
    @Test
    void parcoursComplet() throws Exception {
        scenario();
    }

    static void scenario() throws Exception {
        Database db = Database.depuisConfiguration();
        AuthService auth = new AuthService(db);
        assertNull(auth.activer("IIT-0606", "etudiant@test.ci", "motdepasse1"));
        assertNotNull(auth.activer("IIT-0606", "autre@test.ci", "motdepasse1"));
        assertNotNull(auth.activer("ENS001", "pirate@test.ci", "motdepasse1"));
        assertNull(auth.activer("ENS001", "armand.koffi@exemple.ci", "motdepasse2"));

        AppState prof = new AppState(), etudiant = new AppState();
        assertNotNull(auth.authenticate(prof, "ENS001", "faux"));
        assertNull(auth.authenticate(prof, "ENS-001", "motdepasse2"));
        assertNull(auth.authenticate(etudiant, "iit-0606", "motdepasse1"));
        assertEquals("L2", etudiant.niveau());

        SujetService sp = new SujetService(db, prof), se = new SujetService(db, etudiant);
        Path pdf = Files.writeString(Files.createTempFile("sujet", ".pdf"), "%PDF-1.4 test");
        sp.publier("", "Examen Java", "Développement Java", "L2", 2026, "2 h", pdf, false, null,
                sp.mesClasses().get(0).id());
        var vu = se.findAll().get(0);
        assertEquals("Examen Java", vu.titre());
        assertArrayEquals(Files.readAllBytes(pdf), Files.readAllBytes(se.telecharger(vu, false)));
        se.basculerFavori(vu);
        assertTrue(se.findAll().get(0).telecharge());
        sp.publier(vu.id(), "Examen Java v2", "Développement Java", "L2", 2026, "", null, true, pdf, null);
        assertTrue(se.findAll().get(0).corrige());
        assertFalse(se.presences().isEmpty());
        assertFalse(sp.presences().isEmpty());

        ChatService cp = new ChatService(db, prof), ce = new ChatService(db, etudiant);
        var classe = ce.conversations().get(0);
        cp.envoyer(classe.id(), "Bonjour la classe", pdf);
        assertEquals(1, ce.conversations().get(0).nonLus());
        var recu = ce.messages(classe.id()).get(0);
        Path copie = Files.createTempFile("piece", ".pdf");
        ce.enregistrerPiece(recu.pieceId(), copie);
        assertArrayEquals(Files.readAllBytes(pdf), Files.readAllBytes(copie));
        ce.marquerLu(classe.id());
        assertEquals(0, ce.conversations().get(0).nonLus());
        cp.supprimer(classe.id(), recu.id());
        assertTrue(ce.messages(classe.id()).get(0).supprime());

        var profVu = ce.destinataires().get(0);
        var prive = ce.discussionPrivee(profVu.id());
        assertEquals(prive, ce.discussionPrivee(profVu.id()));
        ce.envoyer(prive, "Une question, monsieur", null);
        assertEquals("Une question, monsieur", cp.messages(prive).get(0).contenu());

        GroupeService gp = new GroupeService(db, prof), ge = new GroupeService(db, etudiant);
        gp.creer("Projet 1", "Projet", gp.membresPossibles());
        assertEquals(2, ge.findAll().size());
        assertThrows(RuntimeException.class, () -> ge.creer("Interdit", "Projet", List.of()));
        db.close();
    }
}
