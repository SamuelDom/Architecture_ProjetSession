package hero.infrastructure;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import config.ApplicationContext;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import rpg.game.application.GetGameDetailsUseCase;
import rpg.hero.application.AttackHeroUseCase;
import rpg.hero.application.ChangeHeroEquipmentUseCase;
import rpg.hero.application.ChangeHeroEquipmentUseCase.Action;
import rpg.hero.application.CreateHeroCommand;
import rpg.hero.application.CreateHeroUseCase;
import rpg.hero.application.GetHeroUseCase;
import rpg.hero.application.HeroOutput;
import rpg.hero.application.ListHeroesUseCase;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.Species;
import rpg.hero.domain.exception.HeroNameAlreadyTakenException;
import rpg.item.Armor;
import rpg.item.EquipmentCatalog;
import rpg.item.Potion;
import rpg.item.Weapon;
import rpg.lobby.application.CreateLobbyUseCase;
import rpg.lobby.application.GetLobbyDetailsUseCase;
import rpg.lobby.application.LeaveLobbyUseCase;
import rpg.lobby.application.ListAvailableLobbiesUseCase;
import rpg.lobby.application.SelectHeroUseCase;
import rpg.lobby.application.StartGameUseCase;
import rpg.player.application.GetPlayerProfileUseCase;
import rpg.player.application.PlayerSessions;
import rpg.player.application.RegisterPlayerUseCase;
import rpg.player.infrastructure.PlayerAuthentication;

public final class HeroHttpServer {

    private final HttpServer server;
    private final AttackHeroUseCase attackHeroUseCase;
    private final CreateHeroUseCase createHeroUseCase;
    private final GetHeroUseCase getHeroUseCase;
    private final ListHeroesUseCase listHeroesUseCase;
    private final ChangeHeroEquipmentUseCase changeHeroEquipment;

    public HeroHttpServer(
            int port,
            CreateHeroUseCase createHeroUseCase,
            GetHeroUseCase getHeroUseCase,
            ListHeroesUseCase listHeroesUseCase,
            ChangeHeroEquipmentUseCase changeHeroEquipment,
            RegisterPlayerUseCase registerPlayer,
            PlayerSessions sessions,
            GetPlayerProfileUseCase getPlayerProfile,
            CreateLobbyUseCase createLobby,
            ListAvailableLobbiesUseCase listAvailableLobbies,
            GetLobbyDetailsUseCase getLobbyDetails,
            LeaveLobbyUseCase leaveLobby,
            SelectHeroUseCase selectHero,
            StartGameUseCase startGame,
            GetGameDetailsUseCase getGameDetails,
            AttackHeroUseCase attackHeroUseCase) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.attackHeroUseCase = java.util.Objects.requireNonNull(attackHeroUseCase);
        this.createHeroUseCase = createHeroUseCase;
        this.getHeroUseCase = getHeroUseCase;
        this.listHeroesUseCase = listHeroesUseCase;
        this.changeHeroEquipment = changeHeroEquipment;

        var authenticator = new PlayerAuthentication(sessions);

        var heroes = server.createContext("/heroes", this::handleRequest);
        heroes.setAuthenticator(authenticator);
        server.createContext("/equipment", HeroHttpServer::handleCatalog);

        server.createContext(
                "/players",
                exchange -> handleRegistration(exchange, registerPlayer));

        var profiles = server.createContext(
                "/players/",
                exchange -> handleProfile(exchange, getPlayerProfile));
        profiles.setAuthenticator(authenticator);

        server.createContext(
                "/sessions",
                exchange -> handleSignIn(exchange, sessions));

        var lobbies = server.createContext(
                "/lobbies",
                new LobbyHttpHandler(
                        createLobby,
                        listAvailableLobbies,
                        getLobbyDetails,
                        leaveLobby,
                        selectHero,
                        startGame));
        lobbies.setAuthenticator(authenticator);

