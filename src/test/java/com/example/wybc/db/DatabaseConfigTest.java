package com.example.wybc.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConfigTest {

    @Test
    void sansConfigurationNeRetombePasSurLocalhost(@TempDir Path tmp) {
        Database.Config cfg = Database.chargerConfiguration(tmp, tmp.resolve("absent.properties"), Map.of());
        assertEquals("", cfg.url());
        Database db = new Database(cfg.url(), cfg.user(), cfg.password());
        assertFalse(db.estConfiguree());
        assertFalse(db.estLocale());
        assertEquals("Non configurée", db.resumeCible());
        assertThrows(DonneesException.class, () -> db.transaction(c -> null));
    }

    @Test
    void normaliseUrlNeonPsqlEtIdentifiantsSpeciaux() {
        Database.Config cfg = Database.normaliser(
                "psql 'postgresql://neondb_owner:motdepasse_factice+c%21@ep-cool-123.eu-central-1.aws.neon.tech/neondb'",
                "", "");
        assertEquals("jdbc:postgresql://ep-cool-123.eu-central-1.aws.neon.tech/neondb?sslmode=require", cfg.url());
        assertEquals("neondb_owner", cfg.user());
        assertEquals("motdepasse_factice+c!", cfg.password());

        Database db = new Database(cfg.url(), cfg.user(), cfg.password());
        assertTrue(db.estConfiguree());
        assertFalse(db.estLocale());
        assertEquals("ep-cool-123.eu-central-1.aws.neon.tech/neondb", db.resumeCible());
    }

    @Test
    void detecteBaseLocaleEtPreserveSslModeExistant() {
        Database locale = new Database("postgres://postgres:secret@localhost:5432/wybc", "", "");
        assertTrue(locale.estConfiguree());
        assertTrue(locale.estLocale());
        assertEquals("jdbc:postgresql://localhost:5432/wybc", locale.url());
        assertEquals("localhost:5432/wybc", locale.resumeCible());

        Database neon = new Database(
                "jdbc:postgresql://ep-x.neon.tech/neondb?sslmode=verify-full&channel_binding=require",
                "neondb_owner", "secret");
        assertEquals("jdbc:postgresql://ep-x.neon.tech/neondb?sslmode=verify-full&channel_binding=require", neon.url());
        assertFalse(neon.estLocale());
    }

    @Test
    void respectePrioriteFichiersEtVariablesEnvironnement(@TempDir Path tmp) throws Exception {
        Path projet = tmp.resolve("projet");
        Files.createDirectories(projet);
        Files.writeString(projet.resolve("db.properties"), """
                db.url=jdbc:postgresql://ep-projet.neon.tech/wybc
                db.user=user_projet
                db.password=pass_projet
                """);
        Files.writeString(projet.resolve(".env"), """
                # Commentaire
                export DATABASE_URL="postgresql://user_env:pass_env@ep-dotenv.neon.tech/neondb?sslmode=require"
                """);
        Path userFile = tmp.resolve("user-db.properties");
        Files.writeString(userFile, """
                db.url=jdbc:postgresql://ep-home.neon.tech/neondb
                db.user=user_home
                db.password=pass_home
                """);

        Database.Config depuisDotEnv = Database.chargerConfiguration(projet, tmp.resolve("absent"), Map.of());
        assertEquals("jdbc:postgresql://ep-dotenv.neon.tech/neondb?sslmode=require", depuisDotEnv.url());

        Database.Config depuisHome = Database.chargerConfiguration(projet, userFile, Map.of());
        assertEquals("jdbc:postgresql://ep-home.neon.tech/neondb?sslmode=require", depuisHome.url());
        assertEquals("user_home", depuisHome.user());
        assertEquals("pass_home", depuisHome.password());

        Database.Config depuisEnv = Database.chargerConfiguration(projet, userFile, Map.of(
                "WYBC_DB_URL", "postgresql://u_var:p_var@ep-var.neon.tech/neondb"
        ));
        assertEquals("jdbc:postgresql://ep-var.neon.tech/neondb?sslmode=require", depuisEnv.url());
        assertEquals("u_var", depuisEnv.user());
        assertEquals("p_var", depuisEnv.password());
    }
}
