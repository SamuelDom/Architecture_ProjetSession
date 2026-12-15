package rpg.combat;

import java.util.concurrent.ThreadLocalRandom;

public final class RandomDiceRoller implements DiceRoller {
    @Override
    public int roll(int faces) {
        if (faces < 2) {
            throw new IllegalArgumentException("Un dé doit avoir au moins 2 faces.");
        }
        return ThreadLocalRandom.current().nextInt(1, faces + 1);
    }
}
