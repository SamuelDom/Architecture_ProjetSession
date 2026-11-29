package rpg.lobby.domain;

public abstract class LobbyException extends RuntimeException {

    protected LobbyException(String message) {
        super(message);
    }

    public static final class Forbidden extends LobbyException {
        public Forbidden() {
            super("Un joueur ne peut retirer que lui-même.");
        }
    }

    public static final class PlayerNotInLobby extends LobbyException {
        public PlayerNotInLobby(String playerId) {
            super("Le joueur " + playerId + " n'est pas membre du lobby.");
        }
    }

    public static final class GameAlreadyStarted extends LobbyException {
        public GameAlreadyStarted() {
            super("La partie est déjà lancée.");
        }
    }
}
