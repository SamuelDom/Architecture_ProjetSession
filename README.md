# Architecture_ProjetSession

Projet de session en architecture logicielle : une API HTTP et un domaine de jeu
de rôle implémentés en Java 17.

## Prérequis

- JDK 17 ou plus récent
- Maven 3.8 ou plus récent
- PowerShell pour les exemples HTTP ci-dessous

Vérifier les installations :

```powershell
java -version
mvn -version
```

## Compiler et tester

À la racine du dépôt :

```powershell
mvn clean test
```

Pour créer le fichier JAR :

```powershell
mvn package
```

## Démarrer l'API

Dans un premier terminal, à la racine du projet :

```powershell
mvn compile exec:java
```

Le serveur écoute sur `http://localhost:8080` par défaut. Garder ce terminal
ouvert pendant l'utilisation de l'API. Pour choisir un autre port :

```powershell
$env:PORT = "8081"
mvn compile exec:java
```

Dans un deuxième terminal PowerShell, vérifier que le serveur répond :

```powershell
Invoke-RestMethod -Method Get -Uri http://127.0.0.1:8080/equipment
```

Si une autre valeur de port a été configurée, remplacer `8080` par celle-ci.

## Parcours de démonstration HTTP

Exécuter les commandes dans **le même terminal PowerShell**, après avoir démarré
le serveur dans l'autre terminal. Les variables PowerShell (`$baseUrl`,
`$token`, etc.) seront ainsi conservées entre les étapes.

### 1. S'inscrire

Le pseudonyme doit contenir de 3 à 20 lettres, chiffres ou caractères `_`.
Le mot de passe doit comporter au moins 8 caractères. Choisir une adresse
courriel et un pseudonyme qui ne sont pas déjà utilisés par le serveur.

```powershell
$baseUrl = "http://127.0.0.1:8080"

$inscription = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/players" `
  -ContentType "application/json" `
  -Body '{"pseudonym":"Samuel","email":"samuel@example.com","password":"secret123"}'

$inscription
```

La réponse contient l'identifiant du joueur (`id`).

### 2. Se connecter et conserver le jeton

```powershell
$connexion = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/sessions" `
  -ContentType "application/json" `
  -Body '{"email":"samuel@example.com","password":"secret123"}'

$token = $connexion.token
$playerId = $connexion.playerId
$headers = @{ Authorization = "Bearer $token" }
```

Les routes protégées exigent l'en-tête `Authorization: Bearer <jeton>`.
Utiliser le vrai jeton retourné par la connexion, pas le texte
`VOTRE_TOKEN`. Un jeton invalide ou absent entraîne une réponse `401`.

### 3. Créer un héros

Les caractéristiques choisies doivent chacune être comprises entre 3 et 18.
Espèces permises : `HUMAN`, `ELF`, `DWARF`, `ORC`. Classes permises par l'API :
`WARRIOR`, `RANGER`. Le nom du héros doit contenir de 2 à 30 lettres ou espaces
et être unique. Les bonus d'espèce et l'équipement de départ sont appliqués
automatiquement.

```powershell
$hero = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/heroes" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body '{"name":"Thorin","species":"DWARF","heroClass":"WARRIOR","strength":14,"dexterity":12,"constitution":16,"intelligence":8,"wisdom":10,"charisma":13}'

$hero
```

Conserver `$hero.id` pour les étapes suivantes. Pour lister les héros du joueur
connecté ou consulter une fiche :

```powershell
Invoke-RestMethod -Method Get -Uri "$baseUrl/heroes" -Headers $headers
Invoke-RestMethod -Method Get -Uri "$baseUrl/heroes/$($hero.id)" -Headers $headers
```

### 4. Créer et consulter un lobby

```powershell
$lobby = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/lobbies" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body '{}'

$lobby
Invoke-RestMethod -Method Get -Uri "$baseUrl/lobbies" -Headers $headers
Invoke-RestMethod -Method Get -Uri "$baseUrl/lobbies/$($lobby.id)" -Headers $headers
```

Le créateur est l'hôte et devient le premier membre. Un joueur ne peut être
membre que d'un seul lobby ouvert à la fois.

### 5. Sélectionner un héros

Le joueur sélectionne un héros qui lui appartient dans le lobby où il est
membre :

