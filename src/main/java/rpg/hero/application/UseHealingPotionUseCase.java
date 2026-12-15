package rpg.hero.application;

import java.util.Objects;

import rpg.combat.Dice;
import rpg.hero.domain.Hero;
import rpg.item.Potion;

public final class UseHealingPotionUseCase {

    private final Dice dice;

    public UseHealingPotionUseCase(Dice dice) {
        this.dice = Objects.requireNonNull(dice);
    }

    public int execute(Hero hero, Potion potion) {
        Objects.requireNonNull(hero, "Le héros est obligatoire.");
        Objects.requireNonNull(potion, "La potion est obligatoire.");

        if (!hero.inventory().contains(potion)) {
            throw new IllegalStateException(
                    "Le héros ne possède pas cette potion.");
        }

        int healing = dice.rollDice(potion.getHealingDice())
                + dice.rollDice(potion.getHealingDice())
                + potion.getHealingBonus();

        hero.heal(healing);
        hero.inventory().remove(potion);

        return healing;
    }
}
