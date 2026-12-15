package rpg.hero.application;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import rpg.hero.domain.HeroId;
import rpg.hero.domain.HeroRepository;

public final class GetHeroUseCase {

    private final HeroRepository heroRepository;
    private final HeroOutputMapper outputMapper;

    public GetHeroUseCase(HeroRepository heroRepository, HeroOutputMapper outputMapper) {
        this.heroRepository = Objects.requireNonNull(heroRepository);
        this.outputMapper = Objects.requireNonNull(outputMapper);
    }

    public Optional<HeroOutput> execute(String id) {
        HeroId heroId = new HeroId(UUID.fromString(id));
        return heroRepository.findById(heroId).map(outputMapper::toOutput);
    }

    public Optional<HeroOutput> execute(String id, String playerId) {
        HeroId heroId = new HeroId(UUID.fromString(id));
        return heroRepository.findById(heroId).map(hero -> {
            if (!playerId.equals(hero.playerId())) {
                throw new ChangeHeroEquipmentUseCase.Rejected(ChangeHeroEquipmentUseCase.Error.FORBIDDEN);
            }
            return outputMapper.toOutput(hero);
        });
    }
}
