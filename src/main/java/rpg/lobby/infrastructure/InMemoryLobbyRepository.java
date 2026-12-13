package rpg.lobby.infrastructure;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyRepository;

public final class InMemoryLobbyRepository implements LobbyRepository {

    private final ConcurrentHashMap<String, Lobby> lobbies =
            new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger(0);

    @Override
    public String nextIdentity() {
        return "l-" + sequence.incrementAndGet();
    }

    @Override
    public List<Lobby> findAll() {
        return List.copyOf(lobbies.values());
    }

    @Override
    public Optional<Lobby> findById(String lobbyId) {
        return Optional.ofNullable(lobbies.get(lobbyId));
    }

    @Override
    public void save(Lobby lobby) {
        Objects.requireNonNull(lobby, "lobby");
        lobbies.put(lobby.id(), lobby);
    }

    @Override
    public void deleteById(String lobbyId) {
        lobbies.remove(lobbyId);
    }

    @Override
    public boolean existsOpenLobbyWithMember(String playerId) {
        return lobbies.values().stream()
                .anyMatch(lobby -> lobby.state() == Lobby.State.OPEN && lobby.hasMember(playerId));
    }
}
