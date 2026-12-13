package hero.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import config.ApplicationContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HeroHttpServerIntegrationTest {

    private HeroHttpServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        ApplicationContext context = new ApplicationContext();
        server = context.createHeroHttpServer(0);
        server.start();
        client = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + server.port();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void fullAuthenticatedFlowCreatesHeroLobbySelectsHeroAndStartsGame() throws Exception {
        HttpResponse<String> regResponse = postJson(
                "/players",
                null,
                "{\"pseudonym\":\"Thorin\",\"email\":\"thorin@example.com\",\"password\":\"secret123\"}");
        assertEquals(201, regResponse.statusCode());
        String playerId = extractJsonField(regResponse.body(), "id");

        HttpResponse<String> loginResponse = postJson(
                "/sessions",
                null,
                "{\"email\":\"thorin@example.com\",\"password\":\"secret123\"}");
        assertEquals(201, loginResponse.statusCode());
        String token = extractJsonField(loginResponse.body(), "token");

        HttpResponse<String> heroResponse = postJson(
                "/heroes",
                token,
                "{\"name\":\"Thorin\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":16,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":13}");
        assertEquals(201, heroResponse.statusCode());
        String heroId = extractJsonField(heroResponse.body(), "id");

        HttpResponse<String> getHeroResponse = get("/heroes/" + heroId, token);
        assertEquals(200, getHeroResponse.statusCode());
        assertTrue(getHeroResponse.body().contains("\"name\":\"Thorin\""));

        HttpResponse<String> createLobbyResponse = postJson("/lobbies", token, "");
        assertEquals(201, createLobbyResponse.statusCode());
        String lobbyId = extractJsonField(createLobbyResponse.body(), "id");
        assertEquals("/lobbies/" + lobbyId, createLobbyResponse.headers().firstValue("Location").orElse(""));
        assertTrue(createLobbyResponse.body().contains("\"pseudonym\":\"Thorin\""));

        HttpResponse<String> duplicateLobbyResponse = postJson("/lobbies", token, "");
        assertEquals(409, duplicateLobbyResponse.statusCode());

        HttpResponse<String> startNotReady = postJson("/lobbies/" + lobbyId + "/game", token, "");
        assertEquals(409, startNotReady.statusCode());
        assertTrue(startNotReady.body().contains("PLAYERS_NOT_READY"));

        HttpResponse<String> selectHeroResponse = putJson(
                "/lobbies/" + lobbyId + "/players/" + playerId + "/hero",
                token,
                "{\"heroId\":\"" + heroId + "\"}");
        assertEquals(204, selectHeroResponse.statusCode());

        HttpResponse<String> startGameResponse = postJson("/lobbies/" + lobbyId + "/game", token, "");
        assertEquals(201, startGameResponse.statusCode());
        assertTrue(startGameResponse.headers().firstValue("Location").orElse("").startsWith("/games/"));

        HttpResponse<String> startAgainResponse = postJson("/lobbies/" + lobbyId + "/game", token, "");
        assertEquals(409, startAgainResponse.statusCode());
        assertTrue(startAgainResponse.body().contains("GAME_ALREADY_STARTED"));
    }

    @Test
    void profileRequiresAuthenticationAndBelongsToTheCurrentPlayer() throws Exception {
        var registration = postJson("/players", null,
                "{\"pseudonym\":\"Aria\",\"email\":\"aria@example.com\",\"password\":\"secret123\"}");
        assertEquals(201, registration.statusCode());
        String playerId = extractJsonField(registration.body(), "id");
        String path = "/players/" + playerId;
        assertEquals(401, get(path, null).statusCode());

        var login = postJson("/sessions", null,
                "{\"email\":\"aria@example.com\",\"password\":\"secret123\"}");
        String token = extractJsonField(login.body(), "token");
        var profile = get(path, token);
        assertEquals(200, profile.statusCode());
        assertEquals(registration.body(), profile.body());

        var otherPlayer = postJson("/players", null,
                "{\"pseudonym\":\"Borin\",\"email\":\"borin@example.com\",\"password\":\"secret456\"}");
        assertEquals(201, otherPlayer.statusCode());
        String otherId = extractJsonField(otherPlayer.body(), "id");
        assertEquals(403, get("/players/" + otherId, token).statusCode());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        var builder = HttpRequest.newBuilder().uri(URI.create(baseUrl + path)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(String path, String token, String body) throws Exception {
        var builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> putJson(String path, String token, String body) throws Exception {
        var builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String extractJsonField(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        assertTrue(matcher.find(), "Missing field " + field + " in " + json);
        return matcher.group(1);
    }
}
