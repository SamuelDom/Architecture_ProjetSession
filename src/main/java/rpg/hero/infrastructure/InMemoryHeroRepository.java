package rpg.hero.infrastructure;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroId;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.HeroRepository;
import rpg.hero.domain.exception.HeroNameAlreadyTakenException;

public final class InMemoryHeroRepository implements HeroRepository {
    private final Map<HeroId, Hero> heroes = new LinkedHashMap<>();

    @Override
    public synchronized void save(Hero hero) {
        boolean nameAlreadyTaken = heroes.values().stream()
                .anyMatch(existing -> !existing.id().equals(hero.id())
                        && existing.name().value().equalsIgnoreCase(hero.name().value()));
        if (nameAlreadyTaken) {
            throw new HeroNameAlreadyTakenException(hero.name().value());
        }
        heroes.put(hero.id(), hero);
    }

    @Override
    public synchronized Optional<Hero> findById(HeroId id) {
        return Optional.ofNullable(heroes.get(id));
    }

    @Override
    public synchronized boolean existsByName(HeroName name) {
        return heroes.values().stream()
                .anyMatch(hero -> hero.name().value().equalsIgnoreCase(name.value()));
    }

    @Override
    public synchronized List<Hero> findAllByOwner(String ownerId) {
        return heroes.values().stream()
                .filter(hero -> ownerId.equals(hero.playerId()))
                .toList();
    }
}
