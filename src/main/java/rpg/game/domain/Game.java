package rpg.game.domain;

import java.util.List;
import java.util.Objects;
import rpg.hero.domain.Hero;

public record Game(
        String id,
        String lobbyId,
        List<Hero> party,
        List<Participant> participants,
        State state,
        String winnerHeroId) {

    public enum State {
        IN_PROGRESS,
        FINISHED
    }

    public record Participant(String playerId, String heroId) {
        public Participant {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(heroId, "heroId");

            if (playerId.isBlank() || heroId.isBlank()) {
                throw new IllegalArgumentException(
                        "Les identifiants du participant sont requis.");
            }
        }
    }

    public Game {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(lobbyId, "lobbyId");
        party = List.copyOf(Objects.requireNonNull(party, "party"));
        participants = List.copyOf(
                Objects.requireNonNull(participants, "participants"));
        Objects.requireNonNull(state, "state");

        if (party.isEmpty() || party.size() > 4) {
            throw new IllegalArgumentException(
                    "Une partie doit compter de 1 à 4 héros.");
        }

        if (!participants.isEmpty()) {
            if (participants.size() != party.size()) {
                throw new IllegalArgumentException(
                        "Chaque héros doit être associé à un joueur.");
            }

            for (int i = 0; i < party.size(); i++) {
                if (!participants.get(i).heroId()
                        .equals(party.get(i).id().toString())) {
                    throw new IllegalArgumentException(
                            "Les participants ne correspondent pas aux héros.");
                }
            }

            if (participants.stream()
                    .map(Participant::playerId)
                    .distinct()
                    .count() != participants.size()) {
                throw new IllegalArgumentException(
                        "Un joueur ne peut pas participer deux fois.");
            }
        }

        if (state == State.IN_PROGRESS && winnerHeroId != null) {
            throw new IllegalArgumentException(
                    "Une partie en cours ne peut pas avoir de gagnant.");
        }

        if (state == State.FINISHED
                && (winnerHeroId == null
                    || party.stream().noneMatch(
                            hero -> hero.id().toString().equals(winnerHeroId)))) {
            throw new IllegalArgumentException(
                    "Le gagnant doit appartenir à la partie.");
        }
    }

    // Compatibilité avec les appels existants de P1.
    public Game(String id, String lobbyId, List<Hero> party) {
        this(id, lobbyId, party, List.of(), State.IN_PROGRESS, null);
    }

    public boolean hasPlayer(String playerId) {
        return participants.stream()
                .anyMatch(participant -> participant.playerId().equals(playerId));
    }

    public boolean isFinished() {
        return state == State.FINISHED;
    }

    public Game finish(String winningHeroId) {
        if (isFinished()) {
            throw new IllegalStateException("La partie est déjà terminée.");
        }

        return new Game(
                id, lobbyId, party, participants, State.FINISHED, winningHeroId);
    }
}
