package rpg.game.application;

import java.util.List;
import java.util.Objects;
import rpg.game.domain.Game;
import rpg.game.domain.GameRepository;
import rpg.hero.domain.Hero;

public final class GetGameDetailsUseCase {

    private final GameRepository games;

    public GetGameDetailsUseCase(GameRepository games) {
        this.games = Objects.requireNonNull(games);
    }

    public GameDetails execute(String gameId, String requesterId) {
        Game game = games.findById(gameId)
                .orElseThrow(() -> new GameNotFoundException(gameId));

        if (!game.hasPlayer(requesterId)) {
            throw new ForbiddenException();
        }

        List<HeroDetails> heroes = game.participants().stream()
                .map(participant -> {
                    Hero hero = game.party().stream()
                            .filter(h -> h.id().toString()
                                    .equals(participant.heroId()))
                            .findFirst()
                            .orElseThrow();

                    return new HeroDetails(
                            hero.id().toString(),
                            hero.name().value(),
                            participant.playerId(),
                            hero.level(),
                            hero.currentHitPoints(),
                            hero.maxHitPoints());
                })
                .toList();

        return new GameDetails(
                game.id(),
                game.lobbyId(),
                "FREE_FOR_ALL",
                game.state().name(),
                game.winnerHeroId(),
                heroes);
    }

    public record GameDetails(
            String id,
            String lobbyId,
            String mode,
            String state,
            String winnerHeroId,
            List<HeroDetails> heroes) {
    }

    public record HeroDetails(
            String id,
            String name,
            String playerId,
            int level,
            int currentHitPoints,
            int maxHitPoints) {
    }

    public static final class GameNotFoundException extends RuntimeException {
        public GameNotFoundException(String gameId) {
            super("Partie introuvable : " + gameId);
        }
    }

    public static final class ForbiddenException extends RuntimeException {
        public ForbiddenException() {
            super("Vous ne participez pas à cette partie.");
        }
    }
}
