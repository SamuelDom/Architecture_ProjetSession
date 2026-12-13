package rpg.lobby.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rpg.hero.domain.Characteristics;
import rpg.hero.domain.HeroClass;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroName;
import rpg.hero.domain.Species;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;

class SelectHeroUseCaseTest {

    @Test
    void playerCanSelectExistingHero() {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();

        var heroFactory = new HeroFactory(heroRepository);

        var hero = heroFactory.create(
                new HeroName("Arthur"),
                Species.values()[0],
                HeroClass.values()[0],
                new Characteristics(12, 12, 12, 12, 12, 12));

        heroRepository.save(hero);

        lobbyRepository.save(new Lobby(
                "lobby1",
                "p1",
                Lobby.State.OPEN,
                List.of(
                        new Lobby.Member("p1", "Joueur1", Optional.empty()),
                        new Lobby.Member("p2", "Joueur2", Optional.empty())
                )));

        var useCase = new SelectHeroUseCase(
                lobbyRepository, heroRepository);

        useCase.execute(
                "lobby1",
                "p2",
                "p2",
                hero.id().toString());

        var updatedLobby = lobbyRepository
                .findById("lobby1")
                .orElseThrow();

        var selectedHero = updatedLobby.members().get(1)
                .selectedHero()
                .orElseThrow();

        assertEquals(hero.id().toString(), selectedHero.id());
        assertEquals("Arthur", selectedHero.name());

        assertTrue(updatedLobby.members().get(0)
                .selectedHero().isEmpty());

        assertEquals("p1", updatedLobby.hostId());
    }

    @Test
    void cannotSelectHeroForAnotherPlayer() {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();

        lobbyRepository.save(new Lobby(
                "lobby1", "p1", Lobby.State.OPEN,
                List.of(
                        new Lobby.Member("p1", "Joueur1", Optional.empty()),
                        new Lobby.Member("p2", "Joueur2", Optional.empty())
                )));

        var useCase = new SelectHeroUseCase(lobbyRepository, heroRepository);

        assertThrows(
                LobbyException.Forbidden.class,
                () -> useCase.execute("lobby1", "p1", "p2",
                        java.util.UUID.randomUUID().toString()));
    }

    @Test
    void cannotSelectNonexistentHero() {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();

        lobbyRepository.save(new Lobby(
                "lobby1", "p1", Lobby.State.OPEN,
                List.of(new Lobby.Member("p1", "Joueur1", Optional.empty()))));

        var useCase = new SelectHeroUseCase(lobbyRepository, heroRepository);

        assertThrows(
                IllegalArgumentException.class,
                () -> useCase.execute("lobby1", "p1", "p1",
                        java.util.UUID.randomUUID().toString()));
    }

    @Test
    void playerMustBelongToLobby() {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();

        var hero = new HeroFactory(heroRepository).create(
                new HeroName("Arthur"),
                Species.values()[0],
                HeroClass.values()[0],
                new Characteristics(12, 12, 12, 12, 12, 12));
        heroRepository.save(hero);

        lobbyRepository.save(new Lobby(
                "lobby1", "p1", Lobby.State.OPEN,
                List.of(new Lobby.Member("p1", "Joueur1", Optional.empty()))));

        var useCase = new SelectHeroUseCase(lobbyRepository, heroRepository);

        assertThrows(
                LobbyException.PlayerNotInLobby.class,
                () -> useCase.execute(
                        "lobby1", "p2", "p2", hero.id().toString()));
    }

    @Test
    void cannotSelectHeroAfterGameStarted() {
        var lobbyRepository = new InMemoryLobbyRepository();
        var heroRepository = new InMemoryHeroRepository();

        var hero = new HeroFactory(heroRepository).create(
                new HeroName("Arthur"),
                Species.values()[0],
                HeroClass.values()[0],
                new Characteristics(12, 12, 12, 12, 12, 12));
        heroRepository.save(hero);

        lobbyRepository.save(new Lobby(
                "lobby1", "p1", Lobby.State.IN_PROGRESS,
                List.of(new Lobby.Member("p1", "Joueur1", Optional.empty()))));

        var useCase = new SelectHeroUseCase(lobbyRepository, heroRepository);

        assertThrows(
                LobbyException.GameAlreadyStarted.class,
                () -> useCase.execute(
                        "lobby1", "p1", "p1", hero.id().toString()));
    }
}
