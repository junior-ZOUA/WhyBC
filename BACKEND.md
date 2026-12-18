# Contrat attendu du backend WhyBC (JSON, HTTPS, jeton Bearer)

- POST /auth/register {nom, identifiant, motDePasse}  ; le rôle est attribué par le serveur, jamais par le client
- POST /auth/login -> {token, user:{id, nom, role: ETUDIANT|ENSEIGNANT, niveau}}
- GET /sujets?niveau&matiere&annee&q ; POST et PUT /sujets (enseignant) : titre, matiere, niveau, annee, consigne, fichiers PDF
- GET /sujets/{id}/fichier et /sujets/{id}/corrige (flux PDF)
- GET /groupes ; POST /groupes {nom, type: CLASSE|REVISION|PROJET, membres[]} ; POST /groupes/{id}/rejoindre|quitter
- GET /contacts ; GET /conversations ; GET /conversations/{id}/messages?apres=curseur
- POST /conversations/{id}/messages {id (UUID créé par le client), texte, fichierId, envoyeLe}
- POST /fichiers ; WebSocket /ws : message, distribué, lu

Règles : droits vérifiés côté serveur ; renvoyer un message avec le même UUID ne crée pas de doublon.

# Messagerie sans Internet

1. Base SQLite locale sur chaque poste : historique et file d'attente des messages non envoyés.
2. Serveur local sur le Wi-Fi de la salle (même API) ; les postes le découvrent par mDNS ou UDP.
3. Au retour d'Internet, le serveur local synchronise avec le serveur central (UUID + curseur).
4. Sans aucun réseau, les messages restent « en attente ». Sans réseau commun, deux postes ne peuvent pas communiquer.
