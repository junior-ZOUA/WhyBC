# WhyBC — Réseau universitaire

Application de bureau JavaFX 17 (Maven, Java 17) : banque de sujets d'épreuves,
groupes et messagerie pour un campus universitaire.

## Architecture

```
com.wybc
├── App / Launcher            point d'entrée JavaFX
├── controller                MainController (IHM)
├── model                      Data (données de démonstration)
├── view                       Ui (helpers d'IHM)
├── config                     Database (connexion JDBC)
├── repository                 SujetDao (requêtes SQL)
└── service                   SujetService (logique applicative)
```

Ressources : `src/main/resources/fxml`, `css`, `application.properties`,
`db/schema-V4.sql` (schéma PostgreSQL complet).

## Base de données

1. PostgreSQL 13+ requis (extension `pg_trgm`).
2. Créer la base puis exécuter le schéma :
   ```
   createdb wybc
   psql -d wybc -f src/main/resources/db/schema-V4.sql
   ```
   Le script crée les 22 tables, contraintes, triggers, vues, procédures
   stockées, puis importe les données réelles (7 enseignants, 51 étudiants,
   2 séances, 102 présences) et vérifie les totaux automatiquement.
3. Renseigner `src/main/resources/application.properties`
   (`db.url`, `db.user`, `db.password`), ou les variables d'environnement
   `WYBC_DB_URL` / `WYBC_DB_USER` / `WYBC_DB_PASSWORD`.

## Lancer l'application

```
./mvnw clean javafx:run
```

Sans base configurée, l'application démarre en mode démonstration
(données en mémoire). Avec une base configurée, la couche
`service/repository` interroge PostgreSQL.

## Tests

```
./mvnw test
```
