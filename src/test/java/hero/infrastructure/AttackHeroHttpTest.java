package hero.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import config.ApplicationContext;
import rpg.game.domain.Game;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import java.util.List;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AttackHeroHttpTest {

    private ApplicationContext context;
    private HeroHttpServer server;
    private HttpClient client;
    private String baseUrl;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        context = new ApplicationContext();
        server = context.createHeroHttpServer(0);
        server.start();

        client = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + server.port();

        var registration = post(
                "/players",
                null,
                "{\"pseudonym\":\"Aria\","
                        + "\"email\":\"aria@example.com\","
                        + "\"password\":\"secret123\"}");

        assertEquals(201, registration.statusCode());

        var login = post(
                "/sessions",
                null,
                "{\"email\":\"aria@example.com\","
                        + "\"password\":\"secret123\"}");

        assertEquals(201, login.statusCode());
        token = extractField(login.body(), "token");
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void unauthenticatedAttackReturns401() throws Exception {
        var response = post(
                "/heroes/example/attacks",
                null,
                "{\"targetHeroId\":\"example2\"}");

        assertEquals(401, response.statusCode());
    }

    @Test
    void missingTargetReturns400() throws Exception {
        var response = post(
                "/heroes/example/attacks",
                token,
                "{}");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("INVALID_REQUEST"));
    }

    @Test
    void invalidJsonReturns400() throws Exception {
        var response = post(
                "/heroes/example/attacks",
                token,
                "{invalid}");

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("INVALID_REQUEST"));
    }

    @Test
    void unknownAttackerReturns404() throws Exception {
        var response = post(
                "/heroes/example/attacks",
                token,
                "{\"targetHeroId\":\"example2\"}");

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("HERO_NOT_FOUND"));
    }


    @Test
    void authenticatedPlayerCanAttackHeroInSameGame() throws Exception {
        var heroes = context.heroRepository();
        var games = context.gameRepository();
        var factory = new HeroFactory(heroes);

        Hero attacker = factory.create(
                new HeroName("Guerrier"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        Hero target = factory.create(
                new HeroName("Adversaire"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        heroes.save(attacker);
        heroes.save(target);

        String attackerId = attacker.id().toString();
        String targetId = target.id().toString();

        var playerResponse = post(
                "/sessions",
                null,
                "{\"email\":\"aria@example.com\","
                        + "\"password\":\"secret123\"}");

        String playerId = extractField(playerResponse.body(), "playerId");

        games.save(new Game(
                "game-h9",
                "lobby-h9",
                List.of(attacker, target),
                List.of(
                        new Game.Participant(playerId, attackerId),
                        new Game.Participant("autre-joueur", targetId)),
                Game.State.IN_PROGRESS,
                null));

        int initialHp = target.currentHitPoints();

        var response = post(
                "/heroes/" + attackerId + "/attacks",
                token,
                "{\"targetHeroId\":\"" + targetId + "\"}");

        assertEquals(200, response.statusCode(), response.body());

        String body = response.body();

        assertTrue(body.contains("\"attackerId\":\"" + attackerId + "\""));
        assertTrue(body.contains("\"targetId\":\"" + targetId + "\""));
        assertTrue(body.contains("\"roll\":"));
        assertTrue(body.contains("\"attackTotal\":"));
        assertTrue(body.contains("\"targetArmorClass\":"));
        assertTrue(body.contains("\"outcome\":"));
        assertTrue(body.contains("\"damage\":"));
        assertTrue(body.contains("\"targetHitPoints\":"));
        assertTrue(body.contains("\"targetDefeated\":"));
        assertTrue(body.contains("\"experienceGained\":"));
        assertTrue(body.contains("\"itemGained\":"));
        assertTrue(body.contains("\"gameState\":"));

        assertTrue(target.currentHitPoints() <= initialHp);
        assertTrue(target.currentHitPoints() >= 0);
    }

    private HttpResponse<String> post(
            String path, String bearerToken, String body) throws Exception {

        var builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));

        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String extractField(String json, String field) {
        Matcher matcher = Pattern.compile(
                "\"" + field + "\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(json);

        assertTrue(matcher.find(), "Champ manquant : " + field);
        return matcher.group(1);
    }
}
