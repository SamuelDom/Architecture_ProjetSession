package hero.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import config.ApplicationContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rpg.hero.domain.HeroId;
import rpg.item.Potion;

class HeroHttpServerIntegrationTest {

    private ApplicationContext context;
    private HeroHttpServer server;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        context = new ApplicationContext();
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
    void fullAuthenticatedFlowRejectsStartingGameWithOnePlayer() throws Exception {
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
        assertTrue(startNotReady.body().contains("NOT_ENOUGH_PLAYERS"));

        HttpResponse<String> selectHeroResponse = putJson(
                "/lobbies/" + lobbyId + "/players/" + playerId + "/hero",
                token,
                "{\"heroId\":\"" + heroId + "\"}");
        assertEquals(204, selectHeroResponse.statusCode());

        HttpResponse<String> startGameResponse = postJson("/lobbies/" + lobbyId + "/game", token, "");
        assertEquals(409, startGameResponse.statusCode());
        assertTrue(startGameResponse.body().contains("NOT_ENOUGH_PLAYERS"));

        HttpResponse<String> startAgainResponse = postJson("/lobbies/" + lobbyId + "/game", token, "");
        assertEquals(409, startAgainResponse.statusCode());
        assertTrue(startAgainResponse.body().contains("NOT_ENOUGH_PLAYERS"));
    }

