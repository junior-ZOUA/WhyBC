-- Complément applicatif WhyBC : idempotent, appliqué automatiquement au démarrage.
SELECT pg_advisory_xact_lock(827251);
ALTER TABLE epreuve ADD COLUMN IF NOT EXISTS consigne text NOT NULL DEFAULT '';
-- Contenu des PDF et pièces jointes : lisible depuis tous les postes.
CREATE TABLE IF NOT EXISTS wybc_fichier_contenu (
    id_fichier uuid PRIMARY KEY REFERENCES fichier_epreuve (id_fichier) ON DELETE CASCADE,
    contenu bytea NOT NULL);
CREATE TABLE IF NOT EXISTS wybc_piece_contenu (
    id_piece uuid PRIMARY KEY REFERENCES piece_jointe (id_piece) ON DELETE CASCADE,
    contenu bytea NOT NULL);

-- Corrige l'e-mail de ENS004 qui contenait un espace empêchant son activation.
UPDATE enseignant
   SET email_source = 'souleymane.ouattara@exemple.ci'
 WHERE code_enseignant = 'ENS004'
   AND email_source = 'souley mane.ouattara@exemple.ci';

-- Autorise les discussions privées entre tous les comptes activés distincts
-- (étudiant ↔ étudiant, enseignant ↔ enseignant, étudiant ↔ enseignant).
CREATE OR REPLACE FUNCTION peut_ecrire_en_prive(p_utilisateur_a uuid, p_utilisateur_b uuid)
RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT p_utilisateur_a IS NOT NULL
       AND p_utilisateur_b IS NOT NULL
       AND p_utilisateur_a <> p_utilisateur_b
       AND EXISTS (SELECT 1 FROM utilisateur WHERE id_utilisateur = p_utilisateur_a AND est_actif)
       AND EXISTS (SELECT 1 FROM utilisateur WHERE id_utilisateur = p_utilisateur_b AND est_actif);
$$;

-- Rattache un compte à ses classes et crée/complète le groupe officiel de chaque classe.
CREATE OR REPLACE FUNCTION wybc_synchroniser(p_id uuid) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE
    v_role text;
    c record;
    v_groupe uuid;
BEGIN
    PERFORM pg_advisory_xact_lock(827252);
    SELECT role INTO v_role FROM utilisateur WHERE id_utilisateur = p_id;
    IF v_role = 'etudiant' THEN
        INSERT INTO inscription (id_utilisateur, id_classe)
        SELECT p_id, s.id_classe FROM inscription_scolaire s
          JOIN etudiant e USING (id_etudiant)
         WHERE e.id_utilisateur = p_id
        ON CONFLICT DO NOTHING;

        FOR c IN SELECT cl.id_classe, cl.nom, n.libelle FROM inscription i
                   JOIN classe cl USING (id_classe) JOIN niveau n USING (id_niveau)
                  WHERE i.id_utilisateur = p_id LOOP
            SELECT id_groupe INTO v_groupe FROM groupe
             WHERE type_groupe = 'classe' AND id_classe = c.id_classe LIMIT 1;
            IF v_groupe IS NULL THEN
                INSERT INTO groupe (nom, description, type_groupe, id_createur, id_classe)
                VALUES (c.libelle || ' ' || c.nom, 'Groupe officiel de la classe', 'classe', p_id, c.id_classe)
                RETURNING id_groupe INTO v_groupe;
            ELSIF NOT EXISTS (SELECT 1 FROM membre_groupe
                               WHERE id_groupe = v_groupe AND id_utilisateur = p_id) THEN
                INSERT INTO membre_groupe (id_groupe, id_utilisateur, role_membre)
                VALUES (v_groupe, p_id, 'membre');
            END IF;
            INSERT INTO membre_groupe (id_groupe, id_utilisateur)
            SELECT v_groupe, i.id_utilisateur FROM inscription i
             WHERE i.id_classe = c.id_classe
               AND NOT EXISTS (SELECT 1 FROM membre_groupe m
                                WHERE m.id_groupe = v_groupe AND m.id_utilisateur = i.id_utilisateur);
        END LOOP;
    ELSIF v_role = 'enseignant' THEN
        -- HYPOTHÈSE : les documents sources n'affectent aucun enseignant à une classe.
        -- Un enseignant sans affectation reçoit les classes de l'année courante.
        IF NOT EXISTS (SELECT 1 FROM enseignement WHERE id_utilisateur = p_id) THEN
            INSERT INTO enseignement (id_utilisateur, id_classe)
            SELECT p_id, cl.id_classe FROM classe cl
              JOIN annee_universitaire a ON a.id_annee = cl.id_annee AND a.est_courante;
        END IF;
        FOR c IN SELECT cl.id_classe, cl.nom, n.libelle FROM enseignement e
                   JOIN classe cl USING (id_classe) JOIN niveau n USING (id_niveau)
                  WHERE e.id_utilisateur = p_id LOOP
            SELECT id_groupe INTO v_groupe FROM groupe
             WHERE type_groupe = 'classe' AND id_classe = c.id_classe LIMIT 1;
            IF v_groupe IS NULL THEN
                INSERT INTO groupe (nom, description, type_groupe, id_createur, id_classe)
                VALUES (c.libelle || ' ' || c.nom, 'Groupe officiel de la classe', 'classe', p_id, c.id_classe)
                RETURNING id_groupe INTO v_groupe;
            ELSIF NOT EXISTS (SELECT 1 FROM membre_groupe
                               WHERE id_groupe = v_groupe AND id_utilisateur = p_id) THEN
                INSERT INTO membre_groupe (id_groupe, id_utilisateur, role_membre)
                VALUES (v_groupe, p_id, 'admin');
            END IF;
            INSERT INTO membre_groupe (id_groupe, id_utilisateur)
            SELECT v_groupe, i.id_utilisateur FROM inscription i
             WHERE i.id_classe = c.id_classe
               AND NOT EXISTS (SELECT 1 FROM membre_groupe m
                                WHERE m.id_groupe = v_groupe AND m.id_utilisateur = i.id_utilisateur);
        END LOOP;
    END IF;
END $$;
