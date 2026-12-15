package rpg.player.domain;

import java.util.Optional;

public interface PlayerRepository {
    enum RegistrationResult { CREATED, PSEUDONYM_TAKEN, EMAIL_TAKEN }

    Optional<PlayerAccount> findByEmail(String email);

    Optional<PlayerAccount> findById(String id);

    RegistrationResult register(PlayerAccount account);
}
