package rpg.hero.domain;

import java.util.Objects;
import java.util.UUID;
import rpg.hero.domain.exception.HeroNameAlreadyTakenException;

public final class HeroFactory {
    private final HeroRepository heroRepository;

    public HeroFactory(HeroRepository heroRepository) {
        this.heroRepository = Objects.requireNonNull(heroRepository);
    }

    public Hero create(HeroName name, Species species, HeroClass heroClass,
                       Characteristics characteristics) {
        return create(name, species, heroClass, characteristics, null);
    }

    public Hero create(HeroName name, Species species, HeroClass heroClass,
                       Characteristics characteristics, String playerId) {
        if (heroRepository.existsByName(name)) {
            throw new HeroNameAlreadyTakenException(name.value());
        }
        return new Hero(new HeroId(UUID.randomUUID()), name, species, heroClass, characteristics, playerId);
    }
}
