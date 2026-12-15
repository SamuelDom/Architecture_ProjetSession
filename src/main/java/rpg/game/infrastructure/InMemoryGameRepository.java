package rpg.game.infrastructure;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import rpg.game.domain.Game;
import rpg.game.domain.GameRepository;

public final class InMemoryGameRepository implements GameRepository {
    private final ConcurrentMap<String, Game> games = new ConcurrentHashMap<>();

    @Override
    public void save(Game game) {
        Objects.requireNonNull(game, "game");
        games.put(game.id(), game);
    }

    @Override
    public Optional<Game> findById(String id) {
        return Optional.ofNullable(games.get(id));
    }

    @Override
    public Optional<Game> findActiveGameByHeroId(String heroId) {
        return games.values().stream()
                .filter(game -> !game.isFinished())
                .filter(game -> game.party().stream()
                        .anyMatch(hero -> hero.id().toString().equals(heroId)))
                .findFirst();
    }
}
