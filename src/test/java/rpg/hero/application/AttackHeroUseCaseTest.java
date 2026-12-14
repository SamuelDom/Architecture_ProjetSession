package rpg.hero.application;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rpg.combat.DiceRoller;
import rpg.game.domain.Game;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;

class AttackHeroUseCaseTest {

    private InMemoryHeroRepository heroes;
    private InMemoryGameRepository games;
    private Hero attacker;
    private Hero target;

    @BeforeEach
    void setUp() {
        heroes = new InMemoryHeroRepository();
        games = new InMemoryGameRepository();

        HeroFactory factory = new HeroFactory(heroes);

        attacker = factory.create(
                new HeroName("Aria"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        target = factory.create(
                new HeroName("Thorin"),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));

        heroes.save(attacker);
        heroes.save(target);

        Game game = new Game(
                "g-5",
                "l-12",
                List.of(attacker, target),
                List.of(
                        new Game.Participant(
                                "p-1", attacker.id().toString()),
                        new Game.Participant(
                                "p-2", target.id().toString())),
                Game.State.IN_PROGRESS,
                null);

        games.save(game);
    }

    @Test
    void successfulAttackReducesTargetHitPoints() {
        DiceRoller dice = new FixedDice(15, 3);
        AttackHeroUseCase useCase =
                new AttackHeroUseCase(heroes, games, dice);

        int initialHp = target.currentHitPoints();

        var result = useCase.execute(
                attacker.id().toString(),
                target.id().toString(),
                "p-1");

        assertEquals("HIT", result.outcome());
        assertEquals(5, result.damage());
        assertEquals(initialHp - 5, target.currentHitPoints());
        assertFalse(result.targetDefeated());
        assertEquals("IN_PROGRESS", result.gameState());
    }

    @Test
    void missedAttackDoesNotReduceHitPoints() {
        AttackHeroUseCase useCase =
                new AttackHeroUseCase(heroes, games, new FixedDice(2));

        int initialHp = target.currentHitPoints();

        var result = useCase.execute(
                attacker.id().toString(),
                target.id().toString(),
                "p-1");

        assertEquals("MISS", result.outcome());
        assertEquals(0, result.damage());
        assertEquals(initialHp, target.currentHitPoints());
    }

    @Test
    void playerCannotAttackUsingAnotherPlayersHero() {
        AttackHeroUseCase useCase =
                new AttackHeroUseCase(heroes, games, new FixedDice(15, 3));

        var exception = assertThrows(
                AttackHeroUseCase.AttackException.class,
                () -> useCase.execute(
                        attacker.id().toString(),
                        target.id().toString(),
                        "p-2"));

        assertEquals("FORBIDDEN", exception.code());
        assertEquals(403, exception.status());
    }


    @Test
    void defeatingLastOpponentGrantsRewardsAndFinishesGame() {
        AttackHeroUseCase useCase =
                new AttackHeroUseCase(
                        heroes, games, new FixedDice(20, 4, 4));

        target.takeDamage(target.currentHitPoints() - 1);

        int initialXp = attacker.experience();
        int initialInventorySize = attacker.inventory().size();

        var result = useCase.execute(
                attacker.id().toString(),
                target.id().toString(),
                "p-1");

        assertEquals("CRITICAL_HIT", result.outcome());
        assertEquals(0, target.currentHitPoints());
        assertTrue(result.targetDefeated());

        assertEquals(300, result.experienceGained());
        assertEquals(initialXp + 300, attacker.experience());

        assertNotNull(result.itemGained());
        assertEquals(initialInventorySize + 1,
                attacker.inventory().size());

        assertEquals("FINISHED", result.gameState());

        Game finishedGame = games.findById("g-5").orElseThrow();

        assertEquals(Game.State.FINISHED, finishedGame.state());
        assertEquals(
                attacker.id().toString(),
                finishedGame.winnerHeroId());
    }

    private static final class FixedDice implements DiceRoller {

        private final int[] rolls;
        private int index;

        FixedDice(int... rolls) {
            this.rolls = rolls;
        }

        @Override
        public int roll(int faces) {
            if (index >= rolls.length) {
                throw new AssertionError("Aucun dé prévu.");
            }

            int value = rolls[index++];

            if (value < 1 || value > faces) {
                throw new AssertionError("Jet invalide pour d" + faces);
            }

            return value;
        }
    }
}
