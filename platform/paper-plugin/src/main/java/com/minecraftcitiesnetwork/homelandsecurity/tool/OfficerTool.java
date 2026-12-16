package com.minecraftcitiesnetwork.homelandsecurity.tool;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

/**
 * A tool of police equipment. {@link ToolActivationListener} asks for the officer node before any tool
 * activates, so a new tool cannot forget it. Somebody without the node is refused with
 * {@link #noPermissionKey()}, unless {@link #mayUseWithoutNode} lets them.
 * <p>
 * The listener is the one place the node is asked. The tools themselves do not ask it, so any other
 * caller of {@code Tool.activate} or {@code AimIndependentTool.activateAimIndependent}, which are
 * published api, must ask {@code ToolRefusals.refusedAsNonOfficer} first.
 */
public interface OfficerTool {

    /**
     * Whether this event is a use of the tool at all, such as a right click for the taser. A refusal
     * is told only for one, so a player who mines a block or hits a zombie with the item in hand is
     * not told about a tool they never used. The tool's own {@code activate} asks the same.
     */
    default boolean answersTo(@NotNull Event event) {
        return true;
    }

    /** The message line a player without the node is told. */
    @NotNull String noPermissionKey();

    /**
     * Whether this player may use the tool on this click without the node, such as the officer
     * holding a prisoner letting them go after losing it.
     */
    default boolean mayUseWithoutNode(@NotNull Player actor, @NotNull Event event) {
        return false;
    }
}
