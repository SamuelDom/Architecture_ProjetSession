package rpg.lobby.domain;

public abstract class LobbyException extends RuntimeException {

    protected LobbyException(String message) {
        super(message);
    }

    public static final class Forbidden extends LobbyException {
        public Forbidden() {
            super("Un joueur ne peut agir que pour lui-même.");
        }
    }

    public static final class PlayerNotInLobby extends LobbyException {
        public PlayerNotInLobby(String playerId) {
            super("Le joueur " + playerId + " n'est pas membre du lobby.");
        }
    }

    public static final class AlreadyInLobby extends LobbyException {
        public AlreadyInLobby(String playerId) {
            super("Le joueur \"" + playerId + "\" est déjà membre d'un lobby ouvert.");
        }
    }

    public static final class NotHost extends LobbyException {
        public NotHost() {
            super("Seul l'hôte peut lancer la partie.");
        }
    }

    public static final class NotEnoughPlayers extends LobbyException {

        public NotEnoughPlayers() {
            super("Il faut au moins 2 joueurs pour lancer une partie.");
        }

    }

    public static final class PlayersNotReady extends LobbyException {
        public PlayersNotReady() {
            super("Chaque joueur doit sélectionner un héros.");
        }
    }

    public static final class HeroAlreadySelected extends LobbyException {
        public HeroAlreadySelected(String heroId) {
            super("Le héros \"" + heroId + "\" est déjà sélectionné.");
        }
    }

    public static final class GameAlreadyStarted extends LobbyException {
        public GameAlreadyStarted() {
            super("La partie est déjà lancée.");
        }
    }
}