        var games = server.createContext(
                "/games",
                new GameHttpHandler(getGameDetails));
        games.setAuthenticator(authenticator);
    }

    public void start() {
        server.start();
    }

    public void stop(int delay) {
        server.stop(delay);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        ApplicationContext context = new ApplicationContext();
        HeroHttpServer server = context.createHeroHttpServer(port);
        server.start();
        System.out.println("API RPG disponible sur http://localhost:" + port);
    }

    private static void handleProfile(HttpExchange exchange, GetPlayerProfileUseCase profiles)
            throws IOException {
        try (exchange) {
            String playerId = exchange.getRequestURI().getPath().substring("/players/".length());
            if (playerId.isBlank() || playerId.contains("/")) {
                sendError(exchange, 404, "Route introuvable.");
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                sendError(exchange, 405, "Méthode non autorisée.");
                return;
            }
            if (!playerId.equals(exchange.getPrincipal().getUsername())) {
                sendError(exchange, 403, "FORBIDDEN");
                return;
            }

            var profile = profiles.execute(playerId);
            if (profile.isEmpty()) {
                sendError(exchange, 404, "PLAYER_NOT_FOUND");
                return;
            }

            var player = profile.get();
            sendJson(exchange, 200, "{\"id\":" + quote(player.id())
                    + ",\"pseudonym\":" + quote(player.pseudonym())
                    + ",\"email\":" + quote(player.email()) + "}");
        }
    }

    private static void handleRegistration(HttpExchange exchange, RegisterPlayerUseCase registerPlayer)
            throws IOException {
        try (exchange) {
            if (!"/players".equals(exchange.getRequestURI().getPath())) {
                sendError(exchange, 404, "Route introuvable.");
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "POST");
                sendError(exchange, 405, "Méthode non autorisée.");
                return;
            }

            RegisterPlayerUseCase.PlayerOutput player;
            try {
                Map<String, Object> body = JsonObject.parse(
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                player = registerPlayer.execute(stringField(body, "pseudonym"),
                        stringField(body, "email"), stringField(body, "password"));
            } catch (IllegalArgumentException invalidBody) {
                sendError(exchange, 400, "INVALID_REQUEST");
                return;
            } catch (RegisterPlayerUseCase.Rejected rejected) {
                int status = switch (rejected.getMessage()) {
                    case "PSEUDONYM_TAKEN", "EMAIL_TAKEN" -> 409;
                    case "PASSWORD_TOO_SHORT" -> 422;
                    default -> 400;
                };
                sendError(exchange, status, rejected.getMessage());
                return;
            }

            exchange.getResponseHeaders().set("Location", "/players/" + player.id());
            sendJson(exchange, 201, "{\"id\":" + quote(player.id())
                    + ",\"pseudonym\":" + quote(player.pseudonym())
                    + ",\"email\":" + quote(player.email()) + "}");
        }
    }

    private static void handleSignIn(HttpExchange exchange, PlayerSessions sessions) throws IOException {
        try (exchange) {
            if (!"/sessions".equals(exchange.getRequestURI().getPath())) {
                sendError(exchange, 404, "Route introuvable.");
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "POST");
                sendError(exchange, 405, "Méthode non autorisée.");
                return;
            }

            Optional<PlayerSessions.Session> session;
            try {
                Map<String, Object> body = JsonObject.parse(
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                session = sessions.signIn(stringField(body, "email"), stringField(body, "password"));
            } catch (IllegalArgumentException invalidBody) {
                sendError(exchange, 400, "INVALID_REQUEST");
                return;
            }

            if (session.isEmpty()) {
                sendError(exchange, 401, "INVALID_CREDENTIALS");
                return;
            }
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            sendJson(exchange, 201, "{\"playerId\":" + quote(session.get().playerId())
                    + ",\"token\":" + quote(session.get().token()) + "}");
        }
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            try {
                if ("GET".equals(method) && "/heroes".equals(path)) {
                    listHeroes(exchange);
                    return;
                }
                String[] segments = path.split("/", -1);
                if (segments.length == 4 && "heroes".equals(segments[1]) && !segments[2].isEmpty()) {
                    if (handleEquipmentChange(exchange, method, segments[2], segments[3])) {
                        return;
                    }
                }
                if ("POST".equals(method) && "/heroes".equals(path)) {
                    createHero(exchange);
                    return;
                }
                if (path.matches("^/heroes/[^/]+/attacks$")) {
                    if (!"POST".equals(method)) {
                        exchange.getResponseHeaders().set("Allow", "POST");
                        sendError(exchange, 405, "METHOD_NOT_ALLOWED");
                        return;
                    }
                    attackHero(exchange, path.split("/")[2]);
                    return;
                }

                if ("GET".equals(method) && path.startsWith("/heroes/")) {
                    getHero(exchange, path.substring("/heroes/".length()));
                    return;
                }
                if ("GET".equals(method) || "POST".equals(method)) {
                    sendError(exchange, 404, "Route introuvable.");
                    return;
                }
                exchange.getResponseHeaders().set("Allow", "GET, POST");
                sendError(exchange, 405, "Méthode non autorisée.");
            } catch (ChangeHeroEquipmentUseCase.Rejected rejected) {
                int status = switch (rejected.error()) {
                    case FORBIDDEN -> 403;
                    case HERO_NOT_FOUND, EQUIPMENT_NOT_FOUND -> 404;
                    case INVENTORY_FULL, ITEM_NOT_IN_INVENTORY, HERO_DEFEATED -> 409;
                    case EQUIPMENT_NOT_ALLOWED -> 422;
                };
                sendError(exchange, status, rejected.error().name());
            } catch (AttackHeroUseCase.AttackException exception) {
                sendError(exchange, exception.status(), exception.code());
            } catch (HeroNameAlreadyTakenException exception) {
                sendError(exchange, 409, exception.getMessage());
            } catch (IllegalArgumentException exception) {
                sendError(exchange, 400, exception.getMessage());
            }
        }
    }

    private void attackHero(HttpExchange exchange, String attackerId)
            throws IOException {

        if (exchange.getPrincipal() == null) {
            sendError(exchange, 401, "AUTHENTICATION_REQUIRED");
            return;
        }

        Map<String, Object> body;
        try {
            body = JsonObject.parse(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8));
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 400, "INVALID_REQUEST");
            return;
        }

        Object target = body.get("targetHeroId");
        if (!(target instanceof String targetId) || targetId.isBlank()) {
            sendError(exchange, 400, "INVALID_REQUEST");
            return;
        }

        var result = attackHeroUseCase.execute(
                attackerId,
                targetId,
                exchange.getPrincipal().getUsername());

        String json = "{"
                + "\"attackerId\":" + quote(result.attackerId()) + ","
                + "\"targetId\":" + quote(result.targetId()) + ","
                + "\"roll\":" + result.roll() + ","
                + "\"attackTotal\":" + result.attackTotal() + ","
                + "\"targetArmorClass\":" + result.targetArmorClass() + ","
                + "\"outcome\":" + quote(result.outcome()) + ","
                + "\"damage\":" + result.damage() + ","
                + "\"targetHitPoints\":" + result.targetHitPoints() + ","
                + "\"targetDefeated\":" + result.targetDefeated() + ","
                + "\"experienceGained\":" + result.experienceGained() + ","
                + "\"itemGained\":" + (
                        result.itemGained() == null
                                ? "null"
                                : quote(result.itemGained())) + ","
                + "\"gameState\":" + quote(result.gameState())
                + "}";

        sendJson(exchange, 200, json);
    }

    private void createHero(HttpExchange exchange) throws IOException {
        if (exchange.getPrincipal() == null) {
            sendError(exchange, 401, "AUTHENTICATION_REQUIRED");
            return;
        }
        Map<String, Object> body = JsonObject.parse(
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        CreateHeroCommand command = new CreateHeroCommand(
                stringField(body, "name"),
                Species.valueOf(stringField(body, "species")),
                HeroClass.valueOf(stringField(body, "heroClass")),
                integerField(body, "strength"),
                integerField(body, "dexterity"),
                integerField(body, "constitution"),
                integerField(body, "intelligence"),
                integerField(body, "wisdom"),
                integerField(body, "charisma"),
                exchange.getPrincipal().getUsername());

        HeroOutput hero = createHeroUseCase.execute(
                command, exchange.getPrincipal().getUsername());
        exchange.getResponseHeaders().set("Location", "/heroes/" + hero.id());
        sendJson(exchange, 201, serialize(hero));
    }

    private void listHeroes(HttpExchange exchange) throws IOException {
        if (exchange.getPrincipal() == null) {
            sendError(exchange, 401, "AUTHENTICATION_REQUIRED");
            return;
        }
        var heroes = listHeroesUseCase.execute(exchange.getPrincipal().getUsername());
        StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < heroes.size(); index++) {
            if (index > 0) {
                json.append(",");
            }
            HeroOutput hero = heroes.get(index);
            json.append("{")
                    .append("\"id\":").append(quote(hero.id())).append(",")
                    .append("\"name\":").append(quote(hero.name())).append(",")
                    .append("\"species\":").append(quote(hero.species())).append(",")
                    .append("\"heroClass\":").append(quote(hero.heroClass())).append(",")
                    .append("\"level\":").append(hero.level())
                    .append("}");
        }
        json.append("]");
        sendJson(exchange, 200, json.toString());
    }

    private void getHero(HttpExchange exchange, String id) throws IOException {
        if (id.isEmpty() || id.contains("/")) {
            sendError(exchange, 400, "Identifiant de héros invalide.");
            return;
        }
        Optional<HeroOutput> hero = getHeroUseCase.execute(
                id, exchange.getPrincipal().getUsername());
        if (hero.isEmpty()) {
            sendError(exchange, 404, "HERO_NOT_FOUND");
            return;
        }
        sendJson(exchange, 200, serialize(hero.get()));
    }

    private static String stringField(Map<String, Object> body, String name) {
        Object value = body.get(name);
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("Le champ '" + name + "' doit être une chaîne.");
        }
        return text;
    }

    private static int integerField(Map<String, Object> body, String name) {
        Object value = body.get(name);
        if (!(value instanceof Integer number)) {
            throw new IllegalArgumentException("Le champ '" + name + "' doit être un entier.");
        }
        return number;
    }

    private boolean handleEquipmentChange(
            HttpExchange exchange, String method, String heroId, String slot) throws IOException {
        Action action;
        switch (slot) {
            case "inventory" -> action = "POST".equals(method) ? Action.ADD_ITEM : null;
            case "weapon" -> action = switch (method) {
                case "PUT" -> Action.EQUIP_WEAPON;
                case "DELETE" -> Action.REMOVE_WEAPON;
                default -> null;
            };
            case "armor" -> action = switch (method) {
                case "PUT" -> Action.EQUIP_ARMOR;
                case "DELETE" -> Action.REMOVE_ARMOR;
                default -> null;
            };
            default -> {
                return false;
            }
        }
        if (action == null) {
            exchange.getResponseHeaders().set(
                    "Allow", "inventory".equals(slot) ? "POST" : "PUT, DELETE");
            sendError(exchange, 405, "METHOD_NOT_ALLOWED");
            return true;
        }

        String equipmentId = null;
        if (!"DELETE".equals(method)) {
            try {
                Map<String, Object> body = JsonObject.parse(new String(
                        exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                equipmentId = stringField(body, "equipmentId");
                if (equipmentId.isBlank()) {
                    throw new IllegalArgumentException("equipmentId");
                }
            } catch (IllegalArgumentException invalidBody) {
                sendError(exchange, 400, "INVALID_REQUEST");
                return true;
            }
        }
        HeroOutput hero = changeHeroEquipment.execute(
                exchange.getPrincipal().getUsername(), heroId, action, equipmentId);
        sendJson(exchange, action == Action.ADD_ITEM ? 201 : 200, serialize(hero));
        return true;
    }

    private static void handleCatalog(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String[] segments = path.split("/", -1);
            boolean list = "/equipment".equals(path);
            if (!list && (segments.length != 3 || !"equipment".equals(segments[1])
                    || segments[2].isEmpty())) {
                sendError(exchange, 404, "ROUTE_NOT_FOUND");
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                sendError(exchange, 405, "METHOD_NOT_ALLOWED");
                return;
            }
            if (list) {
                String body = EquipmentCatalog.entries().stream()
                        .map(HeroHttpServer::serializeEquipment)
                        .collect(Collectors.joining(",", "[", "]"));
                sendJson(exchange, 200, body);
                return;
            }
            var entry = EquipmentCatalog.find(segments[2]);
            if (entry.isEmpty()) {
                sendError(exchange, 404, "EQUIPMENT_NOT_FOUND");
                return;
            }
            sendJson(exchange, 200, serializeEquipment(entry.get()));
        }
    }

    private static String serializeEquipment(EquipmentCatalog.Entry entry) {
        String fields;
        if (entry.item() instanceof Weapon weapon) {
            fields = "\"type\":\"WEAPON\",\"damageDie\":"
                    + quote("1d" + weapon.getDamageDice())
                    + ",\"ability\":" + quote(weapon.getAbility());
        } else if (entry.item() instanceof Armor armor) {
            fields = "\"type\":\"ARMOR\",\"category\":" + quote(armor.getCategory().name())
                    + ",\"baseArmorClass\":" + armor.getBaseArmorClass()
                    + ",\"ability\":" + (armor.usesDexterityModifier() ? quote("DEX") : "null");
        } else {
            Potion potion = (Potion) entry.item();
            fields = "\"type\":\"POTION\",\"healing\":"
                    + quote("2d" + potion.getHealingDice() + " + " + potion.getHealingBonus());
        }
        return "{\"id\":" + quote(entry.id())
                + ",\"name\":" + quote(entry.item().getName()) + "," + fields + "}";
    }

    private static String serialize(HeroOutput hero) {
        return "{"
                + "\"id\":" + quote(hero.id()) + ","
                + "\"name\":" + quote(hero.name()) + ","
                + "\"species\":" + quote(hero.species()) + ","
                + "\"heroClass\":" + quote(hero.heroClass()) + ","
                + "\"level\":" + hero.level() + ","
                + "\"experience\":" + hero.experience() + ","
                + "\"currentHitPoints\":" + hero.currentHitPoints() + ","
                + "\"maxHitPoints\":" + hero.maxHitPoints() + ","
                + "\"currentMagicPoints\":" + hero.currentMagicPoints() + ","
                + "\"maxMagicPoints\":" + hero.maxMagicPoints() + ","
                + "\"armorClass\":" + hero.armorClass() + ","
                + "\"weaponId\":" + nullableQuote(hero.weaponId()) + ","
                + "\"armorId\":" + nullableQuote(hero.armorId()) + ","
                + "\"inventory\":" + hero.inventory().stream().map(HeroHttpServer::quote)
                        .collect(Collectors.joining(",", "[", "]"))
                + ",\"strength\":" + hero.strength()
                + ",\"strengthModifier\":" + hero.strengthModifier()
                + ",\"dexterity\":" + hero.dexterity()
                + ",\"dexterityModifier\":" + hero.dexterityModifier()
                + ",\"constitution\":" + hero.constitution()
                + ",\"constitutionModifier\":" + hero.constitutionModifier()
                + ",\"intelligence\":" + hero.intelligence()
                + ",\"intelligenceModifier\":" + hero.intelligenceModifier()
                + ",\"wisdom\":" + hero.wisdom()
                + ",\"wisdomModifier\":" + hero.wisdomModifier()
                + ",\"charisma\":" + hero.charisma()
                + ",\"charismaModifier\":" + hero.charismaModifier()
                + "}";
    }

    private static String nullableQuote(String value) {
        return value == null ? "null" : quote(value);
    }

    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, "{\"error\":" + quote(message == null ? "Requête invalide." : message) + "}");
    }

    private static void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }

    private static final class JsonObject {
        private final String source;
        private int index;

        private JsonObject(String source) {
            this.source = source;
        }

        static Map<String, Object> parse(String source) {
            return new JsonObject(source).parseObject();
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> values = new HashMap<>();
            skipWhitespace();
            expect('{');
            skipWhitespace();
            if (consume('}')) {
                ensureFinished();
                return values;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                Object value = peek() == '"' ? parseString() : parseInteger();
                if (values.putIfAbsent(key, value) != null) {
                    throw invalidJson();
                }
                skipWhitespace();
                if (consume('}')) {
                    ensureFinished();
                    return values;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder value = new StringBuilder();
            while (index < source.length()) {
                char character = source.charAt(index++);
                if (character == '"') {
                    return value.toString();
                }
                if (character < 0x20) {
                    throw invalidJson();
                }
                if (character != '\\') {
                    value.append(character);
                    continue;
                }
                if (index >= source.length()) {
                    throw invalidJson();
                }
                char escaped = source.charAt(index++);
                switch (escaped) {
                    case '"', '\\', '/' -> value.append(escaped);
                    case 'b' -> value.append('\b');
                    case 'f' -> value.append('\f');
                    case 'n' -> value.append('\n');
                    case 'r' -> value.append('\r');
                    case 't' -> value.append('\t');
                    case 'u' -> value.append(parseUnicodeEscape());
                    default -> throw invalidJson();
                }
            }
            throw invalidJson();
        }

        private char parseUnicodeEscape() {
            if (index + 4 > source.length()) {
                throw invalidJson();
            }
            try {
                char value = (char) Integer.parseInt(source.substring(index, index + 4), 16);
                index += 4;
                return value;
            } catch (NumberFormatException exception) {
                throw invalidJson();
            }
        }

        private Integer parseInteger() {
            int start = index;
            if (peek() == '-') {
                index++;
            }
            while (index < source.length() && Character.isDigit(source.charAt(index))) {
                index++;
            }
            if (start == index || (source.charAt(start) == '-' && start + 1 == index)) {
                throw invalidJson();
            }
            try {
                return Integer.valueOf(source.substring(start, index));
            } catch (NumberFormatException exception) {
                throw invalidJson();
            }
        }

        private void skipWhitespace() {
            while (index < source.length()) {
                char character = source.charAt(index);
                if (character != ' ' && character != '\n' && character != '\r' && character != '\t') {
                    return;
                }
                index++;
            }
        }

        private char peek() {
            return index < source.length() ? source.charAt(index) : '\0';
        }

        private boolean consume(char expected) {
            if (peek() != expected) {
                return false;
            }
            index++;
            return true;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw invalidJson();
            }
        }

        private void ensureFinished() {
            skipWhitespace();
            if (index != source.length()) {
                throw invalidJson();
            }
        }

        private IllegalArgumentException invalidJson() {
            return new IllegalArgumentException("Le corps doit être un objet JSON valide.");
        }
    }
}
