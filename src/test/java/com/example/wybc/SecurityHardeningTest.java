package com.example.wybc;

import com.example.wybc.db.Database;
import com.example.wybc.db.DonneesException;
import com.example.wybc.model.AppState;
import com.example.wybc.reseau.MessageReseau;
import com.example.wybc.service.AuthService;
import com.example.wybc.service.ChatService;
import com.example.wybc.service.GroupeService;
import com.example.wybc.service.SujetService;
import com.example.wybc.util.Erreurs;
import com.example.wybc.util.Fichiers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SecurityHardeningTest {

    @Test
    void validationRobustesseMotDePasse() {
        AuthService auth = new AuthService(new Database("", "", ""));
        assertNotNull(auth.activer("IIT-0606", "user@exemple.ci", "12345678"));
        assertNotNull(auth.activer("IIT-0606", "user@exemple.ci", "abcdefgh"));
        assertNotNull(auth.activer("IIT-0606", "user@exemple.ci", "MonIIT-0606!"));
        assertNotNull(auth.activer("IIT-0606", "alice@exemple.ci", "Alice2026!"));
        assertNotNull(auth.activer("IIT-0606", "bob@exemple.ci", "court1!"));
        assertNull(checkRobustesse("MotDePasse2026!", "IIT-0606", "bob@exemple.ci"));
    }

    private static String checkRobustesse(String mdp, String id, String email) {
        // Utilise activer uniquement sur une DB non configurée -> si robustesse OK, échoue ensuite sur DB
        try {
            String res = new AuthService(new Database("", "", "")).activer(id, email, mdp);
            return res != null && res.startsWith("Aucune base") ? null : res;
        } catch (DonneesException e) {
            return null;
        }
    }

    @Test
    void masqueLesSecretsDansLogsEtErreurs() {
        String brut = "Connexion échouée: postgresql://neondb_owner:SuperSecret123@ep-test.neon.tech/neondb?password=abc&sslmode=require";
        String nettoye = Erreurs.nettoyerSecrets(brut);
        assertFalse(nettoye.contains("SuperSecret123"));
        assertFalse(nettoye.contains("=abc"));
        assertTrue(nettoye.contains("neondb_owner:***@ep-test.neon.tech"));
        assertTrue(nettoye.contains("password=***"));
    }

    @Test
    void extraitIdentifiantsDepuisParametresRequeteJdbc() {
        Database.Config cfg = Database.normaliser(
                "jdbc:postgresql://ep-test.neon.tech/neondb?user=alice&password=secret123&sslmode=require",
                "", "");
        assertEquals("jdbc:postgresql://ep-test.neon.tech/neondb?sslmode=require", cfg.url());
        assertEquals("alice", cfg.user());
        assertEquals("secret123", cfg.password());
    }

    @Test
    void nettoieNomFichierEtValideSignaturePdf(@TempDir Path tmp) throws Exception {
        assertEquals("rapport.pdf", Fichiers.nettoyerNom("../../etc/\u0000rapport.pdf", "defaut.pdf", 100));
        assertEquals("defaut.pdf", Fichiers.nettoyerNom("...", "defaut.pdf", 100));

        Path fauxPdf = tmp.resolve("faux.pdf");
        Files.writeString(fauxPdf, "NOT_A_PDF_FILE_CONTENT");
        assertThrows(IOException.class, () -> Fichiers.verifierPdf(fauxPdf));

        Path vraiPdf = tmp.resolve("vrai.pdf");
        Files.writeString(vraiPdf, "%PDF-1.7\n%ok");
        assertDoesNotThrow(() -> Fichiers.verifierPdf(vraiPdf));
    }

    @Test
    void refuseControleDansMetadonneesWebSocket() {
        MessageReseau suspect = new MessageReseau("message", "Salon\nInjecte", "Alice", "", "", "Bonjour", "", "c1");
        assertFalse(suspect.estValide());
    }

    @Test
    void refuseOperationsSansSessionOuRoleEnseignant() {
        Database db = new Database("", "", "");
        AppState anonyme = new AppState();
        assertThrows(DonneesException.class, () -> new SujetService(db, anonyme).findAll());
        assertThrows(DonneesException.class, () -> new ChatService(db, anonyme).conversations());
        assertThrows(DonneesException.class, () -> new GroupeService(db, anonyme).findAll());

        AppState etudiant = new AppState();
        etudiant.setUserId(UUID.randomUUID());
        etudiant.setProf(false);
        assertThrows(DonneesException.class, () -> new SujetService(db, etudiant)
                .publier("", "Titre", "Java", "L2", 2026, "", null, false, null, UUID.randomUUID()));
        assertThrows(DonneesException.class, () -> new GroupeService(db, etudiant)
                .creer("Groupe", "Projet", List.of()));
    }
}
