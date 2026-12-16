# Correctifs WhyBC — revue du prototype V1

Ce dossier corrige les **3 bugs bloquants** introduits par le commit
`84912d2` (« Restructuration en architecture en couches ») et ajoute le
**squelette backend** (config + repository + service) pour brancher la base
PostgreSQL du script V4.

## 1. Bugs corrigés

| # | Bug | Cause | Correction |
|---|-----|-------|------------|
| 1 | `App.java` ne compile pas : « class WybcApplication is public, should be declared in a file named WybcApplication.java » | Le commit a renommé `WybcApplication.java` en `App.java` sans renommer la classe | Classe renommée `App` (fichier `com/wybc/App.java`), `Launcher` mis à jour |
| 2 | `getResource("main-view.fxml")` et `getResource("style.css")` renvoyaient `null` → plantage au démarrage | Les ressources ont été déplacées dans `resources/fxml/` et `resources/css/` sans changer les chemins de chargement | Chargement par chemin absolu : `/fxml/main-view.fxml`, `/css/style.css`, avec message d'erreur explicite si absent |
| 3 | Packages incohérents : fichiers dans `com/wybc/**` mais `package com.example.wybc`, `module com.example.wybc`, `mainClass` pom obsolète | Restructuration incomplète | Vraie architecture en couches : `package com.wybc.{controller,model,view,config,repository,service}` ; `module-info` (`module com.wybc`, `opens com.wybc.controller to javafx.fxml`) ; `mainClass com.wybc/com.wybc.App` ; `fx:controller="com.wybc.controller.MainController"` |

## 2. Backend ajouté

- `config/Database.java` : connexion JDBC (lecture `application.properties`,
  priorité aux variables d'environnement `WYBC_DB_*`), `testConnexion()`.
- `repository/SujetDao.java` : DAO exemple — `listerSujets()` via la fonction
  `epreuves_visibles(...)` du schéma, `envoyerMessage()` via la procédure
  stockée `envoyer_message`, `trouverParEmail()` pour le futur login.
- `service/SujetService.java` : bascule démo/base sans faire planter l'IHM.
- `pom.xml` : dépendance `org.postgresql:postgresql` (driver JDBC).
- `src/main/resources/db/schema-V4.sql` : le script SQL versionné dans le repo.

## 3. Vérifications effectuées

- Compilation complète (JDK 17 + JavaFX 17.0.14 + driver PG 42.7.5) : **0 erreur**.
- Résolution des ressources `/fxml/main-view.fxml`, `/css/style.css`,
  `/application.properties` : **OK**.
- `FXMLLoader.load()` : FXML parsé, contrôleur `com.wybc.controller.MainController`
  instancié, `initialize()` appelé (échec final uniquement « Toolkit not
  initialized » dû à la machine sans écran de test — normal en headless).
- Le script `schema-V4.sql` passe le parseur PostgreSQL (123 instructions).

## 4. Comment appliquer dans le repo

Option simple : remplacer le contenu du repo par ce dossier (garder `.git`,
`.idea` locaux), puis :
```
git add -A && git commit -m "Correctifs build + architecture en couches réelle + squelette DAO"
git push origin delor
```
Option propre : créer une branche `fix/build` depuis `delor`, y copier ce
dossier, pousser et ouvrir une Pull Request vers `main` pour revue par
l'équipe.

## 5. Prochaines étapes backend (ordre conseillé)

1. Login réel : `trouverParEmail()` + bcrypt (jamais de mot de passe en clair).
2. Bibliothèque branchée sur `SujetService.sujets(idUtilisateur)`.
3. Écritures via les procédures stockées (`CallableStatement`).
4. Accès BD hors thread JavaFX (`javafx.concurrent.Task`).
5. CI GitHub Actions (build + service PostgreSQL exécutant le schéma).
6. Flyway pour versionner les évolutions du schéma.
