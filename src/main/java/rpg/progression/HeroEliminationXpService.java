package rpg.progression;

import java.util.Objects;
import rpg.hero.domain.Hero;

public final class HeroEliminationXpService {

    public static final int ELIMINATION_XP = 300;

    private final LevelUpService levelUpService;

    public HeroEliminationXpService() {
        this.levelUpService = new LevelUpService(new LevelTable());
    }

    public LevelUpResult rewardElimination(
            Hero attacker, int targetHpBefore, int targetHpAfter) {

        Objects.requireNonNull(attacker, "Le héros attaquant est requis.");

        if (targetHpBefore < 0 || targetHpAfter < 0
                || targetHpAfter > targetHpBefore) {
            throw new IllegalArgumentException(
                    "Les PV de la cible sont invalides.");
        }

        if (targetHpBefore > 0 && targetHpAfter == 0) {
            attacker.gainXp(ELIMINATION_XP);
        }

        return levelUpService.checkLevelUp(attacker);
    }
}
