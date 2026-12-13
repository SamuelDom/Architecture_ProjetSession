package rpg.lobby.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.domain.LobbyRepository;
import rpg.player.domain.PlayerAccount;
import rpg.player.domain.PlayerRepository;

public final class CreateLobbyUseCase {

    private final LobbyRepository lobbies;
    private final PlayerRepository players;

    public CreateLobbyUseCase(LobbyRepository lobbies) {
        this(lobbies, null);
    }

    public CreateLobbyUseCase(LobbyRepository lobbies, PlayerRepository players) {
        this.lobbies = Objects.requireNonNull(lobbies, "lobbies");
        this.players = players;
    }

    public Lobby execute(String playerId) {
        if (playerId == null || playerId.isBlank()) {
            throw new IllegalArgumentException("L'identifiant du joueur connecté est requis.");
        }

        synchronized (lobbies) {
            if (lobbies.existsOpenLobbyWithMember(playerId)) {
                throw new LobbyException.AlreadyInLobby(playerId);
            }

            String pseudonym = players == null
                    ? playerId
                    : players.findById(playerId)
                            .map(PlayerAccount::pseudonym)
                            .orElse(playerId);

            Lobby lobby = new Lobby(
                    lobbies.nextIdentity(),
                    playerId,
                    Lobby.State.OPEN,
                    List.of(new Lobby.Member(playerId, pseudonym, Optional.empty())));

            lobbies.save(lobby);
            return lobby;
        }
    }
}
