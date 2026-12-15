# Architecture_ProjetSession

Projet de session Architecture de logiciel — API HTTP et domaine RPG en Java 17 / Maven.

## Prérequis

- JDK 17 ou plus récent
- Maven 3.8 ou plus récent

## Compiler et tester

```powershell
mvn test
```

## Lancer l'API HTTP

```powershell
mvn compile exec:java
```

Le serveur écoute sur le port `8080` par défaut (ou via l'argument / variable d'environnement `PORT`).

## Lancer la démonstration RPG (terminal)

```powershell
mvn package
java -cp target/classes rpg.Main
```

## Routes API

- `POST /players` : inscription d'un joueur (`pseudonym`, `email`, `password`)
- `POST /sessions` : connexion et obtention d'un jeton Bearer
- `POST /heroes` / `GET /heroes/{id}` : création et consultation de héros (authentifié)
  - La fiche détaille les six caractéristiques effectives et leurs modificateurs, les PV, l'équipement et l'inventaire. La consultation d'un héros d'un autre joueur retourne `403 FORBIDDEN`; un identifiant inexistant retourne `404 HERO_NOT_FOUND`.
- `POST /lobbies` : créer un lobby (authentifié)
- `GET /lobbies` / `GET /lobbies/{id}` : lister les lobbies disponibles et consulter leurs détails (authentifié)
- `PUT /lobbies/{lobbyId}/players/{playerId}/hero` : sélectionner son héros dans un lobby (authentifié)
- `DELETE /lobbies/{lobbyId}/players/{playerId}` : quitter un lobby (authentifié)
- `POST /lobbies/{lobbyId}/game` : lancer la partie depuis un lobby en tant qu'hôte (authentifié)
