package rpg.combat;

import java.util.Objects;
import rpg.hero.domain.Hero;
import rpg.item.Weapon;

public final class HeroAttackCalculator {

    private static final int PROFICIENCY_BONUS = 2;
    private final DiceRoller dice;

    public enum Outcome {
        HIT, MISS, CRITICAL_HIT, CRITICAL_MISS
    }

    public record Result(
            int roll,
            int attackTotal,
            int targetArmorClass,
            Outcome outcome,
            int damage) {
    }

    public HeroAttackCalculator(DiceRoller dice) {
        this.dice = Objects.requireNonNull(dice);
    }

    public Result calculate(Hero attacker, Hero target) {
        Objects.requireNonNull(attacker);
        Objects.requireNonNull(target);

        Weapon weapon = attacker.equipment().getMainWeapon();

        int modifier = attacker.attackModifier();
        int damageFaces = weapon == null ? 4 : weapon.getDamageDice();

        int roll = dice.roll(20);
        int attackTotal = roll + modifier + PROFICIENCY_BONUS;
        int armorClass = target.currentArmor();

        Outcome outcome;

        if (roll == 1) {
            outcome = Outcome.CRITICAL_MISS;
        } else if (roll == 20) {
            outcome = Outcome.CRITICAL_HIT;
        } else if (attackTotal >= armorClass) {
            outcome = Outcome.HIT;
        } else {
            outcome = Outcome.MISS;
        }

        int damage = 0;

        if (outcome == Outcome.HIT || outcome == Outcome.CRITICAL_HIT) {
            damage = dice.roll(damageFaces) + modifier;

            if (outcome == Outcome.CRITICAL_HIT) {
                damage += dice.roll(damageFaces);
            }

            damage = Math.max(0, damage);
        }

        return new Result(
                roll,
                attackTotal,
                armorClass,
                outcome,
                damage);
    }
}
