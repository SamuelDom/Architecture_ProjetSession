package hero.infrastructure;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import rpg.game.application.GetGameDetailsUseCase;
import rpg.game.application.GetGameDetailsUseCase.GameDetails;
import rpg.game.application.GetGameDetailsUseCase.HeroDetails;

public final class GameHttpHandler implements HttpHandler {

    private final GetGameDetailsUseCase getGameDetails;

    public GameHttpHandler(GetGameDetailsUseCase getGameDetails) {
        this.getGameDetails = Objects.requireNonNull(getGameDetails);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String[] parts = path.split("/", -1);

        if (parts.length != 3
                || !"games".equals(parts[1])
                || parts[2].isBlank()) {
            sendError(exchange, 404, "GAME_NOT_FOUND");
            return;
        }

        if (!"GET".equals(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "GET");
            sendError(exchange, 405, "METHOD_NOT_ALLOWED");
            return;
        }

        if (exchange.getPrincipal() == null) {
            sendError(exchange, 401, "AUTHENTICATION_REQUIRED");
            return;
        }

        String gameId = parts[2];
        String requesterId = exchange.getPrincipal().getUsername();

        try {
            GameDetails details = getGameDetails.execute(
                    gameId, requesterId);
            sendJson(exchange, 200, serializeDetails(details));

        } catch (GetGameDetailsUseCase.GameNotFoundException exception) {
            sendError(exchange, 404, "GAME_NOT_FOUND");

        } catch (GetGameDetailsUseCase.ForbiddenException exception) {
            sendError(exchange, 403, "FORBIDDEN");
        }
    }

    private static String serializeDetails(GameDetails game) {
        StringBuilder json = new StringBuilder("{")
                .append("\"id\":").append(quote(game.id())).append(",")
                .append("\"lobbyId\":").append(quote(game.lobbyId())).append(",")
                .append("\"mode\":").append(quote(game.mode())).append(",")
                .append("\"state\":").append(quote(game.state())).append(",")
                .append("\"winnerHeroId\":")
                .append(game.winnerHeroId() == null
                        ? "null"
                        : quote(game.winnerHeroId()))
                .append(",\"heroes\":[");

        for (int i = 0; i < game.heroes().size(); i++) {
            if (i > 0) {
                json.append(",");
            }

            HeroDetails hero = game.heroes().get(i);

            json.append("{")
                    .append("\"id\":").append(quote(hero.id())).append(",")
                    .append("\"name\":").append(quote(hero.name())).append(",")
                    .append("\"playerId\":").append(quote(hero.playerId())).append(",")
                    .append("\"level\":").append(hero.level()).append(",")
                    .append("\"currentHitPoints\":")
                    .append(hero.currentHitPoints()).append(",")
                    .append("\"maxHitPoints\":")
                    .append(hero.maxHitPoints())
                    .append("}");
        }

        return json.append("]}").toString();
    }

    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");

        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);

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
                        json.append(
                                String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }

        return json.append('"').toString();
    }

    private static void sendError(
            HttpExchange exchange,
            int status,
            String error) throws IOException {

        sendJson(exchange, status,
                "{\"error\":" + quote(error) + "}");
    }

    private static void sendJson(
            HttpExchange exchange,
            int status,
            String body) throws IOException {

        byte[] response = body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=utf-8");

        exchange.sendResponseHeaders(status, response.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(response);
        }
    }
}
