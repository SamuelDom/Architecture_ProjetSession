package rpg.hero.application;

import java.util.Objects;

import rpg.combat.DiceRoller;
import rpg.combat.HeroAttackCalculator;
import rpg.game.domain.Game;
import rpg.game.domain.GameRepository;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroId;
import rpg.hero.domain.HeroRepository;
import rpg.item.Potion;
import rpg.progression.LevelTable;
import rpg.progression.LevelUpService;

public final class AttackHeroUseCase {

    private final HeroRepository heroes;
    private final GameRepository games;
    private final HeroAttackCalculator calculator;

    public AttackHeroUseCase(
            HeroRepository heroes,
            GameRepository games,
            DiceRoller dice) {

        this.heroes = Objects.requireNonNull(heroes);
        this.games = Objects.requireNonNull(games);
        this.calculator = new HeroAttackCalculator(dice);
    }

    public AttackResult execute(
            String attackerId,
            String targetId,
            String requesterId) {

        if (targetId == null || targetId.isBlank()) {
            throw new AttackException("INVALID_REQUEST", 400);
        }

        Hero attacker = heroes.findById(
                parseHeroId(attackerId, "HERO_NOT_FOUND"))
                .orElseThrow(() ->
                        new AttackException("HERO_NOT_FOUND", 404));

        if (attackerId.equals(targetId)) {
            throw new AttackException("INVALID_TARGET", 422);
        }

        Hero target = heroes.findById(
                parseHeroId(targetId, "TARGET_NOT_FOUND"))
                .orElseThrow(() ->
                        new AttackException("TARGET_NOT_FOUND", 404));

        Game game = games.findActiveGameByHeroId(attackerId)
                .orElseThrow(() ->
                        new AttackException("HERO_NOT_IN_GAME", 409));

        boolean isOwner = game.participants().stream()
                .anyMatch(participant ->
                        participant.heroId().equals(attackerId)
                        && participant.playerId().equals(requesterId));

        if (!isOwner) {
            throw new AttackException("FORBIDDEN", 403);
        }

        boolean targetInGame = game.party().stream()
                .anyMatch(hero ->
                        hero.id().toString().equals(targetId));

        if (!targetInGame) {
            throw new AttackException(
                    "TARGET_NOT_IN_SAME_GAME", 409);
        }

        if (!attacker.isAlive()) {
            throw new AttackException("HERO_OUT_OF_COMBAT", 409);
        }

        if (!target.isAlive()) {
            throw new AttackException("TARGET_OUT_OF_COMBAT", 409);
        }

        HeroAttackCalculator.Result attack =
                calculator.calculate(attacker, target);

        target.takeDamage(attack.damage());
        heroes.save(target);

        int experienceGained = 0;
        String itemGained = null;

        if (target.isDefeated()) {
            experienceGained = 300;
            attacker.gainXp(experienceGained);

            new LevelUpService(new LevelTable())
                    .checkLevelUp(attacker);

            if (!attacker.inventory().isFull()) {
                Potion potion = new Potion("Potion de soin", 4, 2);
                attacker.inventory().add(potion);
                itemGained = potion.getName();
            }

            heroes.save(attacker);
        }

        long livingHeroes = game.party().stream()
                .filter(Hero::isAlive)
                .count();

        if (livingHeroes == 1) {
            Hero winner = game.party().stream()
                    .filter(Hero::isAlive)
                    .findFirst()
                    .orElseThrow();

            game = game.finish(winner.id().toString());
            games.save(game);
        }

        return new AttackResult(
                attackerId,
                targetId,
                attack.roll(),
                attack.attackTotal(),
                attack.targetArmorClass(),
                attack.outcome().name(),
                attack.damage(),
                target.currentHitPoints(),
                target.isDefeated(),
                experienceGained,
                itemGained,
                game.state().name());
    }

    private static HeroId parseHeroId(
            String value, String errorCode) {

        try {
            return new HeroId(java.util.UUID.fromString(value));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AttackException(errorCode, 404);
        }
    }

    public record AttackResult(
            String attackerId,
            String targetId,
            int roll,
            int attackTotal,
            int targetArmorClass,
            String outcome,
            int damage,
            int targetHitPoints,
            boolean targetDefeated,
            int experienceGained,
            String itemGained,
            String gameState) {
    }

    public static final class AttackException
            extends RuntimeException {

        private final String code;
        private final int status;

        public AttackException(String code, int status) {
            super(code);
            this.code = code;
            this.status = status;
        }

        public String code() {
            return code;
        }

        public int status() {
            return status;
        }
    }
}
