package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Says a fight is over when one of its players dies: to each survivor at once, and to the dead player
 * when they respawn. A death starts the dead player afresh with everybody, so their next blow on
 * somebody they were fighting is a first blow.
 */
public final class FightOverNotices {

    private final @NotNull Server server;

    /** Who each player who died was fighting, until they respawn or leave. */
    private final @NotNull Map<UUID, Set<UUID>> fighting = new ConcurrentHashMap<>();

    public FightOverNotices(@NotNull Server server) {
        this.server = server;
    }

    /**
     * Tells each survivor who is online now, and keeps who they were for the respawn.
     *
     * @param warned whether killing the deceased would be a crime for this survivor: the line warns that
     *               it is, which is not true in a world that makes no cases or of somebody who consented
     */
    public void died(@NotNull UUID deceased, @NotNull Set<UUID> survivors, @NotNull Predicate<UUID> warned) {
        if (survivors.isEmpty()) {
            fighting.remove(deceased);
            return;
        }
        fighting.put(deceased, new LinkedHashSet<>(survivors));
        String name = PlayerNames.displayName(deceased);
        survivors.stream()
                .map(server::getPlayer)
                .filter(Objects::nonNull)
                .filter(survivor -> warned.test(survivor.getUniqueId()))
                .forEach(survivor -> Messages.send(survivor, MessageKeys.FIGHT_OVER_AFTER_DEATH_LINE, Messages.value("player", name)));
    }

    /**
     * Whether a survivor is warned that killing the dead player before they attack would be a crime:
     * where it is one. Not in a place that makes no case, nor of somebody who consented. A duel between
     * the two is still standing as the death is told, and ends with it unless {@code end-on-death} is
     * off, so then the warning holds where killing them would be a crime once it is over.
     *
     * @param why             why killing the dead player would be no crime for the survivor, asked now
     * @param duelEndsOnDeath whether a duel ends when either duellist dies
     * @param onceTheDuelEnds why killing them would be no crime with the duel set aside, asked only for
     *                        a duel the death ends: the duel hides consent and the place
     */
    public static boolean warns(@NotNull Lawfulness why, boolean duelEndsOnDeath, @NotNull Supplier<Lawfulness> onceTheDuelEnds) {
        return switch (why) {
            case CRIME -> true;
            case DUEL -> duelEndsOnDeath && onceTheDuelEnds.get() == Lawfulness.CRIME;
            case CONSENT, PLACE, UNKNOWN -> false;
        };
    }

    /** Tells a player who died in a fight who they were fighting, once. */
    public void respawned(@NotNull Player player) {
        Set<UUID> was = fighting.remove(player.getUniqueId());
        if (was == null) {
            return;
        }
        String names = was.stream().map(PlayerNames::displayName).collect(Collectors.joining(", "));
        Messages.send(player, MessageKeys.FIGHT_OVER_ON_RESPAWN_LINE, Messages.value("players", names));
    }

    /** Forgets a player who left before they respawned. */
    public void left(@NotNull UUID player) {
        fighting.remove(player);
    }
}
