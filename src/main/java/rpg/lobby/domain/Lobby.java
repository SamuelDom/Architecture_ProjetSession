package rpg.lobby.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Lobby {

    public static final int MAX_PLAYERS = 4;

    public enum State {
        OPEN,
        CLOSED,
        IN_PROGRESS
    }

    public record SelectedHero(String id, String name) {
        public SelectedHero {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
        }
    }

    public record Member(
            String playerId,
            String pseudonym,
            Optional<SelectedHero> selectedHero) {

        public Member {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(pseudonym, "pseudonym");
            Objects.requireNonNull(selectedHero, "selectedHero");
        }
    }

    private final String id;
    private final String hostId;
    private final State state;
    private final List<Member> members;

    public Lobby(String id, String hostId, State state, List<Member> members) {
        this.id = Objects.requireNonNull(id, "id");
        this.hostId = Objects.requireNonNull(hostId, "hostId");
        this.state = Objects.requireNonNull(state, "state");
        this.members = List.copyOf(Objects.requireNonNull(members, "members"));

        if (this.members.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "Un lobby ne peut pas dépasser 4 joueurs.");
        }
    }

    public String id() {
        return id;
    }

    public String hostId() {
        return hostId;
    }

    public State state() {
        return state;
    }

    public List<Member> members() {
        return members;
    }

    public int playerCount() {
        return members.size();
    }

    public int availableSeats() {
        return MAX_PLAYERS - members.size();
    }

    public boolean isAvailable() {
        return state == State.OPEN && playerCount() < MAX_PLAYERS;
    }

    public boolean isStarted() {
        return state == State.IN_PROGRESS;
    }

    public boolean hasMember(String playerId) {
        return members.stream().anyMatch(member -> member.playerId().equals(playerId));
    }

    /** Rejoindre le lobby. Retourne un nouveau Lobby. */
    public Lobby join(String playerId, String pseudonym) {
        if (state != State.OPEN) {
            throw new LobbyException.GameAlreadyStarted();
        }
        if (playerId == null || playerId.isBlank()) {
            throw new IllegalArgumentException("L'identifiant du joueur est requis.");
        }
        if (pseudonym == null || pseudonym.isBlank()) {
            throw new IllegalArgumentException("Le pseudonyme du joueur est requis.");
        }
        if (hasMember(playerId)) {
            throw new LobbyException.AlreadyInLobby(playerId);
        }
        if (members.size() >= MAX_PLAYERS) {
            throw new IllegalStateException("Le lobby est complet.");
        }

        List<Member> updatedMembers = new ArrayList<>(members);
        updatedMembers.add(new Member(playerId, pseudonym, Optional.empty()));
        return new Lobby(id, hostId, state, updatedMembers);
    }

    /** L5 — Sélectionner un héros. Retourne un nouveau Lobby. */
    public Lobby selectHero(String playerId, SelectedHero hero) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(hero, "hero");

        if (state != State.OPEN) {
            throw new LobbyException.GameAlreadyStarted();
        }

        if (!hasMember(playerId)) {
            throw new LobbyException.PlayerNotInLobby(playerId);
        }

        if (members.stream()
                .filter(member -> !member.playerId().equals(playerId))
                .map(Member::selectedHero)
                .flatMap(Optional::stream)
                .anyMatch(selectedHero -> selectedHero.id().equals(hero.id()))) {
            throw new LobbyException.HeroAlreadySelected(hero.id());
        }

        List<Member> updatedMembers = members.stream()
                .map(member -> member.playerId().equals(playerId)
                        ? new Member(
                                member.playerId(),
                                member.pseudonym(),
                                Optional.of(hero))
                        : member)
                .toList();

        return new Lobby(id, hostId, state, updatedMembers);
    }

    /** L4 — Quitter un lobby. Retourne un nouveau Lobby. */
    public Lobby leave(String requesterId, String playerId) {
        if (state != State.OPEN) {
            throw new LobbyException.GameAlreadyStarted();
        }

        if (!Objects.equals(requesterId, playerId)) {
            throw new LobbyException.Forbidden();
        }

        if (!hasMember(playerId)) {
            throw new LobbyException.PlayerNotInLobby(playerId);
        }

        List<Member> remainingMembers = members.stream()
                .filter(member -> !member.playerId().equals(playerId))
                .toList();

        String newHostId = hostId;
        if (hostId.equals(playerId) && !remainingMembers.isEmpty()) {
            newHostId = remainingMembers.get(0).playerId();
        }

        return new Lobby(id, newHostId, state, remainingMembers);
    }

    /** L6 — Vérifie que l'hôte peut lancer et retourne les identifiants des héros choisis. */
    public List<String> readyHeroIds(String requesterId) {
        if (state != State.OPEN) {
            throw new LobbyException.GameAlreadyStarted();
        }
        if (!hostId.equals(requesterId)) {
            throw new LobbyException.NotHost();
        }
        if (members.size() < 2) {
            throw new LobbyException.NotEnoughPlayers();
        }

        if (members.size() > MAX_PLAYERS
                || members.stream().anyMatch(member -> member.selectedHero().isEmpty())) {
            throw new LobbyException.PlayersNotReady();
        }
        if (members.stream()
                .map(member -> member.selectedHero().orElseThrow().id())
                .distinct()
                .count() != members.size()) {
            throw new LobbyException.PlayersNotReady();
        }
        return members.stream()
                .map(member -> member.selectedHero().orElseThrow().id())
                .toList();
    }

    /** L6 — Marque le lobby comme en cours de partie. Retourne un nouveau Lobby. */
    public Lobby markStarted(String requesterId) {
        readyHeroIds(requesterId);
        return new Lobby(id, hostId, State.IN_PROGRESS, members);
    }
}
