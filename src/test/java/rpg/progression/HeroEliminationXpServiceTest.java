package rpg.progression;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;

class HeroEliminationXpServiceTest {

    private Hero createHero() {
        return new HeroFactory(new InMemoryHeroRepository()).create(
                new HeroName("Thorin"),
                Species.DWARF,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 16, 8, 10, 13));
    }

    @Test
    void awards300XpForElimination() {
        Hero hero = createHero();

        new HeroEliminationXpService()
                .rewardElimination(hero, 10, 0);

        assertEquals(300, hero.getTotalXp());
    }

    @Test
    void levelsUpImmediatelyAfterElimination() {
        Hero hero = createHero();

        LevelUpResult result = new HeroEliminationXpService()
                .rewardElimination(hero, 10, 0);

        assertTrue(result.leveledUp());
        assertEquals(2, hero.level());
        assertEquals(300, hero.getTotalXp());
    }

    @Test
    void increasesMaximumAndCurrentHitPoints() {
        Hero hero = createHero();
        hero.takeDamage(5);

        LevelUpResult result = new HeroEliminationXpService()
                .rewardElimination(hero, 10, 0);

        assertEquals(10, result.hpGained());
        assertEquals(26, hero.maxHitPoints());
        assertEquals(21, hero.currentHitPoints());
    }

    @Test
    void doesNotAwardXpWithoutElimination() {
        Hero hero = createHero();

        new HeroEliminationXpService()
                .rewardElimination(hero, 10, 5);

        assertEquals(0, hero.getTotalXp());
        assertEquals(1, hero.level());
    }

    @Test
    void doesNotRewardAlreadyDefeatedTarget() {
        Hero hero = createHero();
        HeroEliminationXpService service =
                new HeroEliminationXpService();

        service.rewardElimination(hero, 10, 0);
        service.rewardElimination(hero, 0, 0);

        assertEquals(300, hero.getTotalXp());
        assertEquals(2, hero.level());
    }

    @Test
    void accumulatesExperienceAcrossEliminations() {
        Hero hero = createHero();
        HeroEliminationXpService service =
                new HeroEliminationXpService();

        service.rewardElimination(hero, 10, 0);
        service.rewardElimination(hero, 15, 0);
        service.rewardElimination(hero, 20, 0);

        assertEquals(900, hero.getTotalXp());
        assertEquals(3, hero.level());
        assertEquals(36, hero.maxHitPoints());
    }
}
