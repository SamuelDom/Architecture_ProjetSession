package config;

import hero.infrastructure.HeroHttpServer;
import java.io.IOException;
import rpg.combat.RandomDiceRoller;
import rpg.game.application.GetGameDetailsUseCase;
import rpg.game.domain.GameRepository;
import rpg.game.infrastructure.InMemoryGameRepository;
import rpg.hero.application.AttackHeroUseCase;
import rpg.hero.application.ChangeHeroEquipmentUseCase;
import rpg.hero.application.CreateHeroUseCase;
import rpg.hero.application.GetHeroUseCase;
import rpg.hero.application.HeroOutputMapper;
import rpg.hero.application.ListHeroesUseCase;
import rpg.hero.domain.HeroFactory;
import rpg.hero.domain.HeroRepository;
import rpg.hero.infrastructure.InMemoryHeroRepository;
import rpg.lobby.application.CreateLobbyUseCase;
import rpg.lobby.application.GetLobbyDetailsUseCase;
import rpg.lobby.application.LeaveLobbyUseCase;
import rpg.lobby.application.ListAvailableLobbiesUseCase;
import rpg.lobby.application.SelectHeroUseCase;
import rpg.lobby.application.StartGameUseCase;
import rpg.lobby.domain.LobbyRepository;
import rpg.lobby.infrastructure.InMemoryLobbyRepository;
import rpg.player.application.GetPlayerProfileUseCase;
import rpg.player.application.PlayerSessions;
import rpg.player.application.RegisterPlayerUseCase;
import rpg.player.infrastructure.Argon2PasswordHasher;
import rpg.player.infrastructure.InMemoryPlayerRepository;

/** À remplacer plus tard par l'injection du framework. */
public class ApplicationContext {

    private final HeroRepository heroRepository = new InMemoryHeroRepository();
    private final HeroFactory heroFactory = new HeroFactory(heroRepository);
    private final HeroOutputMapper heroOutputMapper = new HeroOutputMapper();
    private final CreateHeroUseCase createHeroUseCase =
            new CreateHeroUseCase(heroFactory, heroRepository, heroOutputMapper);
    private final GetHeroUseCase getHeroUseCase =
            new GetHeroUseCase(heroRepository, heroOutputMapper);
    private final ListHeroesUseCase listHeroesUseCase =
            new ListHeroesUseCase(heroRepository, heroOutputMapper);

    private final InMemoryPlayerRepository players = new InMemoryPlayerRepository();
    private final Argon2PasswordHasher passwords = new Argon2PasswordHasher();
    private final RegisterPlayerUseCase registerPlayer =
            new RegisterPlayerUseCase(players, passwords);
    private final GetPlayerProfileUseCase getPlayerProfile = new GetPlayerProfileUseCase(players);
    private final PlayerSessions sessions = new PlayerSessions(players, passwords);

    private final LobbyRepository lobbyRepository = new InMemoryLobbyRepository();
    private final GameRepository gameRepository = new InMemoryGameRepository();
    private final AttackHeroUseCase attackHero =
            new AttackHeroUseCase(
                    heroRepository,
                    gameRepository,
                    new RandomDiceRoller());

    private final GetGameDetailsUseCase getGameDetails =
            new GetGameDetailsUseCase(gameRepository);

    private final CreateLobbyUseCase createLobby =
            new CreateLobbyUseCase(lobbyRepository, players);
    private final ListAvailableLobbiesUseCase listAvailableLobbies =
            new ListAvailableLobbiesUseCase(lobbyRepository);
    private final GetLobbyDetailsUseCase getLobbyDetails =
            new GetLobbyDetailsUseCase(lobbyRepository);
    private final LeaveLobbyUseCase leaveLobby =
            new LeaveLobbyUseCase(lobbyRepository);
    private final SelectHeroUseCase selectHero =
            new SelectHeroUseCase(lobbyRepository, heroRepository);
    private final StartGameUseCase startGame =
            new StartGameUseCase(lobbyRepository, heroRepository, gameRepository);

    public CreateHeroUseCase createHeroUseCase() {
        return createHeroUseCase;
    }

    public GetHeroUseCase getHeroUseCase() {
        return getHeroUseCase;
    }

    public ListHeroesUseCase listHeroesUseCase() {
        return listHeroesUseCase;
    }

    public CreateLobbyUseCase createLobbyUseCase() {
        return createLobby;
    }

    public ListAvailableLobbiesUseCase listAvailableLobbiesUseCase() {
        return listAvailableLobbies;
    }

    public GetLobbyDetailsUseCase getLobbyDetailsUseCase() {
        return getLobbyDetails;
    }

    public LeaveLobbyUseCase leaveLobbyUseCase() {
        return leaveLobby;
    }

    public SelectHeroUseCase selectHeroUseCase() {
        return selectHero;
    }

    public StartGameUseCase startGameUseCase() {
        return startGame;
    }

    public HeroRepository heroRepository() {
        return heroRepository;
    }

    public GameRepository gameRepository() {
        return gameRepository;
    }

    public AttackHeroUseCase attackHeroUseCase() {
        return attackHero;
    }

    public HeroHttpServer createHeroHttpServer(int port) throws IOException {
        return new HeroHttpServer(
                port,
                createHeroUseCase,
                getHeroUseCase,
                listHeroesUseCase,
                new ChangeHeroEquipmentUseCase(heroRepository, heroOutputMapper),
                registerPlayer,
                sessions,
                getPlayerProfile,
                createLobby,
                listAvailableLobbies,
                getLobbyDetails,
                leaveLobby,
                selectHero,
                startGame,
                getGameDetails,
                attackHero);
    }
}
