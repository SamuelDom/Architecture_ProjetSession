package rpg.game.application;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rpg.game.domain.Game;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;

class GetGameDetailsUseCaseTest {

    private final InMemoryGameRepository games =
            new InMemoryGameRepository();

    private final HeroFactory factory =
            new HeroFactory(new InMemoryHeroRepository());

    private final GetGameDetailsUseCase useCase =
            new GetGameDetailsUseCase(games);

    private Hero first;
    private Hero second;
    private Game game;

    @BeforeEach
    void setUp() {
        first = createHero("Aria");
        second = createHero("Thorin");

        game = new Game(
                "g-5",
                "l-12",
                List.of(first, second),
                List.of(
                        new Game.Participant("p-1", first.id().toString()),
                        new Game.Participant("p-2", second.id().toString())),
                Game.State.IN_PROGRESS,
                null);

        games.save(game);
    }

    @Test
    void participantCanConsultGame() {
        var details = useCase.execute("g-5", "p-1");

        assertEquals("g-5", details.id());
        assertEquals("l-12", details.lobbyId());
        assertEquals("FREE_FOR_ALL", details.mode());
        assertEquals("IN_PROGRESS", details.state());
        assertNull(details.winnerHeroId());
        assertEquals(2, details.heroes().size());
    }

    @Test
    void outsiderCannotConsultGame() {
        assertThrows(
                GetGameDetailsUseCase.ForbiddenException.class,
                () -> useCase.execute("g-5", "p-3"));
    }

    @Test
    void unknownGameIsRejected() {
        assertThrows(
                GetGameDetailsUseCase.GameNotFoundException.class,
                () -> useCase.execute("g-999", "p-1"));
    }

    @Test
    void returnsOnlyPublicHeroInformation() {
        var details = useCase.execute("g-5", "p-1");
        var hero = details.heroes().get(0);

        assertEquals(first.id().toString(), hero.id());
        assertEquals("Aria", hero.name());
        assertEquals("p-1", hero.playerId());
        assertEquals(first.level(), hero.level());
        assertEquals(first.currentHitPoints(), hero.currentHitPoints());
        assertEquals(first.maxHitPoints(), hero.maxHitPoints());

        var fields = GetGameDetailsUseCase.HeroDetails.class
                .getRecordComponents();

        assertEquals(
                List.of("id", "name", "playerId", "level",
                        "currentHitPoints", "maxHitPoints"),
                java.util.Arrays.stream(fields)
                        .map(java.lang.reflect.RecordComponent::getName)
                        .toList());
    }

    @Test
    void finishedGameShowsWinnerAndRemainsAccessible() {
        games.save(game.finish(first.id().toString()));

        var details = useCase.execute("g-5", "p-2");

        assertEquals("FINISHED", details.state());
        assertEquals(first.id().toString(), details.winnerHeroId());
    }

    private Hero createHero(String name) {
        return factory.create(
                new HeroName(name),
                Species.HUMAN,
                HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));
    }
}
