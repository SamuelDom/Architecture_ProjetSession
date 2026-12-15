package rpg.lobby.application;

import org.junit.jupiter.api.Test;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LeaveLobbyUseCaseTest {

    private Lobby.Member member(String id) {
        return new Lobby.Member(id, id, Optional.empty());
    }

    @Test
    void playerCanLeaveLobby() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(member("p1"), member("p2"))));

        new LeaveLobbyUseCase(repository).execute("lobby1", "p2", "p2");

        var lobby = repository.findById("lobby1").orElseThrow();

        assertEquals(1, lobby.playerCount());
        assertEquals("p1", lobby.hostId());
    }

    @Test
    void hostLeavingTransfersHostRole() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(member("p1"), member("p2"))));

        new LeaveLobbyUseCase(repository).execute("lobby1", "p1", "p1");

        assertEquals("p2", repository.findById("lobby1")
                .orElseThrow().hostId());
    }

    @Test
    void lastPlayerLeavingDeletesLobby() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(member("p1"))));

        new LeaveLobbyUseCase(repository).execute("lobby1", "p1", "p1");

        assertTrue(repository.findById("lobby1").isEmpty());
    }

    @Test
    void cannotRemoveAnotherPlayer() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(member("p1"), member("p2"))));

        var useCase = new LeaveLobbyUseCase(repository);

        assertThrows(LobbyException.Forbidden.class,
                () -> useCase.execute("lobby1", "p1", "p2"));
    }

    @Test
    void cannotLeaveStartedGame() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.IN_PROGRESS,
                List.of(member("p1"))));

        var useCase = new LeaveLobbyUseCase(repository);

        assertThrows(LobbyException.GameAlreadyStarted.class,
                () -> useCase.execute("lobby1", "p1", "p1"));
    }

    @Test
    void nonMemberCannotLeave() {
        var repository = new InMemoryLobbyRepository();
        repository.save(new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(member("p1"))));

        var useCase = new LeaveLobbyUseCase(repository);

        assertThrows(LobbyException.PlayerNotInLobby.class,
                () -> useCase.execute("lobby1", "p3", "p3"));
    }
}
