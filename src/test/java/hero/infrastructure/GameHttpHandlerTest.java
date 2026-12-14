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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rpg.game.application.GetGameDetailsUseCase;
import rpg.game.domain.Game;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;

class GameHttpHandlerTest {

    private HttpServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        var games = new InMemoryGameRepository();
        var heroRepository = new InMemoryHeroRepository();
        var factory = new HeroFactory(heroRepository);

        Hero first = factory.create(
                new HeroName("Aria"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        Hero second = factory.create(
                new HeroName("Thorin"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        games.save(new Game(
                "g-5",
                "l-12",
                List.of(first, second),
                List.of(
                        new Game.Participant("p-1", first.id().toString()),
                        new Game.Participant("p-2", second.id().toString())),
                Game.State.IN_PROGRESS,
                null));

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        var context = server.createContext(
                "/games",
                new GameHttpHandler(new GetGameDetailsUseCase(games)));

        context.setAuthenticator(new Authenticator() {
            @Override
            public Result authenticate(HttpExchange exchange) {
                String authorization = exchange.getRequestHeaders()
                        .getFirst("Authorization");

                if (authorization == null
                        || !authorization.startsWith("Bearer ")) {
                    return new Failure(401);
                }

                String token = authorization.substring("Bearer ".length());

                return switch (token) {
                    case "token-p1" ->
                            new Success(new HttpPrincipal("p-1", "test"));
                    case "token-p2" ->
                            new Success(new HttpPrincipal("p-2", "test"));
                    case "token-p3" ->
                            new Success(new HttpPrincipal("p-3", "test"));
                    default -> new Failure(401);
                };
            }
        });

        server.start();
        client = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void participantCanConsultGame() throws Exception {
        var response = get("/games/g-5", "token-p1");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"id\":\"g-5\""));
        assertTrue(response.body().contains("\"lobbyId\":\"l-12\""));
        assertTrue(response.body().contains("\"mode\":\"FREE_FOR_ALL\""));
        assertTrue(response.body().contains("\"state\":\"IN_PROGRESS\""));
        assertTrue(response.body().contains("\"winnerHeroId\":null"));
        assertTrue(response.body().contains("\"playerId\":\"p-1\""));
        assertTrue(response.body().contains("\"playerId\":\"p-2\""));
        assertTrue(response.body().contains("\"heroes\":["));

        assertFalse(response.body().contains("\"inventory\""));
        assertFalse(response.body().contains("\"equipment\""));
        assertFalse(response.body().contains("\"characteristics\""));
    }

    @Test
    void outsiderCannotConsultGame() throws Exception {
        var response = get("/games/g-5", "token-p3");

        assertEquals(403, response.statusCode());
        assertTrue(response.body().contains("FORBIDDEN"));
    }

    @Test
    void unknownGameReturns404() throws Exception {
        var response = get("/games/unknown", "token-p1");

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("GAME_NOT_FOUND"));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        var response = get("/games/g-5", null);

        assertEquals(401, response.statusCode());
    }

    private HttpResponse<String> get(String path, String token)
            throws Exception {

        var builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .GET();

        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
