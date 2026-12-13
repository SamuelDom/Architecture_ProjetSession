package rpg.lobby.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;
import rpg.player.domain.PlayerAccount;
import rpg.player.infrastructure.InMemoryPlayerRepository;

class CreateLobbyUseCaseTest {

    @Test
    void createsOpenLobbyWithHostPseudonymAndAvailableSeats() {
        var lobbies = new InMemoryLobbyRepository();
        var players = new InMemoryPlayerRepository();
        players.register(new PlayerAccount("p-1", "Wilson", "wilson@example.com", "hash"));

        Lobby lobby = new CreateLobbyUseCase(lobbies, players).execute("p-1");

        assertEquals("l-1", lobby.id());
        assertEquals("p-1", lobby.hostId());
        assertEquals(Lobby.State.OPEN, lobby.state());
        assertEquals(1, lobby.playerCount());
        assertEquals(3, lobby.availableSeats());
        assertEquals("Wilson", lobby.members().get(0).pseudonym());
        assertTrue(lobby.members().get(0).selectedHero().isEmpty());
    }

    @Test
    void rejectsCreatingSecondOpenLobbyForSamePlayer() {
        var lobbies = new InMemoryLobbyRepository();
        var useCase = new CreateLobbyUseCase(lobbies);

        useCase.execute("p-1");

        assertThrows(LobbyException.AlreadyInLobby.class, () -> useCase.execute("p-1"));
    }

    @Test
    void rejectsBlankPlayerId() {
        var lobbies = new InMemoryLobbyRepository();
        var useCase = new CreateLobbyUseCase(lobbies);

        assertThrows(IllegalArgumentException.class, () -> useCase.execute("  "));
    }
}