    @Test
    void heroDetailsIncludeEffectiveCharacteristicsEquipmentAndPersistedHitPoints() throws Exception {
        String token = registerAndSignIn("HeroOwner");
        var created = postJson("/heroes", token,
                "{\"name\":\"Durin\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":16,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":13}");
        assertEquals(201, created.statusCode(), created.body());
        String heroId = extractJsonField(created.body(), "id");
        String path = "/heroes/" + heroId;

        assertEquals(200, putJson(path + "/weapon", token,
                "{\"equipmentId\":\"longsword\"}").statusCode());
        assertEquals(200, putJson(path + "/armor", token,
                "{\"equipmentId\":\"chain-mail\"}").statusCode());

        var otherToken = registerAndSignIn("OtherOwner");
        assertResponse(403, "FORBIDDEN", get(path, otherToken));
        assertResponse(404, "HERO_NOT_FOUND",
                get("/heroes/00000000-0000-0000-0000-000000000000", token));

        var hero = context.heroRepository()
                .findById(new HeroId(UUID.fromString(heroId)))
                .orElseThrow();
        hero.takeDamage(3);
        hero.inventory().add(new Potion("Potion hors catalogue", 4, 2));

        var firstConsultation = get(path, token);
        assertEquals(200, firstConsultation.statusCode(), firstConsultation.body());
        assertTrue(firstConsultation.body().contains("\"name\":\"Durin\""));
        assertTrue(firstConsultation.body().contains("\"species\":\"DWARF\""));
        assertTrue(firstConsultation.body().contains("\"heroClass\":\"WARRIOR\""));
        assertTrue(firstConsultation.body().contains("\"level\":1"));
        assertTrue(firstConsultation.body().contains("\"experience\":0"));
        assertTrue(firstConsultation.body().contains("\"strength\":15"));
        assertTrue(firstConsultation.body().contains("\"strengthModifier\":2"));
        assertTrue(firstConsultation.body().contains("\"dexterity\":12"));
        assertTrue(firstConsultation.body().contains("\"dexterityModifier\":1"));
        assertTrue(firstConsultation.body().contains("\"constitution\":18"));
        assertTrue(firstConsultation.body().contains("\"constitutionModifier\":4"));
        assertTrue(firstConsultation.body().contains("\"intelligence\":8"));
        assertTrue(firstConsultation.body().contains("\"intelligenceModifier\":-1"));
        assertTrue(firstConsultation.body().contains("\"wisdom\":10"));
        assertTrue(firstConsultation.body().contains("\"wisdomModifier\":0"));
        assertTrue(firstConsultation.body().contains("\"charisma\":13"));
        assertTrue(firstConsultation.body().contains("\"charismaModifier\":1"));
        assertTrue(firstConsultation.body().contains("\"maxHitPoints\":16"));
        assertTrue(firstConsultation.body().contains("\"currentHitPoints\":13"));
        assertTrue(firstConsultation.body().contains("\"weaponId\":\"longsword\""));
        assertTrue(firstConsultation.body().contains("\"armorId\":\"chain-mail\""));
        assertTrue(firstConsultation.body().contains(
                "\"inventory\":[\"longsword\",\"chain-mail\",\"Potion hors catalogue\"]"));

        var secondConsultation = get(path, token);
        assertEquals(200, secondConsultation.statusCode(), secondConsultation.body());
        assertTrue(secondConsultation.body().contains("\"currentHitPoints\":13"));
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

    @Test
    void listsOnlyCurrentPlayersHeroesFromOldestToNewest() throws Exception {
        var firstRegistration = postJson(
                "/players",
                null,
                "{\"pseudonym\":\"Aldric\",\"email\":\"aldric@example.com\",\"password\":\"secret123\"}");
        assertEquals(201, firstRegistration.statusCode());
        var firstLogin = postJson(
                "/sessions",
                null,
                "{\"email\":\"aldric@example.com\",\"password\":\"secret123\"}");
        String firstToken = extractJsonField(firstLogin.body(), "token");

        HttpResponse<String> firstHero = postJson(
                "/heroes",
                firstToken,
                "{\"name\":\"AldricHero\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":16,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":13}");
        assertEquals(201, firstHero.statusCode(), firstHero.body());
        HttpResponse<String> firstRanger = postJson(
                "/heroes",
                firstToken,
                "{\"name\":\"AldricRanger\",\"species\":\"ELF\",\"heroClass\":\"RANGER\","
                        + "\"strength\":10,\"dexterity\":12,\"constitution\":12,"
                        + "\"intelligence\":16,\"wisdom\":12,\"charisma\":10}");
        assertEquals(201, firstRanger.statusCode(), firstRanger.body());

        var otherRegistration = postJson(
                "/players",
                null,
                "{\"pseudonym\":\"Branka\",\"email\":\"branka@example.com\",\"password\":\"secret456\"}");
        assertEquals(201, otherRegistration.statusCode());
        var otherLogin = postJson(
                "/sessions",
                null,
                "{\"email\":\"branka@example.com\",\"password\":\"secret456\"}");
        String otherToken = extractJsonField(otherLogin.body(), "token");
        HttpResponse<String> otherHero = postJson(
                "/heroes",
                otherToken,
                "{\"name\":\"BrankaHero\",\"species\":\"HUMAN\",\"heroClass\":\"RANGER\","
                        + "\"strength\":10,\"dexterity\":16,\"constitution\":12,"
                        + "\"intelligence\":12,\"wisdom\":10,\"charisma\":14}");
        assertEquals(201, otherHero.statusCode(), otherHero.body());

        HttpResponse<String> firstList = get("/heroes", firstToken);
        assertEquals(200, firstList.statusCode());
        assertTrue(firstList.body().contains("\"name\":\"AldricHero\""));
        assertTrue(firstList.body().contains("\"name\":\"AldricRanger\""));
        assertTrue(!firstList.body().contains("BrankaHero"));
        assertTrue(firstList.body().indexOf("AldricHero") < firstList.body().indexOf("AldricRanger"));

        HttpResponse<String> otherList = get("/heroes", otherToken);
        assertEquals(200, otherList.statusCode());
        assertTrue(otherList.body().contains("\"name\":\"BrankaHero\""));
        assertTrue(!otherList.body().contains("AldricHero"));
    }

    @Test
    void authenticatedPlayerWithoutHeroesGetsEmptyList() throws Exception {
        postJson(
                "/players",
                null,
                "{\"pseudonym\":\"Celeste\",\"email\":\"celeste@example.com\",\"password\":\"secret123\"}");
        var login = postJson(
                "/sessions",
                null,
                "{\"email\":\"celeste@example.com\",\"password\":\"secret123\"}");
        String token = extractJsonField(login.body(), "token");

        HttpResponse<String> response = get("/heroes", token);
        assertEquals(200, response.statusCode());
        assertEquals("[]", response.body());
    }

    @Test
    void createsHeroesWithSpeciesBonusesAndClassStartingEquipment() throws Exception {
        String token = registerAndSignIn("Creator");
        var warrior = postJson("/heroes", token,
                "{\"name\":\"Éowyn\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":18,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":13}");
        assertEquals(201, warrior.statusCode(), warrior.body());
        String warriorId = extractJsonField(warrior.body(), "id");
        assertEquals("/heroes/" + warriorId, warrior.headers().firstValue("Location").orElse(""));
        assertTrue(warrior.body().contains("\"level\":1"));
        assertTrue(warrior.body().contains("\"experience\":0"));
        assertTrue(warrior.body().contains("\"strength\":19"));
        assertTrue(warrior.body().contains("\"constitution\":16"));
        assertTrue(warrior.body().contains("\"maxHitPoints\":15"));
        assertTrue(warrior.body().contains("\"currentHitPoints\":15"));
        assertTrue(warrior.body().contains("\"weaponId\":\"longsword\""));
        assertTrue(warrior.body().contains("\"armorId\":\"chain-mail\""));
        assertTrue(warrior.body().contains("\"inventory\":[\"longsword\",\"chain-mail\"]"));

        var ranger = postJson("/heroes", token,
                "{\"name\":\"Gor\",\"species\":\"ORC\",\"heroClass\":\"RANGER\","
                        + "\"strength\":18,\"dexterity\":16,\"constitution\":14,"
                        + "\"intelligence\":3,\"wisdom\":10,\"charisma\":10}");
        assertEquals(201, ranger.statusCode(), ranger.body());
        assertTrue(ranger.body().contains("\"strength\":20"));
        assertTrue(ranger.body().contains("\"intelligence\":2"));
        assertTrue(ranger.body().contains("\"weaponId\":\"bow\""));
        assertTrue(ranger.body().contains("\"armorId\":\"leather-armor\""));
        assertTrue(ranger.body().contains("\"inventory\":[\"bow\",\"leather-armor\"]"));
    }

    @Test
    void rejectsInvalidHeroCreationWithoutSavingAndChecksNamesCaseInsensitively() throws Exception {
        String token = registerAndSignIn("First");
        var missingField = postJson("/heroes", token, "{\"name\":\"Thorin\"}");
        assertEquals(400, missingField.statusCode());
        assertTrue(missingField.body().contains("species"));
        assertEquals("[]", get("/heroes", token).body());

        var invalidName = postJson("/heroes", token,
                "{\"name\":\"Mage123\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":10}");
        assertEquals(400, invalidName.statusCode());
        assertTrue(invalidName.body().contains("lettres et des espaces"));
        assertEquals("[]", get("/heroes", token).body());

        var invalidCharacteristics = postJson("/heroes", token,
                "{\"name\":\"Thorin\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":18,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":19}");
        assertEquals(400, invalidCharacteristics.statusCode());
        assertTrue(invalidCharacteristics.body().contains("Charisme"));
        assertEquals("[]", get("/heroes", token).body());

        var invalidClass = postJson("/heroes", token,
                "{\"name\":\"Thorin\",\"species\":\"DWARF\",\"heroClass\":\"MAGE\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":10}");
        assertEquals(400, invalidClass.statusCode());
        assertTrue(invalidClass.body().contains("WARRIOR ou RANGER"));
        assertEquals("[]", get("/heroes", token).body());

        var validHero = postJson("/heroes", token,
                "{\"name\":\"Thorin\",\"species\":\"DWARF\",\"heroClass\":\"WARRIOR\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":10}");
        assertEquals(201, validHero.statusCode());

        String otherPlayer = registerAndSignIn("Second");
        var duplicate = postJson("/heroes", otherPlayer,
                "{\"name\":\"thorin\",\"species\":\"HUMAN\",\"heroClass\":\"RANGER\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":14,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":10}");
        assertEquals(409, duplicate.statusCode());
        assertTrue(duplicate.body().contains("déjà utilisé"));
        assertEquals("[]", get("/heroes", otherPlayer).body());
    }

    @Test
    void catalogListsNineItemsAndReturnsTheSameDetailsById() throws Exception {
        var catalog = get("/equipment", null);
        assertEquals(200, catalog.statusCode());
        assertEquals(9, Pattern.compile("\"id\":").matcher(catalog.body()).results().count());
        for (String id : new String[]{"longsword", "axe", "mace", "dagger", "bow", "staff",
                "leather-armor", "chain-mail", "healing-potion"}) {
            var detail = get("/equipment/" + id, null);
            assertEquals(200, detail.statusCode());
            assertTrue(catalog.body().contains(detail.body()));
        }
        assertTrue(get("/equipment/healing-potion", null).body().contains("\"healing\":\"2d4 + 2\""));
        assertTrue(get("/equipment/chain-mail", null).body()
                .contains("\"baseArmorClass\":16,\"ability\":null"));
        assertResponse(404, "EQUIPMENT_NOT_FOUND", get("/equipment/fists", null));
    }

    @Test
    void ownerCanManageEquipmentWithinInventoryAndClassLimits() throws Exception {
        String token = registerAndSignIn("Owner");
        String other = registerAndSignIn("Visitor");
        var created = postJson("/heroes", token,
                "{\"name\":\"Scout\",\"species\":\"DWARF\",\"heroClass\":\"RANGER\","
                        + "\"strength\":14,\"dexterity\":12,\"constitution\":16,"
                        + "\"intelligence\":8,\"wisdom\":10,\"charisma\":13}");
        assertEquals(201, created.statusCode());
        String hero = "/heroes/" + extractJsonField(created.body(), "id");
        String inventory = hero + "/inventory";
        String dagger = "{\"equipmentId\":\"dagger\"}";
        String armor = "{\"equipmentId\":\"leather-armor\"}";
        String mail = "{\"equipmentId\":\"chain-mail\"}";
        String longsword = "{\"equipmentId\":\"longsword\"}";

        assertResponse(403, "FORBIDDEN", postJson(inventory, other, dagger));
        assertResponse(403, "FORBIDDEN", get(hero, other));
        assertResponse(400, "INVALID_REQUEST", postJson(inventory, token, "{}"));
        assertResponse(404, "HERO_NOT_FOUND", postJson(
                "/heroes/00000000-0000-0000-0000-000000000000/inventory", token, dagger));
        assertResponse(404, "EQUIPMENT_NOT_FOUND",
                postJson(inventory, token, "{\"equipmentId\":\"missing\"}"));
        assertResponse(409, "ITEM_NOT_IN_INVENTORY", putJson(hero + "/weapon", token, longsword));
        assertResponse(201, "\"weaponId\":\"bow\"", postJson(inventory, token, dagger));
        assertResponse(201, "\"inventory\":[\"bow\",\"leather-armor\",\"dagger\",\"dagger\"]",
                postJson(inventory, token, dagger));
        assertResponse(201, "leather-armor", postJson(inventory, token, armor));
        assertResponse(201, "chain-mail", postJson(inventory, token, mail));
        assertResponse(422, "EQUIPMENT_NOT_ALLOWED", putJson(hero + "/armor", token, mail));
        assertResponse(422, "EQUIPMENT_NOT_ALLOWED", putJson(hero + "/weapon", token, armor));
        assertResponse(200, "\"weaponId\":\"dagger\"", putJson(hero + "/weapon", token, dagger));
        assertResponse(200, "\"weaponId\":\"dagger\"", putJson(hero + "/weapon", token, dagger));
        assertResponse(200, "\"armorClass\":12", putJson(hero + "/armor", token, armor));
        assertResponse(403, "FORBIDDEN", delete(hero + "/armor", other));
        assertResponse(200, "\"armorClass\":11", delete(hero + "/armor", token));
        assertResponse(200, "\"armorId\":null", delete(hero + "/armor", token));
        assertResponse(200, "\"weaponId\":null", delete(hero + "/weapon", token));
        assertResponse(200,
                "\"inventory\":[\"bow\",\"leather-armor\",\"dagger\",\"dagger\",\"leather-armor\",\"chain-mail\"]",
                get(hero, token));

        for (int copy = 0; copy < 4; copy++) {
            assertEquals(201, postJson(inventory, token,
                    "{\"equipmentId\":\"healing-potion\"}").statusCode());
        }
        assertResponse(409, "INVENTORY_FULL", postJson(inventory, token, dagger));
    }

    private String registerAndSignIn(String name) throws Exception {
        String email = name.toLowerCase(java.util.Locale.ROOT) + "@example.com";
        assertEquals(201, postJson("/players", null,
                "{\"pseudonym\":\"" + name + "\",\"email\":\"" + email
                        + "\",\"password\":\"secret123\"}").statusCode());
        var session = postJson("/sessions", null,
                "{\"email\":\"" + email + "\",\"password\":\"secret123\"}");
        assertEquals(201, session.statusCode());
        return extractJsonField(session.body(), "token");
    }

    private HttpResponse<String> delete(String path, String token) throws Exception {
        var request = HttpRequest.newBuilder().uri(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + token).DELETE().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static void assertResponse(int status, String content, HttpResponse<String> response) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.body().contains(content), response.body());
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
