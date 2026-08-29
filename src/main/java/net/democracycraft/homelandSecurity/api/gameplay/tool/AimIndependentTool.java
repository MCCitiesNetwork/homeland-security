package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A tool whose use does not depend on what the player is aiming at.
 * <p>
 * Right-clicking an entity makes the client send an entity-interact packet instead of a block or
 * air interaction, so a tool bound to {@code PlayerInteractEvent} never activates while the player
 * faces a mob or another player. Area or projected tools (pepper spray) must still fire there, so
 * the activation listener dispatches them through {@link #activateAimIndependent(Player)} on
 * entity interactions as well.
 */
public interface AimIndependentTool {

    /**
     * Uses the tool without any interaction event: the tool resolves its own targets (ray trace,
     * area of effect) from the user's position and view direction.
     *
     * @param user the player using the tool
     */
    void activateAimIndependent(@NotNull Player user);
}
