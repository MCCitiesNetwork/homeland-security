package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Tools, and the effects and cooldowns players are under. Main thread only: every call is answered
 * at once from memory, and a failure is thrown to the caller. A call from any other thread throws
 * {@link IllegalStateException}.
 */
public interface ToolRegistry {

    <ToolType extends Tool<?>> @NotNull  Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass);

    @NotNull Collection<? extends Tool<?>> allTools();

    @NotNull Collection<? extends Tool<?>> getToolsByEventClass(@NotNull Class<?> eventClass);

    @NotNull Optional<Tool<?>> getToolByNamespacedKey(@NotNull NamespacedKey namespacedKey);

    void registerTool(@NotNull Tool<?> tool);

    void unregisterTool(@NotNull Tool<?> tool);

    void unregisterAllTools();

    void clearAllTools();

    /**
     * Checks if a player is under an effect from a specific tool type.
     */
    boolean isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Gets all players currently under an effect from a specific tool type.
     */
    @NotNull Collection<UUID> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Gets the remaining effect time for a player under a specific tool type.
     * Returns an empty OptionalLong if the player is not under the effect.
     */
    @NotNull OptionalLong getRemainingEffectTime(@NotNull UUID playerUUID,
            @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Puts a player under an effect from a tool.
     */
    void putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool, long durationMillis);

    /**
     * Removes a player's effect from a tool.
     */
    void removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool);


    /**
     * Puts a player under an effect from a tool.
     */
    void putEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectTool, long durationMillis);

    /**
     * Removes a player's effect from a tool.
     */
    void removeEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectTool);

    /**
     * Checks if a player is under a cooldown for a specific tool.
     */
    boolean isPlayerUnderCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

    /**
     * Gets the remaining cooldown time for a player with a specific tool.
     * Returns an empty OptionalLong if the player is not under cooldown.
     */
    @NotNull OptionalLong getRemainingCooldownTime(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

    /**
     * Puts a player under a cooldown for a tool.
     */
    void putCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool, long durationMillis);

    /**
     * Removes a player's cooldown for a tool.
     */
    void removeCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

}
