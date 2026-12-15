package rpg.hero.application;

import java.util.List;
import java.util.Objects;
import rpg.hero.domain.HeroRepository;

public final class ListHeroesUseCase {
    private final HeroRepository heroRepository;
    private final HeroOutputMapper outputMapper;

    public ListHeroesUseCase(HeroRepository heroRepository, HeroOutputMapper outputMapper) {
        this.heroRepository = Objects.requireNonNull(heroRepository);
        this.outputMapper = Objects.requireNonNull(outputMapper);
    }

    public List<HeroOutput> execute(String ownerId) {
        Objects.requireNonNull(ownerId, "L'identifiant du joueur est requis.");
        return heroRepository.findAllByOwner(ownerId).stream()
                .map(outputMapper::toOutput)
                .toList();
    }
}
