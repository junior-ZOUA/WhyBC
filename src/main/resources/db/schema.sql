-- Schéma relationnel de référence WyBC (prêt pour persistance SQLite / H2 / PostgreSQL)

CREATE TABLE IF NOT EXISTS sujets (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    titre           VARCHAR(160) NOT NULL,
    matiere         VARCHAR(100) NOT NULL,
    niveau          VARCHAR(16)  NOT NULL,
    annee           INTEGER      NOT NULL,
    inclut_sujet    BOOLEAN      NOT NULL DEFAULT TRUE,
    inclut_corrige  BOOLEAN      NOT NULL DEFAULT FALSE,
    fichier_sujet   VARCHAR(255) DEFAULT '',
    fichier_corrige VARCHAR(255) DEFAULT '',
    consigne        TEXT         DEFAULT ''
);

CREATE TABLE IF NOT EXISTS groupes (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    nom      VARCHAR(120) NOT NULL UNIQUE,
    type     VARCHAR(40)  NOT NULL,
    detail   VARCHAR(160) NOT NULL,
    membres  INTEGER      NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS messages (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    conversation VARCHAR(120) NOT NULL,
    auteur       VARCHAR(100) NOT NULL,
    contenu      TEXT         NOT NULL,
    cree_le      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
