package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Decides when a player is refused a tool, and tells them so once in a short while. A held click fires
 * its event many times, and a refusal sent for each would fill the chat.
 * <p>
 * Main thread only: {@link ToolActivationListener} is the one caller. {@link #forget} drops a player who
 * quit, so the map does not grow.
 */
public final class ToolRefusals {

    /**
     * How long after one refusal the same player is not told again, whichever tool or reason it was:
     * one window per player, not per tool. Two seconds, as {@code CuffedAttackListener} keeps a cuffed
     * player's refused hits, since a baton swung at stick speed is several hits a second.
     */
    public static final long WINDOW_MILLIS = 2_000L;

    private final @NotNull Map<UUID, Long> toldAt = new HashMap<>();
    private final @NotNull LongSupplier clock;

    /** Refusals timed by the system clock. */
    public ToolRefusals() {
        this(System::currentTimeMillis);
    }

    /**
     * @param clock the time in milliseconds, which a test sets
     */
    public ToolRefusals(@NotNull LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * @param playerUniqueIdentifier the player who was refused
     * @return whether to tell them now; true at most once in {@link #WINDOW_MILLIS}
     */
    boolean mayTell(@NotNull UUID playerUniqueIdentifier) {
        long now = clock.getAsLong();
        // Never told reads as told one window ago, so they are told now.
        if (now - toldAt.getOrDefault(playerUniqueIdentifier, now - WINDOW_MILLIS) < WINDOW_MILLIS) {
            return false;
        }
        toldAt.put(playerUniqueIdentifier, now);
        return true;
    }

    /**
     * Sends the player the message line {@code key} unless they were told a refusal in the last
     * {@link #WINDOW_MILLIS}.
     */
    public void tell(@NotNull Player player, @NotNull String key) {
        if (mayTell(player.getUniqueId())) {
            Messages.send(player, key);
        }
    }

    /**
     * Whether this player is refused the tool for lacking the officer node, which every
     * {@link OfficerTool} needs. They are told once in a while with the tool's own line, and only for
     * an event that is a use of the tool ({@link OfficerTool#answersTo}): one that is not is refused
     * without a word, since the tool would have ignored it.
     */
    public boolean refusedAsNonOfficer(@NotNull Player actor, @NotNull Tool<?> tool, @NotNull Event event) {
        if (!(tool instanceof OfficerTool officerTool)
                || HomelandSecurityPermission.OFFICER.has(actor)
                || officerTool.mayUseWithoutNode(actor, event)) {
            return false;
        }
        if (officerTool.answersTo(event)) {
            tell(actor, officerTool.noPermissionKey());
        }
        return true;
    }

    /**
     * @param playerUniqueIdentifier a player who left; the next refusal tells them at once
     */
    public void forget(@NotNull UUID playerUniqueIdentifier) {
        toldAt.remove(playerUniqueIdentifier);
    }
}
