package rpg.lobby.application;

import java.util.Objects;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyRepository;

public final class LeaveLobbyUseCase {

    private final LobbyRepository repository;

    public LeaveLobbyUseCase(LobbyRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public void execute(String lobbyId, String requesterId, String playerId) {

        Lobby lobby = repository.findById(lobbyId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Lobby introuvable : " + lobbyId));

        Lobby updatedLobby = lobby.leave(requesterId, playerId);

        if (updatedLobby.members().isEmpty()) {
            repository.deleteById(lobbyId);
        } else {
            repository.save(updatedLobby);
        }
    }
}
