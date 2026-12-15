package rpg.lobby.application;

import java.util.Objects;
import java.util.UUID;
import rpg.hero.domain.HeroId;
import rpg.hero.domain.HeroRepository;
import rpg.lobby.domain.Lobby;
import rpg.lobby.domain.LobbyException;
import rpg.lobby.domain.LobbyRepository;

public final class SelectHeroUseCase {

    private final LobbyRepository lobbyRepository;
    private final HeroRepository heroRepository;

    public SelectHeroUseCase(
            LobbyRepository lobbyRepository,
            HeroRepository heroRepository) {
        this.lobbyRepository = Objects.requireNonNull(lobbyRepository);
        this.heroRepository = Objects.requireNonNull(heroRepository);
    }

    public Lobby execute(
            String lobbyId,
            String requesterId,
            String playerId,
            String heroId) {

        if (!Objects.equals(requesterId, playerId)) {
            throw new LobbyException.Forbidden();
        }

        Lobby lobby = lobbyRepository.findById(lobbyId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Lobby introuvable : " + lobbyId));

        HeroId id = new HeroId(UUID.fromString(heroId));

        var hero = heroRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Héros introuvable : " + heroId));

        if (hero.playerId() != null && !Objects.equals(hero.playerId(), requesterId)) {
            throw new LobbyException.Forbidden();
        }

        Lobby.SelectedHero selectedHero = new Lobby.SelectedHero(
                hero.id().toString(),
                hero.name().value());

        Lobby updatedLobby = lobby.selectHero(playerId, selectedHero);

        lobbyRepository.save(updatedLobby);

        return updatedLobby;
    }
}
