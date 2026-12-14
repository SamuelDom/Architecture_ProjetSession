package rpg.game.domain;

import java.util.Optional;

public interface GameRepository {
    void save(Game game);

    Optional<Game> findById(String id);

    Optional<Game> findActiveGameByHeroId(String heroId);
}
