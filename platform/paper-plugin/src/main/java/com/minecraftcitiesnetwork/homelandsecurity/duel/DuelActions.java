package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Sending, accepting and declining a challenge. {@code /duel} and the duel screens both call these,
 * and each tells the player about a refusal in its own way.
 */
public final class DuelActions {

    /**
     * Why an action did not happen.
     *
     * @param reason     the refusal
     * @param playerName the player it names: the name as typed when they are not online
     */
    public record Refused(@NotNull DuelRefusal reason, @NotNull String playerName) {
    }

    private final @NotNull Visibility visibility;
    private final @NotNull Supplier<DuelManager> duels;
    private final @NotNull Predicate<UUID> inCombat;

    /**
     * @param inCombat     whether a player is in a fight with another person
     */
    public DuelActions(@NotNull Visibility visibility,
                       @NotNull Supplier<DuelManager> duels,
                       @NotNull Predicate<UUID> inCombat) {
        this.visibility = Objects.requireNonNull(visibility, "visibility");
        this.duels = Objects.requireNonNull(duels, "duels");
        this.inCombat = Objects.requireNonNull(inCombat, "inCombat");
    }

    /** Challenges the online player with this name. */
    public @NotNull Optional<Refused> challenge(@NotNull Player player, @NotNull String targetName) {
        Optional<Player> named = visibility.findExact(player, targetName);
        if (named.isEmpty()) {
            return offline(targetName);
        }
        Player target = named.get();
        Optional<DuelRefusal> refusal = DuelChecks.challenge(target.equals(player), standing(player), standing(target));
        if (refusal.isPresent()) {
            return refused(refusal.get(), player, target);
        }
        duels.get().challenge(player, target);
        return Optional.empty();
    }

    /** Accepts the challenge from the online player with this name, which starts the duel. */
    public @NotNull Optional<Refused> accept(@NotNull Player player, @NotNull String challengerName) {
        Optional<Player> named = visibility.findExact(player, challengerName);
        if (named.isEmpty()) {
            return offline(challengerName);
        }
        Player challenger = named.get();
        boolean hasChallenge = duels.get().hasChallenge(challenger.getUniqueId(), player.getUniqueId());
        Optional<DuelRefusal> refusal = DuelChecks.accept(hasChallenge, standing(player), standing(challenger));
        if (refusal.isPresent()) {
            return refused(refusal.get(), player, challenger);
        }
        duels.get().accept(player, challenger);
        return Optional.empty();
    }

    /** Declines the challenge from the online player with this name. */
    public @NotNull Optional<Refused> decline(@NotNull Player player, @NotNull String challengerName) {
        Optional<Player> named = visibility.findExact(player, challengerName);
        if (named.isEmpty()) {
            return offline(challengerName);
        }
        Player challenger = named.get();
        if (!duels.get().decline(player, challenger)) {
            return refused(DuelRefusal.NO_CHALLENGE, player, challenger);
        }
        return Optional.empty();
    }

    private @NotNull DuelChecks.Standing standing(@NotNull Player player) {
        UUID id = player.getUniqueId();
        return new DuelChecks.Standing(duels.get().duelOf(id).isPresent(), inCombat.test(id));
    }

    /** The refusal for a name no online player has, named as typed. */
    private static @NotNull Optional<Refused> offline(@NotNull String typedName) {
        return refused(DuelRefusal.OFFLINE, typedName);
    }

    private static @NotNull Optional<Refused> refused(@NotNull DuelRefusal reason, @NotNull String name) {
        return Optional.of(new Refused(reason, name));
    }

    private static @NotNull Optional<Refused> refused(@NotNull DuelRefusal reason,
                                                      @NotNull Player asking,
                                                      @NotNull Player other) {
        UUID named = reason.aboutOther() ? other.getUniqueId() : asking.getUniqueId();
        return refused(reason, PlayerNames.displayName(named));
    }
}
