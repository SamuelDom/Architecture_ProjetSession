package hero.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpPrincipal;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.application.CreateLobbyUseCase;
import rpg.lobby.application.GetLobbyDetailsUseCase;
import rpg.lobby.application.LeaveLobbyUseCase;
import rpg.lobby.application.ListAvailableLobbiesUseCase;
import rpg.lobby.application.SelectHeroUseCase;
import rpg.lobby.application.StartGameUseCase;
import rpg.lobby.domain.Lobby;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

class LeaveLobbyHttpTest {

    @Test
    void authenticatedPlayerCanLeaveLobby() throws Exception {
        var repository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();
        var gameRepository = new InMemoryGameRepository();

        repository.save(new Lobby(
                "lobby1",
                "p1",
                Lobby.State.OPEN,
                List.of(
                        new Lobby.Member("p1", "Joueur1", Optional.empty()),
                        new Lobby.Member("p2", "Joueur2", Optional.empty())
                )
        ));

        var handler = new LobbyHttpHandler(
                new CreateLobbyUseCase(repository),
                new ListAvailableLobbiesUseCase(repository),
                new GetLobbyDetailsUseCase(repository),
                new LeaveLobbyUseCase(repository),
                new SelectHeroUseCase(repository, heroRepository),
                new StartGameUseCase(repository, heroRepository, gameRepository)
        );

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        var context = server.createContext("/lobbies", handler);

        // Authentification simulée uniquement pour ce test.
        context.setAuthenticator(new com.sun.net.httpserver.Authenticator() {
            @Override
            public Result authenticate(com.sun.net.httpserver.HttpExchange exchange) {
                return new Success(new HttpPrincipal("p2", "test"));
            }
        });

        server.start();

        try {
            int port = server.getAddress().getPort();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://127.0.0.1:" + port
                            + "/lobbies/lobby1/players/p2"))
                    .DELETE()
                    .build();

            HttpResponse<String> response =
                    HttpClient.newHttpClient().send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            assertEquals(204, response.statusCode());
            assertTrue(response.body().isEmpty());

            var lobby = repository.findById("lobby1").orElseThrow();

            assertEquals(1, lobby.playerCount());
            assertEquals("p1", lobby.hostId());
            assertEquals("p1", lobby.members().get(0).playerId());

        } finally {
            server.stop(0);
        }
    }
}
