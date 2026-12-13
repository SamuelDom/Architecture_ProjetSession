package rpg.player.application;

import java.util.Optional;
import rpg.player.domain.PlayerRepository;

/**
 * Recherche les donnees publiques d'un joueur par son identifiant.
 *
 * @author Karlens
 */
public final class GetPlayerProfileUseCase {
    private final PlayerRepository players;

    public GetPlayerProfileUseCase(PlayerRepository players) {
        this.players = players;
    }

    public Optional<PlayerProfileOutput> execute(String playerId) {
        return players.findById(playerId)
                .map(player -> new PlayerProfileOutput(
                        player.id(),
                        player.pseudonym(),
                        player.email()));
    }
}
