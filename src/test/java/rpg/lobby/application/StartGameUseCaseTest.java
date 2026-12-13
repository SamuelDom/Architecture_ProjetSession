package rpg.lobby.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rpg.game.domain.Game;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.Hero;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.HeroRepository;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

class StartGameUseCaseTest {
    private final HeroRepository heroes = new InMemoryHeroRepository();
    private final HeroFactory heroFactory = new HeroFactory(heroes);
    private final InMemoryLobbyRepository lobbies = new InMemoryLobbyRepository();
    private final InMemoryGameRepository games = new InMemoryGameRepository();

    @Test
    void startsWithExactlyTheSelectedHeroesAndLocksTheLobby() {
        Hero first = createHero("Aria");
        Hero second = createHero("Thorin");
        Lobby lobby = new Lobby("l-1", "p-1", Lobby.State.OPEN, List.of(
                new Lobby.Member("p-1", "Joueur 1", Optional.empty()),
                new Lobby.Member("p-2", "Joueur 2", Optional.empty())))
                .selectHero("p-1", new Lobby.SelectedHero(first.id().toString(), first.name().value()))
                .selectHero("p-2", new Lobby.SelectedHero(second.id().toString(), second.name().value()));
        lobbies.save(lobby);

        Game game = useCase("g-5").execute("l-1", "p-1");

        assertEquals("g-5", game.id());
        assertEquals(List.of(first, second), game.party());
        Lobby lockedLobby = lobbies.findById("l-1").orElseThrow();
        assertTrue(lockedLobby.isStarted());
        assertThrows(LobbyException.GameAlreadyStarted.class, () -> lockedLobby.join("p-3", "Joueur 3"));
        assertThrows(LobbyException.GameAlreadyStarted.class, () -> lockedLobby.leave("p-2", "p-2"));
        assertThrows(LobbyException.GameAlreadyStarted.class,
                () -> lockedLobby.selectHero("p-2",
                        new Lobby.SelectedHero(first.id().toString(), first.name().value())));
        assertThrows(LobbyException.GameAlreadyStarted.class,
                () -> useCase("g-6").execute("l-1", "p-1"));
    }

    @Test
    void onlyHostCanStart() {
        Hero hero = createHero("Aria");
        Lobby lobby = readyLobby(hero);
        lobbies.save(lobby);

        assertThrows(LobbyException.NotHost.class,
                () -> useCase("g-5").execute("l-1", "p-2"));
        assertFalse(lobbies.findById("l-1").orElseThrow().isStarted());
    }

    @Test
    void requiresEveryMemberToSelectAHero() {
        Hero hero = createHero("Aria");
        Lobby lobby = new Lobby("l-1", "p-1", Lobby.State.OPEN, List.of(
                new Lobby.Member("p-1", "Joueur 1", Optional.empty()),
                new Lobby.Member("p-2", "Joueur 2", Optional.empty())))
                .selectHero("p-1", new Lobby.SelectedHero(hero.id().toString(), hero.name().value()));
        lobbies.save(lobby);

        assertThrows(LobbyException.PlayersNotReady.class,
                () -> useCase("g-5").execute("l-1", "p-1"));
        assertFalse(lobbies.findById("l-1").orElseThrow().isStarted());
    }

    @Test
    void rejectsSinglePlayerAndSupportsFourMembers() {
        Hero hero = createHero("Aria");
        Lobby lobby = readyLobby(hero);
        lobbies.save(lobby);
        assertThrows(LobbyException.NotEnoughPlayers.class,
                () -> useCase("g-5").execute("l-1", "p-1"));
        assertFalse(lobbies.findById("l-1").orElseThrow().isStarted());

        List<Hero> fourHeroes = List.of(
                createHero("Borin"), createHero("Celia"),
                createHero("Doran"), createHero("Eira"));
        Lobby fourPlayerLobby = new Lobby("l-3", "p-1", Lobby.State.OPEN, List.of(
                new Lobby.Member("p-1", "Joueur 1", Optional.empty())));
        for (int index = 0; index < fourHeroes.size(); index++) {
            String playerId = "p-" + (index + 1);
            if (index > 0) {
                fourPlayerLobby = fourPlayerLobby.join(playerId, "Joueur " + (index + 1));
            }
            Hero memberHero = fourHeroes.get(index);
            fourPlayerLobby = fourPlayerLobby.selectHero(
                    playerId,
                    new Lobby.SelectedHero(memberHero.id().toString(), memberHero.name().value()));
        }
        lobbies.save(fourPlayerLobby);
        assertEquals(fourHeroes, useCase("g-7").execute("l-3", "p-1").party());

        Lobby fullLobby = new Lobby("l-2", "p-1", Lobby.State.OPEN, List.of(
                new Lobby.Member("p-1", "Joueur 1", Optional.empty())))
                .join("p-2", "Joueur 2")
                .join("p-3", "Joueur 3")
                .join("p-4", "Joueur 4");
        assertThrows(IllegalStateException.class, () -> fullLobby.join("p-5", "Joueur 5"));
    }

    private Lobby readyLobby(Hero hero) {
        return new Lobby("l-1", "p-1", Lobby.State.OPEN, List.of(
                new Lobby.Member("p-1", "Joueur 1", Optional.empty())))
                .selectHero("p-1", new Lobby.SelectedHero(hero.id().toString(), hero.name().value()));
    }

    private Hero createHero(String name) {
        Hero hero = heroFactory.create(new HeroName(name), Species.HUMAN, HeroClass.WARRIOR,
                new Characteristics(14, 12, 14, 10, 10, 10));
        heroes.save(hero);
        return hero;
    }

    private StartGameUseCase useCase(String gameId) {
        return new StartGameUseCase(lobbies, heroes, games, () -> gameId);
    }
}
