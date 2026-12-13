package rpg.player.application;

/**
 * Donnees publiques renvoyees pour le profil J3.
 * Le mot de passe et son hachage sont exclus.
 *
 * @author Karlens
 */
public record PlayerProfileOutput(String id, String pseudonym, String email) {
}