```powershell
Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/lobbies/$($lobby.id)/players/$playerId/hero" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body "{`"heroId`":`"$($hero.id)`"}"
```

Une sélection réussie renvoie le statut HTTP `204` (aucun corps).

### 6. Lancer une partie : prérequis et limite actuelle

Le lancement est réservé à l'hôte. Il faut au moins deux joueurs dans le lobby
et chacun doit avoir sélectionné un héros distinct. La route de lancement est :

```powershell
Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/lobbies/$($lobby.id)/game" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body '{}'
```

**Limite actuelle :** l'API ne fournit pas encore de route HTTP pour rejoindre
un lobby. Il n'est donc pas possible de satisfaire le prérequis des deux
joueurs par le seul parcours HTTP documenté ici; le lancement répondra
`NOT_ENOUGH_PLAYERS` si le lobby n'a que son créateur. La route de lancement
existe, mais un parcours complet à plusieurs joueurs nécessite d'abord une
fonctionnalité de jonction au lobby.

## Routes API disponibles

Sauf indication contraire, les routes ci-dessous nécessitent le jeton Bearer
obtenu avec `POST /sessions`.

| Méthode et route | Authentification | Description |
| --- | --- | --- |
| `POST /players` | Non | Inscrire un joueur (`pseudonym`, `email`, `password`). |
| `POST /sessions` | Non | Se connecter avec `email` et `password`; retourne `playerId` et `token`. |
| `GET /players/{playerId}` | Oui | Consulter son propre profil. |
| `POST /heroes` | Oui | Créer un héros pour le joueur connecté. |
| `GET /heroes` | Oui | Lister les héros du joueur connecté. |
| `GET /heroes/{heroId}` | Oui | Consulter la fiche de son héros, avec ses six caractéristiques effectives et leurs modificateurs. |
| `GET /equipment` | Non | Consulter le catalogue d'équipement. |
| `GET /equipment/{equipmentId}` | Non | Consulter un élément du catalogue. |
| `POST /heroes/{heroId}/inventory` | Oui | Ajouter un élément du catalogue (`equipmentId`) à l'inventaire. |
| `PUT /heroes/{heroId}/weapon` | Oui | Équiper une arme possédée (`equipmentId`). |
| `DELETE /heroes/{heroId}/weapon` | Oui | Retirer l'arme équipée. |
| `PUT /heroes/{heroId}/armor` | Oui | Équiper une armure possédée (`equipmentId`). |
| `DELETE /heroes/{heroId}/armor` | Oui | Retirer l'armure équipée. |
| `POST /heroes/{heroId}/attacks` | Oui | Attaquer un héros dans la même partie (`targetHeroId`). |
| `POST /lobbies` | Oui | Créer un lobby. |
| `GET /lobbies` | Oui | Lister les lobbies ouverts qui ont des places disponibles. |
| `GET /lobbies/{lobbyId}` | Oui | Consulter les détails d'un lobby. |
| `PUT /lobbies/{lobbyId}/players/{playerId}/hero` | Oui | Sélectionner un héros dans un lobby. |
| `DELETE /lobbies/{lobbyId}/players/{playerId}` | Oui | Quitter un lobby. |
| `POST /lobbies/{lobbyId}/game` | Oui | Lancer une partie en tant qu'hôte, si le lobby est prêt. |
| `GET /games/{gameId}` | Oui | Consulter les détails d'une partie à laquelle on participe. |

Pour ajouter ou équiper un objet, le corps JSON des requêtes correspondantes
utilise la forme `{"equipmentId":"longsword"}`. Pour attaquer, utiliser
`{"targetHeroId":"<identifiant-du-héros-cible>"}`.

Les erreurs sont retournées en JSON, généralement sous la forme
`{"error":"CODE_ERREUR"}`. Les principaux statuts sont `400` (requête invalide),
`401` (authentification manquante ou invalide), `403` (action interdite),
`404` (ressource introuvable), `409` (état incompatible, par exemple lobby
complet ou partie déjà lancée) et `422` (données valides au format mais refusées
par une règle métier).

## Données et démonstration terminal

Les joueurs, jetons, héros, lobbies et parties sont conservés en mémoire. Ils
sont perdus à l'arrêt ou au redémarrage du serveur; il faut alors s'inscrire et
se connecter à nouveau.

Le projet inclut aussi une démonstration RPG en terminal, distincte de l'API
HTTP :

```powershell
mvn package
java -cp target/classes rpg.Main
```
