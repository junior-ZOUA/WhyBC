# WhyBC — Java 17, JavaFX, JDBC PostgreSQL, Jakarta WebSocket

## Installation

1. **Base cloud partagée (Neon — recommandé pour travailler à plusieurs)** :
   - Si la base Neon n'est pas encore initialisée, exécute une seule fois `src/main/resources/db/01_base_wybc.sql` sur Neon (SQL Editor ou `psql`).
   - Sur chaque poste collaborateur, configure la **même** base Neon :
     - soit directement dans l'application au démarrage via **« Configurer la base (Neon / PostgreSQL) »** (colle l'URL `postgresql://...` ou `jdbc:postgresql://...`),
     - soit dans `~/.whybc/db.properties` (Windows : `C:\Users\<toi>\.whybc\db.properties`),
     - soit dans `./db.properties` ou `./.env` à la racine du projet (`WYBC_DB_URL` ou `DATABASE_URL`).
   `02_complement.sql` est appliqué automatiquement au premier accès (le rôle PostgreSQL doit être propriétaire des tables).

   *(Optionnel — base locale isolée)* : PostgreSQL 13+ avec `createdb -U postgres wybc` puis `01_base_wybc.sql`, en pointant explicitement `db.url=jdbc:postgresql://localhost:5432/wybc`.

2. Lance `./mvnw clean javafx:run` (Windows : `mvnw.cmd`). Dans un IDE, lance la classe
   `com.example.wybc.Launcher` et non `WybcApplication`.

## Première connexion
« Activer mon compte » : matricule (IIT-XXXX) ou code enseignant (ENSXXX), e-mail, mot de passe.
Un enseignant doit saisir l'e-mail de sa fiche. Le groupe officiel de la classe est créé
automatiquement dès la première activation ou connexion (étudiant ou enseignant).
Tous les comptes activés sont visibles dans l'onglet **Utilisateurs** et peuvent discuter
librement en privé entre eux.

## Plusieurs postes
Tous les postes pointent vers le même PostgreSQL. Pour le temps réel, un poste héberge le
relais (`chat.serveur.auto=true`), les autres mettent `chat.serveur.auto=false` et
`chat.serveur.hote=<IP>`. Sans relais, les messages sont actualisés toutes les 3 secondes.

## Limites
- L'application se connecte directement à PostgreSQL : chaque poste connaît le mot de passe
  de la base. Acceptable pour un projet ou une démonstration, pas pour une mise en production.
- L'activation étudiante ne demande que le matricule : le premier qui le saisit obtient le compte.
- Les documents sources n'affectent aucun enseignant à une classe : un enseignant sans affectation
  reçoit les classes de l'année courante (voir `02_complement.sql`).
- L'étudiant sans matricule (ligne 23) doit d'abord en recevoir un.
- Les présences sont en lecture seule. Événements et notifications n'ont pas encore d'écran.

## Diagnostic
Les erreurs sont journalisées dans `~/.whybc/wybc.log`.
