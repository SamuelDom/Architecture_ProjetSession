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
        try {
            HeroId heroId = new HeroId(UUID.fromString(id));
            return heroRepository.findById(heroId).map(outputMapper::toOutput);
        } catch (IllegalArgumentException | NullPointerException exception) {
            return Optional.empty();
        }
    }

    public Optional<HeroOutput> execute(String id, String playerId) {
        try {
            HeroId heroId = new HeroId(UUID.fromString(id));
            return heroRepository.findById(heroId).map(hero -> {
                if (!playerId.equals(hero.playerId())) {
                    throw new ChangeHeroEquipmentUseCase.Rejected(ChangeHeroEquipmentUseCase.Error.FORBIDDEN);
                }
                return outputMapper.toOutput(hero);
            });
        } catch (IllegalArgumentException | NullPointerException exception) {
            return Optional.empty();
        }
    }
}
