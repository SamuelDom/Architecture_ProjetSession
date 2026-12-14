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
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.application.*;
import rpg.lobby.domain.Lobby;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

class StartGameHttpTest {

    @Test
    void requiresAtLeastTwoReadyPlayers() throws Exception {
        var lobbies = new InMemoryLobbyRepository();
        var heroes = new InMemoryHeroRepository();
        var games = new InMemoryGameRepository();

        var factory = new HeroFactory(heroes);
        var first = factory.create(
                new HeroName("Arthur"), Species.HUMAN, HeroClass.WARRIOR,
                new Characteristics(12, 12, 12, 12, 12, 12));
        var second = factory.create(
                new HeroName("Thorin"), Species.HUMAN, HeroClass.WARRIOR,
                new Characteristics(12, 12, 12, 12, 12, 12));

        heroes.save(first);
        heroes.save(second);

        Lobby lobby = new Lobby("lobby1", "p1", Lobby.State.OPEN,
                List.of(new Lobby.Member("p1", "Joueur1", Optional.empty())))
                .selectHero("p1", new Lobby.SelectedHero(
                        first.id().toString(), first.name().value()));

        lobbies.save(lobby);

        var handler = new LobbyHttpHandler(
                new CreateLobbyUseCase(lobbies),
                new ListAvailableLobbiesUseCase(lobbies),
                new GetLobbyDetailsUseCase(lobbies),
                new LeaveLobbyUseCase(lobbies),
                new SelectHeroUseCase(lobbies, heroes),
                new StartGameUseCase(lobbies, heroes, games));

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        var context = server.createContext("/lobbies", handler);
        context.setAuthenticator(new Authenticator() {
            @Override
            public Result authenticate(HttpExchange exchange) {
                return new Success(new HttpPrincipal("p1", "test"));
            }
        });

        server.start();

        try {
            String url = "http://127.0.0.1:"
                    + server.getAddress().getPort()
                    + "/lobbies/lobby1/game";

            var client = HttpClient.newHttpClient();

            HttpResponse<String> alone = start(client, url);
            assertEquals(409, alone.statusCode());
            assertTrue(alone.body().contains("NOT_ENOUGH_PLAYERS"));
            assertFalse(lobbies.findById("lobby1").orElseThrow().isStarted());

            lobby = lobbies.findById("lobby1").orElseThrow()
                    .join("p2", "Joueur2");
            lobbies.save(lobby);

            HttpResponse<String> notReady = start(client, url);
            assertEquals(409, notReady.statusCode());
            assertTrue(notReady.body().contains("PLAYERS_NOT_READY"));

            lobby = lobbies.findById("lobby1").orElseThrow()
                    .selectHero("p2", new Lobby.SelectedHero(
                            second.id().toString(), second.name().value()));
            lobbies.save(lobby);

            HttpResponse<String> started = start(client, url);
            assertEquals(201, started.statusCode());
            assertTrue(started.headers().firstValue("Location")
                    .orElse("").startsWith("/games/"));
            assertTrue(lobbies.findById("lobby1").orElseThrow().isStarted());

            HttpResponse<String> again = start(client, url);
            assertEquals(409, again.statusCode());
            assertTrue(again.body().contains("GAME_ALREADY_STARTED"));
        } finally {
            server.stop(0);
        }
    }

    private HttpResponse<String> start(HttpClient client, String url)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
