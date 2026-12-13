package hero.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.Authenticator;
import com.sun.net.httpserver.HttpExchange;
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
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.application.CreateLobbyUseCase;
import rpg.lobby.application.GetLobbyDetailsUseCase;
import rpg.lobby.application.LeaveLobbyUseCase;
import rpg.lobby.application.ListAvailableLobbiesUseCase;
import rpg.lobby.application.SelectHeroUseCase;
import rpg.lobby.application.StartGameUseCase;
import rpg.lobby.domain.Lobby;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

class SelectHeroHttpTest {

    @Test
    void authenticatedPlayerCanSelectHero() throws Exception {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();
        var gameRepository = new InMemoryGameRepository();

        var hero = new HeroFactory(heroRepository).create(
                new HeroName("Arthur"),
                Species.values()[0],
                HeroClass.values()[0],
                new Characteristics(12, 12, 12, 12, 12, 12)
        );
        heroRepository.save(hero);

        lobbyRepository.save(new Lobby(
                "lobby1",
                "p1",
                Lobby.State.OPEN,
                List.of(
                        new Lobby.Member("p1", "Joueur1", Optional.empty()),
                        new Lobby.Member("p2", "Joueur2", Optional.empty())
                )
        ));

        var handler = new LobbyHttpHandler(
                new CreateLobbyUseCase(lobbyRepository),
                new ListAvailableLobbiesUseCase(lobbyRepository),
                new GetLobbyDetailsUseCase(lobbyRepository),
                new LeaveLobbyUseCase(lobbyRepository),
                new SelectHeroUseCase(lobbyRepository, heroRepository),
                new StartGameUseCase(lobbyRepository, heroRepository, gameRepository)
        );

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        var context = server.createContext("/lobbies", handler);

        context.setAuthenticator(new Authenticator() {
            @Override
            public Result authenticate(HttpExchange exchange) {
                return new Success(new HttpPrincipal("p2", "test"));
            }
        });

        server.start();

        try {
            int port = server.getAddress().getPort();

            String body = "{\"heroId\":\"" + hero.id() + "\"}";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://127.0.0.1:" + port
                            + "/lobbies/lobby1/players/p2/hero"))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response =
                    HttpClient.newHttpClient().send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            assertEquals(204, response.statusCode());
            assertTrue(response.body().isEmpty());

            var updatedLobby = lobbyRepository
                    .findById("lobby1")
                    .orElseThrow();

            var selectedHero = updatedLobby.members().get(1)
                    .selectedHero()
                    .orElseThrow();

            assertEquals(hero.id().toString(), selectedHero.id());
            assertEquals("Arthur", selectedHero.name());

            assertTrue(updatedLobby.members().get(0)
                    .selectedHero().isEmpty());

            assertEquals("p1", updatedLobby.hostId());

        } finally {
            server.stop(0);
        }
    }
}
