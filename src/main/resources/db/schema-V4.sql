-- =====================================================================
-- WyBC - Réseau universitaire : script de création PostgreSQL (V4 - données réelles + couche métier complète)
-- MLD initial de 17 tables + 5 tables de données scolaires (22 au total). PostgreSQL 13+ requis
-- Version revue : contrôles renforcés, données réelles, fonctions, triggers, vues et procédures stockées.
-- (gen_random_uuid() est natif depuis la version 13).
-- Les références RGxx renvoient aux règles de gestion du document MCD/MLD.
-- =====================================================================

BEGIN;

-- Recherche floue sur les titres d'épreuves (barre de recherche)
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ---------------------------------------------------------------------
-- 1. TABLES
-- ---------------------------------------------------------------------

-- RG01 à RG05
CREATE TABLE utilisateur (
    id_utilisateur          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    email                   text        NOT NULL,
    mot_de_passe_hash       text        NOT NULL,            -- RG04 : jamais en clair
    nom                     text        NOT NULL,
    prenom                  text        NOT NULL,
    role                    text        NOT NULL,            -- RG02
    avatar_url              text,
    est_actif               boolean     NOT NULL DEFAULT true, -- RG05
    date_creation           timestamptz NOT NULL DEFAULT now(),
    date_modification       timestamptz NOT NULL DEFAULT now(),
    date_derniere_connexion timestamptz,
    CONSTRAINT ck_utilisateur_role  CHECK (role IN ('etudiant', 'enseignant', 'admin')),
    CONSTRAINT ck_utilisateur_email CHECK (email ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$')
);
-- RG01 : e-mail unique, sans tenir compte de la casse
CREATE UNIQUE INDEX uq_utilisateur_email ON utilisateur (lower(email));

CREATE TABLE niveau (
    id_niveau uuid     PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle   text     NOT NULL UNIQUE,
    ordre     smallint NOT NULL
);

CREATE TABLE matiere (
    id_matiere uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle    text NOT NULL UNIQUE
);

CREATE TABLE annee_universitaire (
    id_annee     uuid    PRIMARY KEY DEFAULT gen_random_uuid(),
    libelle      text    NOT NULL UNIQUE,                    -- ex. 2025-2026
    date_debut   date,                       -- NULL si les dates officielles ne sont pas connues
    date_fin     date,
    est_courante boolean NOT NULL DEFAULT false,
    CONSTRAINT ck_annee_dates CHECK (
        (date_debut IS NULL AND date_fin IS NULL)
        OR (date_debut IS NOT NULL AND date_fin IS NOT NULL AND date_fin > date_debut)
    )
);
-- RG07 : une seule année courante
CREATE UNIQUE INDEX uq_annee_courante ON annee_universitaire (est_courante) WHERE est_courante;

-- RG06
CREATE TABLE classe (
    id_classe uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    nom       text NOT NULL,
    id_niveau uuid NOT NULL REFERENCES niveau (id_niveau)               ON DELETE RESTRICT,
    id_annee  uuid NOT NULL REFERENCES annee_universitaire (id_annee)   ON DELETE RESTRICT,
    CONSTRAINT uq_classe_nom_annee UNIQUE (nom, id_annee)
);

-- RG08, RG09
CREATE TABLE inscription (
    id_utilisateur   uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE CASCADE,
    id_classe        uuid        NOT NULL REFERENCES classe (id_classe)           ON DELETE CASCADE,
    date_inscription timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (id_utilisateur, id_classe)
);

-- RG10
CREATE TABLE enseignement (
    id_utilisateur uuid NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE CASCADE,
    id_classe      uuid NOT NULL REFERENCES classe (id_classe)           ON DELETE CASCADE,
    PRIMARY KEY (id_utilisateur, id_classe)
);

-- RG11 à RG13
-- ON DELETE RESTRICT sur l'auteur : à la suppression d'un compte (RG30),
-- on anonymise l'utilisateur au lieu de le supprimer.
CREATE TABLE epreuve (
    id_epreuve        uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    titre             text        NOT NULL,
    annee_epreuve     smallint    NOT NULL,
    statut            text        NOT NULL DEFAULT 'brouillon',
    date_creation     timestamptz NOT NULL DEFAULT now(),
    date_publication  timestamptz,
    date_modification timestamptz NOT NULL DEFAULT now(),
    id_auteur         uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE RESTRICT,
    id_matiere        uuid        NOT NULL REFERENCES matiere (id_matiere)         ON DELETE RESTRICT,
    id_niveau         uuid        NOT NULL REFERENCES niveau (id_niveau)           ON DELETE RESTRICT,
    CONSTRAINT ck_epreuve_statut CHECK (statut IN ('brouillon', 'publie')),
    CONSTRAINT ck_epreuve_annee  CHECK (annee_epreuve BETWEEN 1950 AND 2100),
    CONSTRAINT ck_epreuve_titre  CHECK (btrim(titre) <> ''),
    CONSTRAINT ck_epreuve_publication CHECK (statut <> 'publie' OR date_publication IS NOT NULL)
);

-- RG14
CREATE TABLE fichier_epreuve (
    id_fichier    uuid   PRIMARY KEY DEFAULT gen_random_uuid(),
    type_fichier  text   NOT NULL,
    nom_fichier   text   NOT NULL,
    url           text   NOT NULL,
    taille_octets bigint NOT NULL DEFAULT 0,
    nb_pages      integer,
    id_epreuve    uuid   NOT NULL REFERENCES epreuve (id_epreuve) ON DELETE CASCADE,
    CONSTRAINT ck_fichier_type   CHECK (type_fichier IN ('sujet', 'corrige')),
    CONSTRAINT ck_fichier_taille CHECK (taille_octets >= 0),
    CONSTRAINT ck_fichier_pages  CHECK (nb_pages IS NULL OR nb_pages > 0),
    CONSTRAINT uq_fichier_type_par_epreuve UNIQUE (id_epreuve, type_fichier)
);

-- RG15, RG16
CREATE TABLE acces_epreuve (
    id_epreuve   uuid        NOT NULL REFERENCES epreuve (id_epreuve) ON DELETE CASCADE,
    id_classe    uuid        NOT NULL REFERENCES classe (id_classe)   ON DELETE CASCADE,
    date_partage timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (id_epreuve, id_classe)
);

-- RG17
CREATE TABLE favori (
    id_utilisateur uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE CASCADE,
    id_epreuve     uuid        NOT NULL REFERENCES epreuve (id_epreuve)         ON DELETE CASCADE,
    date_ajout     timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (id_utilisateur, id_epreuve)
);

-- RG18 à RG20, RG31
-- Un groupe de type 'prive' est une discussion entre deux personnes :
-- fermé, sans nom, sans code d'invitation, sans classe.
CREATE TABLE groupe (
    id_groupe       uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    nom             text,
    description     text,
    type_groupe     text        NOT NULL,
    confidentialite text        NOT NULL DEFAULT 'ferme',
    code_invitation text,
    date_creation   timestamptz NOT NULL DEFAULT now(),
    id_createur     uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE RESTRICT,
    id_classe       uuid        REFERENCES classe (id_classe) ON DELETE RESTRICT,
    CONSTRAINT ck_groupe_type CHECK (type_groupe IN ('classe', 'revision', 'projet', 'prive')),
    CONSTRAINT ck_groupe_confidentialite CHECK (confidentialite IN ('ouvert', 'ferme')),
    CONSTRAINT ck_groupe_prive CHECK (
        type_groupe <> 'prive'
        OR (confidentialite = 'ferme' AND nom IS NULL AND code_invitation IS NULL AND id_classe IS NULL)
    ),
    CONSTRAINT ck_groupe_nom CHECK (
        type_groupe = 'prive' OR (nom IS NOT NULL AND btrim(nom) <> '')
    ),
    -- RG20 : un groupe de type classe est lié à une classe
    CONSTRAINT ck_groupe_classe CHECK (type_groupe <> 'classe' OR id_classe IS NOT NULL)
);
-- RG19 : code d'invitation unique
CREATE UNIQUE INDEX uq_groupe_code_invitation ON groupe (code_invitation) WHERE code_invitation IS NOT NULL;

-- RG21, RG22
CREATE TABLE membre_groupe (
    id_groupe             uuid        NOT NULL REFERENCES groupe (id_groupe)           ON DELETE CASCADE,
    id_utilisateur        uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE CASCADE,
    role_membre           text        NOT NULL DEFAULT 'membre',
    date_adhesion         timestamptz NOT NULL DEFAULT now(),
    date_derniere_lecture timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (id_groupe, id_utilisateur),
    CONSTRAINT ck_membre_role CHECK (role_membre IN ('membre', 'admin'))
);

-- RG23
CREATE TABLE evenement (
    id_evenement uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    titre        text        NOT NULL,
    lieu         text,
    date_debut   timestamptz NOT NULL,
    date_fin     timestamptz NOT NULL,
    est_epingle  boolean     NOT NULL DEFAULT false,
    id_groupe    uuid        NOT NULL REFERENCES groupe (id_groupe)           ON DELETE CASCADE,
    id_createur  uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE RESTRICT,
    CONSTRAINT ck_evenement_dates CHECK (date_fin > date_debut)
);

-- RG24 à RG28
-- id_message peut être fourni par l'application (UUID) ; à défaut, la base
-- génère un UUID avec gen_random_uuid().
-- id_client identifie l'appareil émetteur (futur mode hors ligne).
-- date_synchro : le serveur central la remplit à la réception ; la copie
-- locale (SQLite) la laisse NULL tant que le message n'est pas envoyé.
CREATE TABLE message (
    id_message        uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    contenu           text,
    date_envoi        timestamptz NOT NULL DEFAULT now(),
    date_modification timestamptz NOT NULL DEFAULT now(),
    date_suppression  timestamptz,                       -- RG26 : suppression logique
    id_client         uuid,
    date_synchro      timestamptz DEFAULT now(),
    id_groupe         uuid        NOT NULL REFERENCES groupe (id_groupe)           ON DELETE CASCADE,
    id_expediteur     uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE RESTRICT
);

CREATE TABLE piece_jointe (
    id_piece      uuid   PRIMARY KEY DEFAULT gen_random_uuid(),
    nom_fichier   text   NOT NULL,
    url           text   NOT NULL,
    type_mime     text,
    taille_octets bigint NOT NULL DEFAULT 0,
    id_message    uuid   NOT NULL REFERENCES message (id_message) ON DELETE CASCADE,
    CONSTRAINT ck_piece_taille CHECK (taille_octets >= 0)
);

-- RG29
CREATE TABLE notification (
    id_notification   uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    type_notification text        NOT NULL,
    contenu           jsonb       NOT NULL DEFAULT '{}'::jsonb,
    est_lue           boolean     NOT NULL DEFAULT false,
    date_creation     timestamptz NOT NULL DEFAULT now(),
    id_utilisateur    uuid        NOT NULL REFERENCES utilisateur (id_utilisateur) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- 1 BIS. DONNÉES SCOLAIRES IMPORTÉES (enseignants, étudiants, présences)
-- Les comptes de connexion restent dans utilisateur. Les fiches importées
-- peuvent être liées ultérieurement à un compte via id_utilisateur.
-- ---------------------------------------------------------------------

CREATE TABLE enseignant (
    id_enseignant      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code_enseignant    text NOT NULL UNIQUE,
    id_source          integer UNIQUE,             -- identifiant visible dans la fiche source
    civilite           text NOT NULL,
    sexe               text NOT NULL CHECK (sexe IN ('Masculin', 'Féminin')),
    nom                text NOT NULL,
    prenoms            text NOT NULL,
    nationalite        text,
    telephone          text,                       -- texte pour préserver +225 et les zéros initiaux
    email_source       text,                       -- conservé tel que fourni, sans validation destructive
    adresse            text,
    grade              text,
    statut_enseignant  text CHECK (statut_enseignant IN ('Permanent', 'Associé', 'Vacataire')),
    note_import        text,
    id_utilisateur     uuid UNIQUE REFERENCES utilisateur (id_utilisateur) ON DELETE SET NULL
);

CREATE TABLE etudiant (
    id_etudiant          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    numero_source        smallint NOT NULL UNIQUE CHECK (numero_source BETWEEN 1 AND 200),
    matricule            text UNIQUE,
    matricule_a_attribuer boolean NOT NULL DEFAULT false,
    nom_complet          text NOT NULL,
    id_utilisateur       uuid UNIQUE REFERENCES utilisateur (id_utilisateur) ON DELETE SET NULL,
    CONSTRAINT ck_etudiant_matricule_a_attribuer CHECK (
        (matricule IS NULL AND matricule_a_attribuer = true)
        OR (matricule IS NOT NULL AND matricule_a_attribuer = false)
    )
);

-- Inscription académique issue de la liste de classe, indépendante du compte
-- de connexion (qui est représenté par la table inscription d'origine).
CREATE TABLE inscription_scolaire (
    id_etudiant uuid NOT NULL REFERENCES etudiant (id_etudiant) ON DELETE CASCADE,
    id_classe   uuid NOT NULL REFERENCES classe (id_classe) ON DELETE CASCADE,
    PRIMARY KEY (id_etudiant, id_classe)
);

CREATE TABLE seance_cours (
    id_seance      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    id_classe      uuid NOT NULL REFERENCES classe (id_classe) ON DELETE CASCADE,
    id_matiere     uuid NOT NULL REFERENCES matiere (id_matiere) ON DELETE RESTRICT,
    id_enseignant  uuid REFERENCES enseignant (id_enseignant) ON DELETE SET NULL,
    semestre       smallint NOT NULL CHECK (semestre > 0),
    numero_seance  smallint NOT NULL CHECK (numero_seance > 0),
    date_seance    date NOT NULL,
    CONSTRAINT uq_seance_classe_matiere_semestre_numero
        UNIQUE (id_classe, id_matiere, semestre, numero_seance),
    CONSTRAINT uq_seance_id_classe UNIQUE (id_seance, id_classe)
);

CREATE TABLE presence_etudiant (
    id_seance   uuid NOT NULL,
    id_etudiant uuid NOT NULL,
    id_classe   uuid NOT NULL,
    statut      text NOT NULL CHECK (statut IN ('P', 'A', 'AJ')),
    PRIMARY KEY (id_seance, id_etudiant),
    CONSTRAINT fk_presence_seance_classe
        FOREIGN KEY (id_seance, id_classe)
        REFERENCES seance_cours (id_seance, id_classe) ON DELETE CASCADE,
    CONSTRAINT fk_presence_etudiant_classe
        FOREIGN KEY (id_etudiant, id_classe)
        REFERENCES inscription_scolaire (id_etudiant, id_classe) ON DELETE CASCADE
);


-- ---------------------------------------------------------------------
-- 2. INDEX (clés étrangères et requêtes fréquentes)
-- ---------------------------------------------------------------------

CREATE INDEX idx_classe_niveau          ON classe (id_niveau);
CREATE INDEX idx_classe_annee           ON classe (id_annee);
CREATE INDEX idx_inscription_classe     ON inscription (id_classe);
CREATE INDEX idx_enseignement_classe    ON enseignement (id_classe);

CREATE INDEX idx_epreuve_auteur         ON epreuve (id_auteur);
CREATE INDEX idx_epreuve_niveau         ON epreuve (id_niveau);
CREATE INDEX idx_epreuve_filtres        ON epreuve (id_matiere, id_niveau, annee_epreuve DESC) WHERE statut = 'publie';
CREATE INDEX idx_epreuve_titre_trgm     ON epreuve USING gin (titre gin_trgm_ops);
CREATE INDEX idx_acces_epreuve_classe   ON acces_epreuve (id_classe);
CREATE INDEX idx_favori_epreuve         ON favori (id_epreuve);

CREATE INDEX idx_groupe_createur        ON groupe (id_createur);
CREATE INDEX idx_groupe_classe          ON groupe (id_classe);
CREATE INDEX idx_membre_utilisateur     ON membre_groupe (id_utilisateur);
CREATE INDEX idx_evenement_groupe       ON evenement (id_groupe, date_debut);
CREATE INDEX idx_evenement_createur     ON evenement (id_createur);

-- Fil de discussion et synchronisation
CREATE INDEX idx_message_groupe_date    ON message (id_groupe, date_envoi DESC);
CREATE INDEX idx_message_expediteur     ON message (id_expediteur);
CREATE INDEX idx_message_a_synchroniser ON message (id_client) WHERE date_synchro IS NULL;
CREATE INDEX idx_piece_message          ON piece_jointe (id_message);

CREATE INDEX idx_notification_utilisateur ON notification (id_utilisateur, est_lue);

CREATE INDEX idx_inscription_scolaire_classe ON inscription_scolaire (id_classe);
CREATE INDEX idx_seance_classe_date ON seance_cours (id_classe, date_seance);
CREATE INDEX idx_seance_matiere ON seance_cours (id_matiere);
CREATE INDEX idx_seance_enseignant ON seance_cours (id_enseignant);
CREATE INDEX idx_presence_etudiant ON presence_etudiant (id_etudiant);


-- ---------------------------------------------------------------------
-- 3. FONCTIONS ET TRIGGERS
-- ---------------------------------------------------------------------

-- Mise à jour automatique de date_modification
CREATE FUNCTION maj_date_modification() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.date_modification := now();
    RETURN NEW;
END $$;

CREATE TRIGGER trg_utilisateur_modif BEFORE UPDATE ON utilisateur
    FOR EACH ROW EXECUTE FUNCTION maj_date_modification();
CREATE TRIGGER trg_epreuve_modif BEFORE UPDATE ON epreuve
    FOR EACH ROW EXECUTE FUNCTION maj_date_modification();
CREATE TRIGGER trg_message_modif BEFORE UPDATE ON message
    FOR EACH ROW EXECUTE FUNCTION maj_date_modification();

-- RG09, RG10 : seuls les étudiants s'inscrivent, seuls les enseignants enseignent
CREATE FUNCTION trg_verifier_role_classe() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_role text;
BEGIN
    SELECT role INTO v_role FROM utilisateur WHERE id_utilisateur = NEW.id_utilisateur;
    IF TG_TABLE_NAME = 'inscription' AND v_role IS DISTINCT FROM 'etudiant' THEN
        RAISE EXCEPTION 'Seul un etudiant peut etre inscrit a une classe (RG09)';
    ELSIF TG_TABLE_NAME = 'enseignement' AND v_role IS DISTINCT FROM 'enseignant' THEN
        RAISE EXCEPTION 'Seul un enseignant peut etre affecte a une classe (RG10)';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_inscription_role BEFORE INSERT OR UPDATE ON inscription
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_role_classe();
CREATE TRIGGER trg_enseignement_role BEFORE INSERT OR UPDATE ON enseignement
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_role_classe();

-- Empêche une modification de rôle de rendre incohérentes les relations existantes.
-- Les comptes rattachés aux nouvelles fiches étudiant/enseignant conservent aussi leur rôle.
-- Pour changer de rôle, les liens et affectations incompatibles doivent d'abord être retirés.
CREATE FUNCTION trg_verifier_changement_role_utilisateur() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.role IS DISTINCT FROM OLD.role THEN
        IF NEW.role <> 'etudiant' AND EXISTS (
            SELECT 1 FROM etudiant WHERE id_utilisateur = OLD.id_utilisateur
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : ce compte est rattaché à une fiche étudiant';
        END IF;

        IF NEW.role <> 'enseignant' AND EXISTS (
            SELECT 1 FROM enseignant WHERE id_utilisateur = OLD.id_utilisateur
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : ce compte est rattaché à une fiche enseignant';
        END IF;

        IF NEW.role <> 'etudiant' AND EXISTS (
            SELECT 1 FROM inscription WHERE id_utilisateur = OLD.id_utilisateur
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : cet utilisateur possède encore des inscriptions (RG09)';
        END IF;

        IF NEW.role <> 'enseignant' AND EXISTS (
            SELECT 1 FROM enseignement WHERE id_utilisateur = OLD.id_utilisateur
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : cet utilisateur possède encore des affectations (RG10)';
        END IF;

        IF NEW.role <> 'enseignant' AND EXISTS (
            SELECT 1 FROM epreuve WHERE id_auteur = OLD.id_utilisateur
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : cet utilisateur est encore auteur d''épreuves (RG11)';
        END IF;

        IF EXISTS (
            SELECT 1
            FROM membre_groupe mg
            JOIN groupe g ON g.id_groupe = mg.id_groupe
            WHERE mg.id_utilisateur = OLD.id_utilisateur
              AND g.type_groupe = 'prive'
        ) THEN
            RAISE EXCEPTION 'Impossible de changer le role : cet utilisateur participe encore à une discussion privée (RG33)';
        END IF;

        IF NEW.role = 'etudiant' AND EXISTS (
            SELECT 1
            FROM membre_groupe mg
            JOIN groupe g ON g.id_groupe = mg.id_groupe
            WHERE mg.id_utilisateur = OLD.id_utilisateur
              AND g.type_groupe = 'classe'
              AND NOT EXISTS (
                  SELECT 1 FROM inscription i
                  WHERE i.id_utilisateur = OLD.id_utilisateur
                    AND i.id_classe = g.id_classe
              )
        ) THEN
            RAISE EXCEPTION 'Impossible de devenir etudiant : une inscription manque pour un groupe de classe (RG20)';
        END IF;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_utilisateur_role
    BEFORE UPDATE OF role ON utilisateur
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_changement_role_utilisateur();

-- RG11 : seul un enseignant est auteur d'une épreuve
-- + date_publication renseignée automatiquement à la publication
CREATE FUNCTION trg_epreuve_avant_ecriture() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_role text;
BEGIN
    SELECT role INTO v_role FROM utilisateur WHERE id_utilisateur = NEW.id_auteur;
    IF v_role IS DISTINCT FROM 'enseignant' THEN
        RAISE EXCEPTION 'Seul un enseignant peut etre auteur dune epreuve (RG11)';
    END IF;
    IF NEW.statut = 'publie' AND NEW.date_publication IS NULL THEN
        NEW.date_publication := now();
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_epreuve_ecriture BEFORE INSERT OR UPDATE ON epreuve
    FOR EACH ROW EXECUTE FUNCTION trg_epreuve_avant_ecriture();

-- RG14, RG15 : une épreuve publiée a un sujet et au moins une classe autorisée.
-- Contrôle différé en fin de transaction, pour pouvoir insérer l'épreuve,
-- ses fichiers et ses accès dans l'ordre voulu.
CREATE FUNCTION verifier_epreuve_publiee(p_id_epreuve uuid) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_statut text;
BEGIN
    SELECT statut INTO v_statut FROM epreuve WHERE id_epreuve = p_id_epreuve;
    IF NOT FOUND OR v_statut <> 'publie' THEN
        RETURN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM fichier_epreuve
                   WHERE id_epreuve = p_id_epreuve AND type_fichier = 'sujet') THEN
        RAISE EXCEPTION 'Une epreuve publiee doit avoir un fichier sujet (RG14)';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM acces_epreuve WHERE id_epreuve = p_id_epreuve) THEN
        RAISE EXCEPTION 'Une epreuve publiee doit etre partagee avec au moins une classe (RG15)';
    END IF;
END $$;

CREATE FUNCTION trg_verifier_epreuve_publiee() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP <> 'DELETE' THEN
        PERFORM verifier_epreuve_publiee(NEW.id_epreuve);
    END IF;
    IF TG_OP <> 'INSERT' THEN
        PERFORM verifier_epreuve_publiee(OLD.id_epreuve);
    END IF;
    RETURN NULL;
END $$;

CREATE CONSTRAINT TRIGGER ctrg_epreuve_publiee
    AFTER INSERT OR UPDATE ON epreuve
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_epreuve_publiee();
CREATE CONSTRAINT TRIGGER ctrg_fichier_publiee
    AFTER INSERT OR UPDATE OR DELETE ON fichier_epreuve
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_epreuve_publiee();
CREATE CONSTRAINT TRIGGER ctrg_acces_publiee
    AFTER INSERT OR UPDATE OR DELETE ON acces_epreuve
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_epreuve_publiee();

-- RG16 : visibilité d'une épreuve pour un utilisateur
CREATE FUNCTION epreuve_visible(p_id_utilisateur uuid, p_id_epreuve uuid) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (
        SELECT 1
        FROM epreuve e
        WHERE e.id_epreuve = p_id_epreuve
          AND (
              e.id_auteur = p_id_utilisateur
              OR (e.statut = 'publie' AND EXISTS (
                    SELECT 1
                    FROM acces_epreuve a
                    JOIN inscription i ON i.id_classe = a.id_classe
                    WHERE a.id_epreuve = e.id_epreuve
                      AND i.id_utilisateur = p_id_utilisateur))
          )
    );
$$;

-- Liste des épreuves visibles par un utilisateur (écran Bibliothèque)
CREATE FUNCTION epreuves_visibles(p_id_utilisateur uuid) RETURNS SETOF epreuve
LANGUAGE sql STABLE AS $$
    SELECT e.*
    FROM epreuve e
    WHERE e.id_auteur = p_id_utilisateur
       OR (e.statut = 'publie' AND EXISTS (
            SELECT 1
            FROM acces_epreuve a
            JOIN inscription i ON i.id_classe = a.id_classe
            WHERE a.id_epreuve = e.id_epreuve
              AND i.id_utilisateur = p_id_utilisateur));
$$;

-- RG17 : favori uniquement sur une épreuve accessible
CREATE FUNCTION trg_verifier_favori() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT epreuve_visible(NEW.id_utilisateur, NEW.id_epreuve) THEN
        RAISE EXCEPTION 'Cette epreuve nest pas accessible a cet utilisateur (RG17)';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_favori_acces
    BEFORE INSERT OR UPDATE OF id_utilisateur, id_epreuve ON favori
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_favori();

-- RG21 : le créateur d'un groupe (hors discussion privée) en devient administrateur
CREATE FUNCTION trg_groupe_createur_admin() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.type_groupe <> 'prive' THEN
        INSERT INTO membre_groupe (id_groupe, id_utilisateur, role_membre)
        VALUES (NEW.id_groupe, NEW.id_createur, 'admin');
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_groupe_admin AFTER INSERT ON groupe
    FOR EACH ROW EXECUTE FUNCTION trg_groupe_createur_admin();

-- Le type et le créateur définissent l'identité du groupe : ils sont immuables.
-- Le rattachement d'un groupe de classe peut changer uniquement si tous ses
-- étudiants membres sont également inscrits dans la nouvelle classe.
CREATE FUNCTION trg_proteger_structure_groupe() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.type_groupe IS DISTINCT FROM OLD.type_groupe THEN
        RAISE EXCEPTION 'Le type d''un groupe ne peut pas être modifié après sa création';
    END IF;

    IF NEW.id_createur IS DISTINCT FROM OLD.id_createur THEN
        RAISE EXCEPTION 'Le createur d''un groupe ne peut pas être modifié';
    END IF;

    IF NEW.type_groupe = 'classe'
       AND NEW.id_classe IS DISTINCT FROM OLD.id_classe
       AND EXISTS (
           SELECT 1
           FROM membre_groupe mg
           JOIN utilisateur u ON u.id_utilisateur = mg.id_utilisateur
           WHERE mg.id_groupe = OLD.id_groupe
             AND u.role = 'etudiant'
             AND NOT EXISTS (
                 SELECT 1 FROM inscription i
                 WHERE i.id_utilisateur = mg.id_utilisateur
                   AND i.id_classe = NEW.id_classe
             )
       ) THEN
        RAISE EXCEPTION 'Impossible de rattacher le groupe : certains etudiants ne sont pas inscrits dans la nouvelle classe (RG20)';
    END IF;

    RETURN NEW;
END $$;

CREATE TRIGGER trg_groupe_structure
    BEFORE UPDATE ON groupe
    FOR EACH ROW EXECUTE FUNCTION trg_proteger_structure_groupe();

-- RG21, RG31 : un groupe a au moins un admin ; une discussion privée a exactement 2 membres.
-- Contrôle différé en fin de transaction.
CREATE FUNCTION verifier_membres_groupe(p_id_groupe uuid) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_type          text;
    v_createur      uuid;
    v_nb            integer;
    v_admin         integer;
    v_createur_membre integer;
BEGIN
    SELECT type_groupe, id_createur
      INTO v_type, v_createur
      FROM groupe
     WHERE id_groupe = p_id_groupe;
    IF NOT FOUND THEN
        RETURN;
    END IF;

    SELECT count(*),
           count(*) FILTER (WHERE role_membre = 'admin'),
           count(*) FILTER (WHERE id_utilisateur = v_createur)
      INTO v_nb, v_admin, v_createur_membre
      FROM membre_groupe
     WHERE id_groupe = p_id_groupe;

    IF v_type = 'prive' AND (v_nb <> 2 OR v_createur_membre <> 1) THEN
        RAISE EXCEPTION 'Une discussion privee doit avoir exactement deux membres, dont son createur (RG31)';
    ELSIF v_type <> 'prive' AND v_admin < 1 THEN
        RAISE EXCEPTION 'Un groupe doit avoir au moins un administrateur (RG21)';
    END IF;
END $$;

CREATE FUNCTION trg_verifier_membres_groupe() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_TABLE_NAME = 'groupe' THEN
        PERFORM verifier_membres_groupe(NEW.id_groupe);
        RETURN NULL;
    END IF;
    IF TG_OP <> 'DELETE' THEN
        PERFORM verifier_membres_groupe(NEW.id_groupe);
    END IF;
    IF TG_OP <> 'INSERT' THEN
        PERFORM verifier_membres_groupe(OLD.id_groupe);
    END IF;
    RETURN NULL;
END $$;

CREATE CONSTRAINT TRIGGER ctrg_groupe_membres
    AFTER INSERT ON groupe
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_membres_groupe();
CREATE CONSTRAINT TRIGGER ctrg_membre_groupe
    AFTER INSERT OR UPDATE OR DELETE ON membre_groupe
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_membres_groupe();

-- RG33 : une discussion privée relie un étudiant à un enseignant qui enseigne
-- dans au moins une classe à laquelle cet étudiant est inscrit.
CREATE FUNCTION peut_ecrire_en_prive(p_utilisateur_a uuid, p_utilisateur_b uuid)
RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT EXISTS (
        SELECT 1
        FROM inscription i
        JOIN enseignement ens ON ens.id_classe = i.id_classe
        JOIN utilisateur etu
          ON etu.id_utilisateur = i.id_utilisateur
         AND etu.role = 'etudiant'
        JOIN utilisateur prof
          ON prof.id_utilisateur = ens.id_utilisateur
         AND prof.role = 'enseignant'
        WHERE (i.id_utilisateur = p_utilisateur_a AND ens.id_utilisateur = p_utilisateur_b)
           OR (i.id_utilisateur = p_utilisateur_b AND ens.id_utilisateur = p_utilisateur_a)
    );
$$;

-- RG20 : seuls les étudiants inscrits à la classe rejoignent un groupe de type classe
-- RG33 : dans une discussion privée, l'invité doit être joignable par le créateur
CREATE FUNCTION trg_verifier_membre_groupe_classe() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_type      text;
    v_classe    uuid;
    v_role      text;
    v_createur  uuid;
    v_cle_paire text;
BEGIN
    SELECT type_groupe, id_classe, id_createur
      INTO v_type, v_classe, v_createur
      FROM groupe WHERE id_groupe = NEW.id_groupe;

    IF v_type = 'prive' AND NEW.id_utilisateur <> v_createur THEN
        IF NOT peut_ecrire_en_prive(v_createur, NEW.id_utilisateur) THEN
            RAISE EXCEPTION 'Une discussion privee doit relier un etudiant a un enseignant de ses classes (RG33)';
        END IF;

        -- Sérialise la création d'une discussion pour une même paire et empêche
        -- les doublons, y compris lorsque la fonction dédiée n'est pas utilisée.
        v_cle_paire := least(v_createur::text, NEW.id_utilisateur::text)
                       || ':' || greatest(v_createur::text, NEW.id_utilisateur::text);
        PERFORM pg_advisory_xact_lock(hashtextextended(v_cle_paire, 0));

        IF EXISTS (
            SELECT 1
            FROM groupe g
            WHERE g.type_groupe = 'prive'
              AND g.id_groupe <> NEW.id_groupe
              AND EXISTS (
                  SELECT 1 FROM membre_groupe m
                  WHERE m.id_groupe = g.id_groupe
                    AND m.id_utilisateur = v_createur
              )
              AND EXISTS (
                  SELECT 1 FROM membre_groupe m
                  WHERE m.id_groupe = g.id_groupe
                    AND m.id_utilisateur = NEW.id_utilisateur
              )
        ) THEN
            RAISE EXCEPTION 'Une discussion privee existe deja entre ces deux utilisateurs';
        END IF;
    END IF;

    IF v_type = 'classe' THEN
        SELECT role INTO v_role
        FROM utilisateur WHERE id_utilisateur = NEW.id_utilisateur;

        IF v_role = 'etudiant' AND NOT EXISTS (
            SELECT 1 FROM inscription
            WHERE id_utilisateur = NEW.id_utilisateur
              AND id_classe = v_classe
        ) THEN
            RAISE EXCEPTION 'Groupe reserve aux etudiants inscrits a la classe (RG20)';
        END IF;
    END IF;

    RETURN NEW;
END $$;

CREATE TRIGGER trg_membre_groupe_classe
    BEFORE INSERT OR UPDATE OF id_groupe, id_utilisateur ON membre_groupe
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_membre_groupe_classe();

-- RG31, RG32 : création (ou récupération) d'une discussion privée entre deux utilisateurs.
-- À utiliser plutôt qu'un INSERT direct pour garantir l'unicité par paire.
CREATE FUNCTION creer_discussion_privee(p_utilisateur_a uuid, p_utilisateur_b uuid) RETURNS uuid
LANGUAGE plpgsql AS $$
DECLARE
    v_id uuid;
BEGIN
    IF p_utilisateur_a IS NULL OR p_utilisateur_b IS NULL THEN
        RAISE EXCEPTION 'Les deux utilisateurs sont obligatoires pour une discussion privee';
    END IF;

    IF p_utilisateur_a = p_utilisateur_b THEN
        RAISE EXCEPTION 'Une discussion privee necessite deux utilisateurs differents';
    END IF;

    IF NOT peut_ecrire_en_prive(p_utilisateur_a, p_utilisateur_b) THEN
        RAISE EXCEPTION 'Une discussion privee doit relier un etudiant a un enseignant de ses classes (RG33)';
    END IF;

    -- Évite deux créations simultanées pour la même paire
    PERFORM pg_advisory_xact_lock(
        hashtextextended(least(p_utilisateur_a::text, p_utilisateur_b::text)
                         || ':' || greatest(p_utilisateur_a::text, p_utilisateur_b::text), 0));

    SELECT g.id_groupe INTO v_id
      FROM groupe g
     WHERE g.type_groupe = 'prive'
       AND EXISTS (SELECT 1 FROM membre_groupe m
                    WHERE m.id_groupe = g.id_groupe AND m.id_utilisateur = p_utilisateur_a)
       AND EXISTS (SELECT 1 FROM membre_groupe m
                    WHERE m.id_groupe = g.id_groupe AND m.id_utilisateur = p_utilisateur_b)
     LIMIT 1;
    IF v_id IS NOT NULL THEN
        RETURN v_id;
    END IF;

    INSERT INTO groupe (type_groupe, confidentialite, id_createur)
    VALUES ('prive', 'ferme', p_utilisateur_a)
    RETURNING id_groupe INTO v_id;

    INSERT INTO membre_groupe (id_groupe, id_utilisateur, role_membre)
    VALUES (v_id, p_utilisateur_a, 'membre'),
           (v_id, p_utilisateur_b, 'membre');
    RETURN v_id;
END $$;

-- RG23 : seul un admin du groupe peut épingler un événement
CREATE FUNCTION trg_verifier_evenement() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.est_epingle AND NOT EXISTS (
           SELECT 1 FROM membre_groupe
            WHERE id_groupe = NEW.id_groupe
              AND id_utilisateur = NEW.id_createur
              AND role_membre = 'admin') THEN
        RAISE EXCEPTION 'Seul un administrateur du groupe peut epingler un evenement (RG23)';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_evenement_epingle
    BEFORE INSERT OR UPDATE OF est_epingle, id_groupe, id_createur ON evenement
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_evenement();

-- RG24 : seul un membre du groupe peut y écrire
CREATE FUNCTION trg_verifier_expediteur() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM membre_groupe
                    WHERE id_groupe = NEW.id_groupe AND id_utilisateur = NEW.id_expediteur) THEN
        RAISE EXCEPTION 'Lexpediteur nest pas membre de ce groupe (RG24)';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER trg_message_expediteur
    BEFORE INSERT OR UPDATE OF id_groupe, id_expediteur ON message
    FOR EACH ROW EXECUTE FUNCTION trg_verifier_expediteur();

-- RG25 : un message contient du texte ou au moins une pièce jointe (contrôle différé)
CREATE FUNCTION verifier_message_non_vide(p_id_message uuid) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_contenu text;
BEGIN
    SELECT contenu INTO v_contenu FROM message WHERE id_message = p_id_message;
    IF NOT FOUND THEN
        RETURN;
    END IF;
    IF (v_contenu IS NULL OR btrim(v_contenu) = '')
       AND NOT EXISTS (SELECT 1 FROM piece_jointe WHERE id_message = p_id_message) THEN
        RAISE EXCEPTION 'Un message doit contenir du texte ou une piece jointe (RG25)';
    END IF;
END $$;

CREATE FUNCTION trg_verifier_message_non_vide() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP <> 'DELETE' THEN
        PERFORM verifier_message_non_vide(NEW.id_message);
    END IF;
    IF TG_OP <> 'INSERT' THEN
        PERFORM verifier_message_non_vide(OLD.id_message);
    END IF;
    RETURN NULL;
END $$;

CREATE CONSTRAINT TRIGGER ctrg_message_non_vide
    AFTER INSERT OR UPDATE ON message
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_message_non_vide();
CREATE CONSTRAINT TRIGGER ctrg_piece_non_vide
    AFTER INSERT OR UPDATE OR DELETE ON piece_jointe
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    EXECUTE FUNCTION trg_verifier_message_non_vide();


-- ---------------------------------------------------------------------
-- 3 BIS. CONTRÔLE DU RATTACHEMENT DES FICHES AUX COMPTES UTILISATEUR
-- ---------------------------------------------------------------------
CREATE FUNCTION verifier_role_compte_fiche() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_role text;
    v_role_attendu text;
BEGIN
    IF NEW.id_utilisateur IS NULL THEN
        RETURN NEW;
    END IF;

    SELECT role INTO v_role
    FROM utilisateur
    WHERE id_utilisateur = NEW.id_utilisateur;

    IF TG_TABLE_NAME = 'etudiant' THEN
        v_role_attendu := 'etudiant';
    ELSE
        v_role_attendu := 'enseignant';
    END IF;

    IF v_role IS DISTINCT FROM v_role_attendu THEN
        RAISE EXCEPTION 'Le compte associé à la fiche % doit avoir le rôle %',
            TG_TABLE_NAME, v_role_attendu;
    END IF;

    RETURN NEW;
END $$;

CREATE TRIGGER trg_etudiant_role_compte
    BEFORE INSERT OR UPDATE OF id_utilisateur ON etudiant
    FOR EACH ROW EXECUTE FUNCTION verifier_role_compte_fiche();

CREATE TRIGGER trg_enseignant_role_compte
    BEFORE INSERT OR UPDATE OF id_utilisateur ON enseignant
    FOR EACH ROW EXECUTE FUNCTION verifier_role_compte_fiche();

-- ---------------------------------------------------------------------
-- 4. VUES (compteurs calculés, jamais stockés)
-- ---------------------------------------------------------------------

-- RG27 : messages non lus par utilisateur et par groupe
CREATE VIEW v_messages_non_lus AS
SELECT mg.id_utilisateur,
       mg.id_groupe,
       count(m.id_message) AS nb_non_lus
FROM membre_groupe mg
LEFT JOIN message m
       ON m.id_groupe = mg.id_groupe
      AND m.id_expediteur <> mg.id_utilisateur
      AND m.date_suppression IS NULL
      AND m.date_envoi > mg.date_derniere_lecture
GROUP BY mg.id_utilisateur, mg.id_groupe;

-- Chiffres de l'accueil étudiant
CREATE VIEW v_stats_etudiant AS
SELECT u.id_utilisateur,
       (SELECT COALESCE(sum(v.nb_non_lus), 0)
          FROM v_messages_non_lus v WHERE v.id_utilisateur = u.id_utilisateur) AS messages_non_lus,
       (SELECT count(*) FROM membre_groupe mg
         WHERE mg.id_utilisateur = u.id_utilisateur)                           AS groupes_rejoints,
       (SELECT count(*) FROM favori f
         WHERE f.id_utilisateur = u.id_utilisateur)                            AS ressources_enregistrees
FROM utilisateur u
WHERE u.role = 'etudiant';

-- Chiffres de l'accueil enseignant
CREATE VIEW v_stats_enseignant AS
SELECT u.id_utilisateur,
       (SELECT count(*)
          FROM enseignement e
          JOIN classe c ON c.id_classe = e.id_classe
          JOIN annee_universitaire a ON a.id_annee = c.id_annee AND a.est_courante
         WHERE e.id_utilisateur = u.id_utilisateur)                            AS classes_actives,
       (SELECT count(DISTINCT i.id_utilisateur)
          FROM enseignement e
          JOIN classe c ON c.id_classe = e.id_classe
          JOIN annee_universitaire a ON a.id_annee = c.id_annee AND a.est_courante
          JOIN inscription i ON i.id_classe = e.id_classe
         WHERE e.id_utilisateur = u.id_utilisateur)                            AS etudiants_inscrits,
       (SELECT count(*) FROM epreuve ep
         WHERE ep.id_auteur = u.id_utilisateur AND ep.statut = 'publie')       AS epreuves_publiees
FROM utilisateur u
WHERE u.role = 'enseignant';

-- ---------------------------------------------------------------------
-- 5. DONNÉES DE RÉFÉRENCE
-- ---------------------------------------------------------------------

INSERT INTO niveau (libelle, ordre) VALUES
    ('Licence 1', 1),
    ('Licence 2', 2),
    ('Licence 3', 3),
    ('Master 1',  4),
    ('Master 2',  5);

-- ---------------------------------------------------------------------
-- 6. DONNÉES RÉELLES FOURNIES (année 2026-2027, L2 Computer Science)
-- ---------------------------------------------------------------------

-- Les dates officielles de début/fin de l'année académique ne figurent pas
-- dans les documents : elles restent NULL plutôt que d'être inventées.
UPDATE annee_universitaire
SET est_courante = false
WHERE est_courante = true AND libelle <> '2026-2027';

INSERT INTO annee_universitaire (libelle, date_debut, date_fin, est_courante)
VALUES ('2026-2027', NULL, NULL, true)
ON CONFLICT (libelle) DO UPDATE
SET est_courante = EXCLUDED.est_courante;

INSERT INTO matiere (libelle)
VALUES ('Développement Java')
ON CONFLICT (libelle) DO NOTHING;

INSERT INTO classe (nom, id_niveau, id_annee)
SELECT 'Computer Science', n.id_niveau, a.id_annee
FROM niveau n
JOIN annee_universitaire a ON a.libelle = '2026-2027'
WHERE n.libelle = 'Licence 2'
ON CONFLICT (nom, id_annee) DO NOTHING;

-- 6.1 Fiches enseignants. Les chaînes sont conservées comme dans la source.
INSERT INTO enseignant (
    code_enseignant, id_source, civilite, sexe, nom, prenoms,
    nationalite, telephone, email_source, adresse, grade,
    statut_enseignant, note_import
)
VALUES
    ('ENS001', '1', 'Dr', 'Masculin', 'Koffi', 'Armand', 'Ivoirienne', '+225 07 11 22 33 01', 'armand.koffi@exemple.ci', 'Cocody, Abidjan', 'Maître de conférences', 'Permanent', NULL),
    ('ENS002', '2', 'M.', 'Masculin', 'Touré', 'Ibrahim', 'Ivoirienne', '+225 07 11 22 33 02', 'ibrahim.toure@exemple.ci', 'Yopougon, Abidjan', 'Maître-assistant', 'Permanent', NULL),
    ('ENS003', '3', 'Mme', 'Féminin', 'N''Guessan', 'Adjoua Rosine', 'Ivoirienne', '+225 05 44 55 66 03', 'rosine.nguessan@exemple.ci', 'Marcory, Abidjan', 'Maître-assistant', 'Permanent', NULL),
    ('ENS004', '4', 'Pr', 'Masculin', 'Ouattara', 'JEAN', 'Ivoirienne', '+225 01 77 93 63', 'souley mane.ouattara@exemple.ci', 'Plateau, Abidjan', 'Professeur titulaire', 'Associé', 'Courriel retranscrit avec un espace : à vérifier auprès de la source.'),
    ('ENS005', '5', 'M.', 'Masculin', 'Bamba', 'Yacouba', 'Ivoirienne', '+225 07 22 33 44 05', 'yacouba.bamba@exemple.ci', 'Abob, Abidjan', 'Assistant', 'Vacataire', 'Adresse retranscrite « Abob » telle quelle : à confirmer.'),
    ('ENS006', '8', 'M.', 'Masculin', 'KOUADIO', 'AIDMOND', 'ivoirienne', '09876543', 'AIDMOND@gmail.com', 'COCODY', 'Professeur titulaire', 'Permanent', NULL),
    ('ENS007', '9', 'Mme', 'Féminin', 'KOUAME', 'MARINE', 'ivoirienne', '234567890', 'MARINE@gmail.com', 'BONOUA', 'Professeur titulaire', 'Vacataire', NULL)
ON CONFLICT (code_enseignant) DO UPDATE SET
    id_source = EXCLUDED.id_source,
    civilite = EXCLUDED.civilite,
    sexe = EXCLUDED.sexe,
    nom = EXCLUDED.nom,
    prenoms = EXCLUDED.prenoms,
    nationalite = EXCLUDED.nationalite,
    telephone = EXCLUDED.telephone,
    email_source = EXCLUDED.email_source,
    adresse = EXCLUDED.adresse,
    grade = EXCLUDED.grade,
    statut_enseignant = EXCLUDED.statut_enseignant,
    note_import = EXCLUDED.note_import;

-- 6.2 Liste des étudiants (noms complets conservés tels que retranscrits).
-- Le matricule de la ligne 23 est à attribuer ; il est laissé à NULL.
INSERT INTO etudiant (numero_source, matricule, nom_complet, matricule_a_attribuer)
VALUES
    (1, 'IIT-0606', 'ADON LOÏC OTNIEL', false),
    (2, 'IIT-0454', 'ADOU KOBENAN HABBIB EMMANUEL', false),
    (3, 'IIT-0430', 'AGAMAH KOSSI MAMADI KARL-ELVIS', false),
    (4, 'IIT-0370', 'AKRE AGOUASSE STEVE MAC AUREL', false),
    (5, 'IIT-0375', 'ALLADAYE CHRISTIAN TOLIDJI URIEL', false),
    (6, 'IIT-0503', 'ANVO AMON EMERAUDE MURIELLE', false),
    (7, 'IIT-0402', 'ATOUKOUVI AFI ANNE CHRISTELLE', false),
    (8, 'IIT-0453', 'BAZIE SYLVIE JOSIANE', false),
    (9, 'IIT-0412', 'BIAGOU ELISE MARC-AUREL REGIS', false),
    (10, 'IIT-0359', 'BLE GOUDE LAURENT CHARLES JUNIOR', false),
    (11, 'IIT-0400', 'COULIBALY TENENA LOUIS MELVINE', false),
    (12, 'IIT-0455', 'DE BLAISE N''DA AMETCHI PIERRE-JONATHAN', false),
    (13, 'IIT-0410', 'DIABAGATE ILIAS HASSANE', false),
    (14, 'IIT-0429', 'DJOCROU ROMEO CHRIS EMMANUEL', false),
    (15, 'IIT-0372', 'EDERE HERVE REGINA', false),
    (16, 'IIT-0364', 'EHOUSSOU BOMAN-N''GOUAN OINT PHANUEL', false),
    (17, 'IIT-0383', 'ESSANE JEAN-NOEL', false),
    (18, 'IIT-0356', 'EZOUA EMIAN CHRIST ESLI', false),
    (19, 'IIT-0365', 'GODE AYEKPA EPIPHANIE MARIE-STELLA RACHEL', false),
    (20, 'IIT-0355', 'KADJO KADJO JOEL TIMOTHEE', false),
    (21, 'IIT-0556', 'KAMAGATE KHADY DJAMILA NAMIZATA', false),
    (22, 'IIT-0404', 'KODJA MAHOUGNON ESTHER', false),
    (23, NULL, 'KONATE ABDOUL KARIM', true),
    (24, 'IIT-0345', 'KONE KHALIF-AARON', false),
    (25, 'IIT-0350', 'KOUADIO KETSIA MARIE-AUDE AFFOUA', false),
    (26, 'IIT-0449', 'KOUADIO N''DJABLIH KESSIE URIEL JEAN-MARTIN', false),
    (27, 'IIT-0363', 'KOUAKOU GRACE ELIANE', false),
    (28, 'IIT-0413', 'KOUAME RANIYA MARIE CARMEL', false),
    (29, 'IIT-0422', 'KOUASSI ADONIS KOUAKOU JANSENIUS', false),
    (30, 'IIT-0394', 'N''CHO N''CHACOU CHRIS-ROLAND PATRICE', false),
    (31, 'IIT-0444', 'N''DOLI MOAYE MARIE EUNICE NAOMI', false),
    (32, 'IIT-0348', 'N''DOUA KACOU PAUL ISRAEL', false),
    (33, 'IIT-0417', 'N''GORAN LAEL JEAN CHARLES', false),
    (34, 'IIT-0339', 'N''GUETTA CHRIST EMMANUEL', false),
    (35, 'IIT-0391', 'OGOUBIYI ABDOUL MIFDOL FOLAHANMI ADIO FIACRE', false),
    (36, 'IIT-0418', 'OUATTARA PEBARGNANA NOURDINE', false),
    (37, 'IIT-0398', 'OULAYE DAPLE EVARISTE', false),
    (38, 'IIT-0378', 'PALE SIE STEVEN LERICHE HERVE', false),
    (39, 'IIT-0357', 'SAKI DJOROU CHRIS ADONIS', false),
    (40, 'IIT-0438', 'SERI ZADJE ANGE MICHAEL EMERSON', false),
    (41, 'IIT-0373', 'SEYNOU FATIM', false),
    (42, 'IIT-0371', 'SIHOULI YOGNE JEAN-HOREB', false),
    (43, 'IIT-0415', 'SILUE GNENEMA ABOUBACAR KADER', false),
    (44, 'IIT-0384', 'TAH GUELASSE ARIEL YOHANN MONDESIR', false),
    (45, 'IIT-0409', 'TAYE CHRIST EMMANUEL', false),
    (46, 'IIT-0591', 'TIESSE LOU NANZIE ALLIANCE SEPHORA PRECIEUSE', false),
    (47, 'IIT-0366', 'VRY LOBA JOSUE BENJAMIN', false),
    (48, 'IIT-0419', 'YAPO BIENVENU CEDRICK BAKARY', false),
    (49, 'IIT-0414', 'YAPO SOUKOULE CHEICK OUMAR JORDAN', false),
    (50, 'IIT-0340', 'YOBOUET JEAN LUC DELOR KASSIE', false),
    (51, 'IIT-0458', 'ZOUA JEAN YVES JUNIOR', false)
ON CONFLICT (numero_source) DO UPDATE SET
    matricule = EXCLUDED.matricule,
    nom_complet = EXCLUDED.nom_complet,
    matricule_a_attribuer = EXCLUDED.matricule_a_attribuer;

-- 6.3 Inscription des 51 étudiants dans la classe concernée.
INSERT INTO inscription_scolaire (id_etudiant, id_classe)
SELECT e.id_etudiant, c.id_classe
FROM etudiant e
CROSS JOIN classe c
JOIN annee_universitaire a ON a.id_annee = c.id_annee
JOIN niveau n ON n.id_niveau = c.id_niveau
WHERE c.nom = 'Computer Science'
  AND a.libelle = '2026-2027'
  AND n.libelle = 'Licence 2'
ON CONFLICT (id_etudiant, id_classe) DO NOTHING;

-- 6.4 Deux séances relevées sur la fiche de présence.
-- id_enseignant reste NULL : les documents ne désignent pas le responsable du cours.
INSERT INTO seance_cours (
    id_classe, id_matiere, semestre, numero_seance, date_seance
)
SELECT c.id_classe, m.id_matiere, 3, v.numero_seance, v.date_seance
FROM classe c
JOIN annee_universitaire a ON a.id_annee = c.id_annee
JOIN niveau n ON n.id_niveau = c.id_niveau
CROSS JOIN matiere m
CROSS JOIN (VALUES
    (1::smallint, DATE '2026-12-04'),
    (2::smallint, DATE '2026-12-11')
) AS v(numero_seance, date_seance)
WHERE c.nom = 'Computer Science'
  AND a.libelle = '2026-2027'
  AND n.libelle = 'Licence 2'
  AND m.libelle = 'Développement Java'
ON CONFLICT (id_classe, id_matiere, semestre, numero_seance)
DO UPDATE SET date_seance = EXCLUDED.date_seance;

-- 6.5 Présences - séance 1 (04/12/2026).
WITH donnees(numero_source, statut) AS (
    VALUES
    (1, 'P'),
    (2, 'A'),
    (3, 'P'),
    (4, 'P'),
    (5, 'P'),
    (6, 'P'),
    (7, 'P'),
    (8, 'P'),
    (9, 'A'),
    (10, 'P'),
    (11, 'AJ'),
    (12, 'P'),
    (13, 'P'),
    (14, 'P'),
    (15, 'AJ'),
    (16, 'P'),
    (17, 'P'),
    (18, 'A'),
    (19, 'P'),
    (20, 'P'),
    (21, 'P'),
    (22, 'P'),
    (23, 'P'),
    (24, 'A'),
    (25, 'P'),
    (26, 'AJ'),
    (27, 'AJ'),
    (28, 'P'),
    (29, 'P'),
    (30, 'P'),
    (31, 'P'),
    (32, 'P'),
    (33, 'P'),
    (34, 'P'),
    (35, 'A'),
    (36, 'A'),
    (37, 'P'),
    (38, 'A'),
    (39, 'P'),
    (40, 'P'),
    (41, 'P'),
    (42, 'P'),
    (43, 'P'),
    (44, 'P'),
    (45, 'P'),
    (46, 'P'),
    (47, 'P'),
    (48, 'P'),
    (49, 'A'),
    (50, 'P'),
    (51, 'P')
)
INSERT INTO presence_etudiant (id_seance, id_etudiant, id_classe, statut)
SELECT s.id_seance, e.id_etudiant, s.id_classe, d.statut
FROM donnees d
JOIN etudiant e ON e.numero_source = d.numero_source
JOIN classe c ON c.nom = 'Computer Science'
JOIN niveau n ON n.id_niveau = c.id_niveau AND n.libelle = 'Licence 2'
JOIN annee_universitaire a ON a.id_annee = c.id_annee AND a.libelle = '2026-2027'
JOIN matiere m ON m.libelle = 'Développement Java'
JOIN seance_cours s ON s.id_classe = c.id_classe
                  AND s.id_matiere = m.id_matiere
                  AND s.semestre = 3
                  AND s.numero_seance = 1
ON CONFLICT (id_seance, id_etudiant) DO UPDATE SET statut = EXCLUDED.statut;

-- 6.6 Présences - séance 2 (11/12/2026).
WITH donnees(numero_source, statut) AS (
    VALUES
    (1, 'A'),
    (2, 'A'),
    (3, 'P'),
    (4, 'AJ'),
    (5, 'P'),
    (6, 'P'),
    (7, 'P'),
    (8, 'P'),
    (9, 'P'),
    (10, 'P'),
    (11, 'P'),
    (12, 'P'),
    (13, 'P'),
    (14, 'P'),
    (15, 'P'),
    (16, 'P'),
    (17, 'P'),
    (18, 'P'),
    (19, 'P'),
    (20, 'P'),
    (21, 'P'),
    (22, 'A'),
    (23, 'P'),
    (24, 'A'),
    (25, 'P'),
    (26, 'P'),
    (27, 'AJ'),
    (28, 'P'),
    (29, 'P'),
    (30, 'P'),
    (31, 'P'),
    (32, 'P'),
    (33, 'P'),
    (34, 'A'),
    (35, 'P'),
    (36, 'A'),
    (37, 'P'),
    (38, 'P'),
    (39, 'P'),
    (40, 'P'),
    (41, 'P'),
    (42, 'P'),
    (43, 'P'),
    (44, 'P'),
    (45, 'P'),
    (46, 'P'),
    (47, 'AJ'),
    (48, 'P'),
    (49, 'A'),
    (50, 'P'),
    (51, 'P')
)
INSERT INTO presence_etudiant (id_seance, id_etudiant, id_classe, statut)
SELECT s.id_seance, e.id_etudiant, s.id_classe, d.statut
FROM donnees d
JOIN etudiant e ON e.numero_source = d.numero_source
JOIN classe c ON c.nom = 'Computer Science'
JOIN niveau n ON n.id_niveau = c.id_niveau AND n.libelle = 'Licence 2'
JOIN annee_universitaire a ON a.id_annee = c.id_annee AND a.libelle = '2026-2027'
JOIN matiere m ON m.libelle = 'Développement Java'
JOIN seance_cours s ON s.id_classe = c.id_classe
                  AND s.id_matiere = m.id_matiere
                  AND s.semestre = 3
                  AND s.numero_seance = 2
ON CONFLICT (id_seance, id_etudiant) DO UPDATE SET statut = EXCLUDED.statut;

-- 6.7 Contrôle des volumes et des totaux transcrits depuis la fiche PDF.
DO $$
DECLARE
    v_enseignants integer;
    v_etudiants integer;
    v_seances integer;
    v_presences integer;
    v_p1 integer;
    v_p2 integer;
    v_abs1 integer;
    v_abs2 integer;
BEGIN
    SELECT count(*) INTO v_enseignants
    FROM enseignant
    WHERE code_enseignant IN ('ENS001', 'ENS002', 'ENS003', 'ENS004', 'ENS005', 'ENS006', 'ENS007');

    SELECT count(*) INTO v_etudiants
    FROM etudiant
    WHERE numero_source BETWEEN 1 AND 51;

    SELECT count(*) INTO v_seances
    FROM seance_cours s
    JOIN classe c ON c.id_classe = s.id_classe
    JOIN annee_universitaire a ON a.id_annee = c.id_annee
    JOIN matiere m ON m.id_matiere = s.id_matiere
    WHERE c.nom = 'Computer Science'
      AND a.libelle = '2026-2027'
      AND m.libelle = 'Développement Java'
      AND s.semestre = 3;

    SELECT count(*) INTO v_presences
    FROM presence_etudiant p
    JOIN seance_cours s ON s.id_seance = p.id_seance
    JOIN classe c ON c.id_classe = s.id_classe
    JOIN annee_universitaire a ON a.id_annee = c.id_annee
    JOIN matiere m ON m.id_matiere = s.id_matiere
    WHERE c.nom = 'Computer Science'
      AND a.libelle = '2026-2027'
      AND m.libelle = 'Développement Java'
      AND s.semestre = 3;

    SELECT count(*) FILTER (WHERE p.statut = 'P'),
           count(*) FILTER (WHERE p.statut <> 'P')
      INTO v_p1, v_abs1
      FROM presence_etudiant p
      JOIN seance_cours s ON s.id_seance = p.id_seance
      JOIN classe c ON c.id_classe = s.id_classe
      JOIN annee_universitaire a ON a.id_annee = c.id_annee
      JOIN matiere m ON m.id_matiere = s.id_matiere
      WHERE c.nom = 'Computer Science'
        AND a.libelle = '2026-2027'
        AND m.libelle = 'Développement Java'
        AND s.semestre = 3 AND s.numero_seance = 1;

    SELECT count(*) FILTER (WHERE p.statut = 'P'),
           count(*) FILTER (WHERE p.statut <> 'P')
      INTO v_p2, v_abs2
      FROM presence_etudiant p
      JOIN seance_cours s ON s.id_seance = p.id_seance
      JOIN classe c ON c.id_classe = s.id_classe
      JOIN annee_universitaire a ON a.id_annee = c.id_annee
      JOIN matiere m ON m.id_matiere = s.id_matiere
      WHERE c.nom = 'Computer Science'
        AND a.libelle = '2026-2027'
        AND m.libelle = 'Développement Java'
        AND s.semestre = 3 AND s.numero_seance = 2;

    IF v_enseignants <> 7 OR v_etudiants <> 51 OR v_seances <> 2 OR v_presences <> 102 THEN
        RAISE EXCEPTION 'Import incomplet : enseignants %, étudiants %, séances %, présences %',
            v_enseignants, v_etudiants, v_seances, v_presences;
    END IF;
    IF v_p1 <> 39 OR v_abs1 <> 12 OR v_p2 <> 41 OR v_abs2 <> 10 THEN
        RAISE EXCEPTION 'Les totaux de présence ne correspondent pas à la fiche : S1 P=% A+AJ=% ; S2 P=% A+AJ=%',
            v_p1, v_abs1, v_p2, v_abs2;
    END IF;
END $$;


-- =====================================================================
-- 4. COUCHE METIER : PROCEDURES STOCKEES (PostgreSQL 13+)
-- Les procédures centralisent les opérations d'écriture courantes.
-- Elles n'effectuent pas de COMMIT interne : l'application maîtrise la
-- transaction globale et peut grouper plusieurs opérations atomiquement.
-- =====================================================================

-- Inscription d'un étudiant à une classe (fiche scolaire, sans compte requis).
CREATE OR REPLACE PROCEDURE inscrire_etudiant_classe(
    IN p_id_etudiant uuid,
    IN p_id_classe uuid
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM etudiant WHERE id_etudiant = p_id_etudiant) THEN
        RAISE EXCEPTION 'Etudiant inexistant: %', p_id_etudiant;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM classe WHERE id_classe = p_id_classe) THEN
        RAISE EXCEPTION 'Classe inexistante: %', p_id_classe;
    END IF;
    INSERT INTO inscription_scolaire (id_etudiant, id_classe)
    VALUES (p_id_etudiant, p_id_classe)
    ON CONFLICT (id_etudiant, id_classe) DO NOTHING;
END;
$$;

-- Affectation d'un compte enseignant à une classe (table historique enseignement).
CREATE OR REPLACE PROCEDURE affecter_enseignant_classe(
    IN p_id_utilisateur uuid,
    IN p_id_classe uuid
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM utilisateur
        WHERE id_utilisateur = p_id_utilisateur AND role = 'enseignant' AND est_actif
    ) THEN
        RAISE EXCEPTION 'Le compte doit être un enseignant actif';
    END IF;
    INSERT INTO enseignement (id_utilisateur, id_classe)
    VALUES (p_id_utilisateur, p_id_classe)
    ON CONFLICT (id_utilisateur, id_classe) DO NOTHING;
END;
$$;

-- Création d'une séance ; l'enseignant de la fiche est facultatif si non documenté.
CREATE OR REPLACE PROCEDURE creer_seance_cours(
    IN p_id_classe uuid,
    IN p_id_matiere uuid,
    IN p_semestre smallint,
    IN p_numero_seance smallint,
    IN p_date_seance date,
    IN p_id_enseignant uuid DEFAULT NULL
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_semestre IS NULL OR p_semestre <= 0 OR p_numero_seance IS NULL OR p_numero_seance <= 0 THEN
        RAISE EXCEPTION 'Le semestre et le numéro de séance doivent être positifs';
    END IF;
    INSERT INTO seance_cours
        (id_classe, id_matiere, id_enseignant, semestre, numero_seance, date_seance)
    VALUES
        (p_id_classe, p_id_matiere, p_id_enseignant, p_semestre, p_numero_seance, p_date_seance);
END;
$$;

-- Saisie initiale d'une présence. La PK empêche les doublons séance/étudiant.
CREATE OR REPLACE PROCEDURE enregistrer_presence(
    IN p_id_seance uuid,
    IN p_id_etudiant uuid,
    IN p_statut text
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_id_classe uuid;
BEGIN
    IF p_statut NOT IN ('P', 'A', 'AJ') OR p_statut IS NULL THEN
        RAISE EXCEPTION 'Statut invalide : utiliser P, A ou AJ';
    END IF;
    SELECT id_classe INTO v_id_classe
    FROM seance_cours WHERE id_seance = p_id_seance;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Séance inexistante: %', p_id_seance;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM inscription_scolaire
        WHERE id_etudiant = p_id_etudiant AND id_classe = v_id_classe
    ) THEN
        RAISE EXCEPTION 'Etudiant non inscrit à la classe de cette séance';
    END IF;
    INSERT INTO presence_etudiant (id_seance, id_etudiant, id_classe, statut)
    VALUES (p_id_seance, p_id_etudiant, v_id_classe, p_statut);
END;
$$;

-- Correction d'une présence déjà saisie.
CREATE OR REPLACE PROCEDURE modifier_presence(
    IN p_id_seance uuid,
    IN p_id_etudiant uuid,
    IN p_nouveau_statut text
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_nouveau_statut NOT IN ('P', 'A', 'AJ') OR p_nouveau_statut IS NULL THEN
        RAISE EXCEPTION 'Statut invalide : utiliser P, A ou AJ';
    END IF;
    UPDATE presence_etudiant
       SET statut = p_nouveau_statut
     WHERE id_seance = p_id_seance AND id_etudiant = p_id_etudiant;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Aucune présence trouvée pour cette séance et cet étudiant';
    END IF;
END;
$$;

-- Création d'un groupe non privé. Les groupes privés passent par la procédure dédiée.
CREATE OR REPLACE PROCEDURE creer_groupe(
    IN p_nom text,
    IN p_description text,
    IN p_type text,
    IN p_confidentialite text,
    IN p_id_createur uuid,
    IN p_id_classe uuid DEFAULT NULL,
    IN p_code_invitation text DEFAULT NULL,
    INOUT p_id_groupe uuid DEFAULT NULL
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role text;
BEGIN
    IF p_type = 'prive' THEN
        RAISE EXCEPTION 'Utiliser creer_discussion_privee() pour une discussion privée';
    END IF;
    SELECT role INTO v_role FROM utilisateur
     WHERE id_utilisateur = p_id_createur AND est_actif;
    IF NOT FOUND OR v_role NOT IN ('enseignant', 'admin') THEN
        RAISE EXCEPTION 'Seul un enseignant ou administrateur actif peut créer ce groupe';
    END IF;
    INSERT INTO groupe (nom, description, type_groupe, confidentialite,
                        id_createur, id_classe, code_invitation)
    VALUES (p_nom, p_description, p_type, p_confidentialite,
            p_id_createur, p_id_classe, p_code_invitation)
    RETURNING id_groupe INTO p_id_groupe;
END;
$$;

-- Ajout d'un membre ; les triggers existants appliquent les règles de classe/privé.
CREATE OR REPLACE PROCEDURE ajouter_membre_groupe(
    IN p_id_groupe uuid,
    IN p_id_utilisateur uuid,
    IN p_role_membre text DEFAULT 'membre'
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM utilisateur WHERE id_utilisateur = p_id_utilisateur AND est_actif) THEN
        RAISE EXCEPTION 'Utilisateur inexistant ou inactif';
    END IF;
    INSERT INTO membre_groupe (id_groupe, id_utilisateur, role_membre)
    VALUES (p_id_groupe, p_id_utilisateur, p_role_membre);
END;
$$;

-- Envoi d'un message ; la validation du membre et du contenu reste aussi assurée
-- par les triggers différés existants (texte ou pièce jointe avant COMMIT).
CREATE OR REPLACE PROCEDURE envoyer_message(
    IN p_id_groupe uuid,
    IN p_id_expediteur uuid,
    IN p_contenu text,
    IN p_id_client uuid DEFAULT NULL,
    INOUT p_id_message uuid DEFAULT NULL
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_contenu IS NULL OR btrim(p_contenu) = '' THEN
        RAISE EXCEPTION 'Le contenu du message ne peut pas être vide';
    END IF;
    INSERT INTO message (contenu, id_client, id_groupe, id_expediteur)
    VALUES (p_contenu, p_id_client, p_id_groupe, p_id_expediteur)
    RETURNING id_message INTO p_id_message;
END;
$$;

-- Publication d'une épreuve ; les triggers différés contrôlent les fichiers
-- et les accès requis selon les règles métier déjà présentes.
CREATE OR REPLACE PROCEDURE publier_epreuve(IN p_id_epreuve uuid)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE epreuve
       SET statut = 'publie'
     WHERE id_epreuve = p_id_epreuve AND statut = 'brouillon';
    IF NOT FOUND THEN
        IF NOT EXISTS (SELECT 1 FROM epreuve WHERE id_epreuve = p_id_epreuve) THEN
            RAISE EXCEPTION 'Epreuve inexistante';
        END IF;
        RAISE EXCEPTION 'Cette épreuve est déjà publiée';
    END IF;
END;
$$;

-- =====================================================================
-- 5. CONTROLES DE COHERENCE AUTOMATISES A L'INSTALLATION
-- =====================================================================
DO $$
DECLARE
    v_enseignants integer;
    v_etudiants integer;
    v_seances integer;
    v_presences integer;
    v_p1 integer;
    v_p2 integer;
BEGIN
    SELECT count(*) INTO v_enseignants FROM enseignant;
    SELECT count(*) INTO v_etudiants FROM etudiant;
    SELECT count(*) INTO v_seances FROM seance_cours;
    SELECT count(*) INTO v_presences FROM presence_etudiant;
    SELECT count(*) FILTER (WHERE p.statut = 'P') INTO v_p1
      FROM presence_etudiant p JOIN seance_cours s USING (id_seance)
     WHERE s.numero_seance = 1 AND s.date_seance = DATE '2026-12-04';
    SELECT count(*) FILTER (WHERE p.statut = 'P') INTO v_p2
      FROM presence_etudiant p JOIN seance_cours s USING (id_seance)
     WHERE s.numero_seance = 2 AND s.date_seance = DATE '2026-12-11';
    IF v_enseignants <> 7 OR v_etudiants <> 51 OR v_seances <> 2 OR v_presences <> 102 THEN
        RAISE EXCEPTION 'Contrôle des volumes échoué : enseignants %, étudiants %, séances %, présences %',
            v_enseignants, v_etudiants, v_seances, v_presences;
    END IF;
    IF v_p1 <> 39 OR v_p2 <> 41 THEN
        RAISE EXCEPTION 'Contrôle des présences échoué : séance 1 %, séance 2 %', v_p1, v_p2;
    END IF;
END;
$$;

COMMIT;

-- Rapport rapide après exécution
SELECT 'enseignants' AS type, count(*) AS total FROM enseignant
UNION ALL
SELECT 'étudiants', count(*) FROM etudiant
UNION ALL
SELECT 'séances', count(*) FROM seance_cours
UNION ALL
SELECT 'présences', count(*) FROM presence_etudiant;

SELECT s.numero_seance, s.date_seance,
       count(*) FILTER (WHERE p.statut = 'P') AS presents,
       count(*) FILTER (WHERE p.statut = 'A') AS absences_non_justifiees,
       count(*) FILTER (WHERE p.statut = 'AJ') AS absences_justifiees
FROM seance_cours s
JOIN presence_etudiant p ON p.id_seance = s.id_seance
JOIN classe c ON c.id_classe = s.id_classe
JOIN annee_universitaire a ON a.id_annee = c.id_annee
JOIN matiere m ON m.id_matiere = s.id_matiere
WHERE c.nom = 'Computer Science'
  AND a.libelle = '2026-2027'
  AND m.libelle = 'Développement Java'
  AND s.semestre = 3
GROUP BY s.numero_seance, s.date_seance
ORDER BY s.numero_seance;
