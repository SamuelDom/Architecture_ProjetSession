package rpg.hero.application;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import rpg.combat.Dice;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.item.Potion;

class UseHealingPotionUseCaseTest {

    private Hero createHero() {
        var repository = new InMemoryHeroRepository();
        var factory = new HeroFactory(repository);

        return factory.create(
                new HeroName("GuerrierTest"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(12, 12, 12, 12, 12, 12));
    }

    @Test
    void potionHealsBetweenFourAndTenHitPoints() {
        Hero hero = createHero();
        hero.takeDamage(12);

        Potion potion = new Potion("Potion de soin", 4, 2);
        hero.inventory().add(potion);

        int before = hero.currentHitPoints();

        int healing = new UseHealingPotionUseCase(new Dice())
                .execute(hero, potion);

        assertTrue(healing >= 4 && healing <= 10);
        assertEquals(Math.min(hero.maxHitPoints(), before + healing),
                hero.currentHitPoints());
    }

    @Test
    void healingNeverExceedsMaximumHitPoints() {
        Hero hero = createHero();
        hero.takeDamage(1);

        Potion potion = new Potion("Potion de soin", 4, 2);
        hero.inventory().add(potion);

        new UseHealingPotionUseCase(new Dice()).execute(hero, potion);

        assertEquals(hero.maxHitPoints(), hero.currentHitPoints());
    }

    @Test
    void usingPotionConsumesExactlyOnePotion() {
        Hero hero = createHero();
        int initialInventorySize = hero.inventory().size();

        Potion first = new Potion("Potion de soin", 4, 2);
        Potion second = new Potion("Potion de soin", 4, 2);

        hero.inventory().add(first);
        hero.inventory().add(second);

        new UseHealingPotionUseCase(new Dice()).execute(hero, first);

        assertEquals(initialInventorySize + 1, hero.inventory().size());
        assertFalse(hero.inventory().contains(first));
        assertTrue(hero.inventory().contains(second));
    }

    @Test
    void missingPotionIsRejectedWithoutChangingHitPoints() {
        Hero hero = createHero();
        hero.takeDamage(5);

        Potion potion = new Potion("Potion de soin", 4, 2);
        int before = hero.currentHitPoints();

        assertThrows(IllegalStateException.class,
                () -> new UseHealingPotionUseCase(new Dice())
                        .execute(hero, potion));

        assertEquals(before, hero.currentHitPoints());
        assertEquals(2, hero.inventory().size());
    }
}
