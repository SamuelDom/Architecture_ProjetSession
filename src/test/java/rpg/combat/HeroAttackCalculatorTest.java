package rpg.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.Queue;

import org.junit.jupiter.api.Test;

import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;

class HeroAttackCalculatorTest {

    private Hero createHero(String name) {
        return new HeroFactory(new InMemoryHeroRepository()).create(
                new HeroName(name),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));
    }

    private static final class FixedDice implements DiceRoller {
        private final Queue<Integer> rolls = new ArrayDeque<>();

        FixedDice(int... values) {
            for (int value : values) {
                rolls.add(value);
            }
        }

        @Override
        public int roll(int faces) {
            if (rolls.isEmpty()) {
                throw new AssertionError("Aucun dé prévu.");
            }

            int value = rolls.remove();

            if (value < 1 || value > faces) {
                throw new AssertionError(
                        "Jet invalide : " + value + " pour d" + faces);
            }

            return value;
        }
    }

    @Test
    void successfulAttackDealsDamage() {
        Hero attacker = createHero("Aria");
        Hero target = createHero("Thorin");

        HeroAttackCalculator calculator =
                new HeroAttackCalculator(new FixedDice(15, 3));

        var result = calculator.calculate(attacker, target);

        assertEquals(HeroAttackCalculator.Outcome.HIT, result.outcome());
        assertEquals(15, result.roll());
        assertEquals(19, result.attackTotal());
        assertEquals(16, result.targetArmorClass());
        assertEquals(5, result.damage());
    }

    @Test
    void missedAttackDealsNoDamage() {
        Hero attacker = createHero("Aria");
        Hero target = createHero("Thorin");

        HeroAttackCalculator calculator =
                new HeroAttackCalculator(new FixedDice(2));

        var result = calculator.calculate(attacker, target);

        assertEquals(HeroAttackCalculator.Outcome.MISS, result.outcome());
        assertEquals(0, result.damage());
    }

    @Test
    void naturalOneAlwaysMisses() {
        Hero attacker = createHero("Aria");
        Hero target = createHero("Thorin");

        HeroAttackCalculator calculator =
                new HeroAttackCalculator(new FixedDice(1));

        var result = calculator.calculate(attacker, target);

        assertEquals(
                HeroAttackCalculator.Outcome.CRITICAL_MISS,
                result.outcome());
        assertEquals(0, result.damage());
    }

    @Test
    void naturalTwentyDoublesOnlyDamageDice() {
        Hero attacker = createHero("Aria");
        Hero target = createHero("Thorin");

        HeroAttackCalculator calculator =
                new HeroAttackCalculator(new FixedDice(20, 3, 4));

        var result = calculator.calculate(attacker, target);

        assertEquals(
                HeroAttackCalculator.Outcome.CRITICAL_HIT,
                result.outcome());

        assertEquals(9, result.damage());
    }

    @Test
    void unarmedAttackUsesStrengthAndD4() {
        Hero attacker = createHero("Aria");
        Hero target = createHero("Thorin");

        attacker.equipment().removeWeapon();
        assertNull(attacker.equipment().getMainWeapon());

        HeroAttackCalculator calculator =
                new HeroAttackCalculator(new FixedDice(12, 4));

        var result = calculator.calculate(attacker, target);

        assertEquals(HeroAttackCalculator.Outcome.HIT, result.outcome());
        assertEquals(16, result.attackTotal());
        assertEquals(6, result.damage());
    }
}
