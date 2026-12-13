package rpg.lobby.domain;

import java.util.List;
import java.util.Optional;

public interface LobbyRepository {

    String nextIdentity();

    List<Lobby> findAll();

    Optional<Lobby> findById(String lobbyId);

    void save(Lobby lobby);

    void deleteById(String lobbyId);

    boolean existsOpenLobbyWithMember(String playerId);
}
