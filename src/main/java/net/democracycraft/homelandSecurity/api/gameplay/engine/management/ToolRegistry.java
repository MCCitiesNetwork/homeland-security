package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface ToolRegistry {

    <ToolType extends Tool<?>> @NotNull  Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass);

    @NotNull Collection<? extends Tool<?>> getAllTools();

    @NotNull Collection<? extends Tool<?>> getToolsByEventClass(@NotNull Class<?> eventClass);

    @Nullable Tool<?> getToolByNamespacedKey(@NotNull NamespacedKey namespacedKey);

    void registerTool(@NotNull Tool<?> tool);

    void unregisterTool(@NotNull Tool<?> tool);

    void unregisterAllTools();

    void clearAllTools();

    /**
     * Checks if a player is under an effect from a specific tool type.
     */
    @NotNull CompletableFuture<Boolean> isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Gets all players currently under an effect from a specific tool type.
     */
    @NotNull CompletableFuture<Collection<UUID>> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Gets the remaining effect time for a player under a specific tool type.
     * Returns Optional.empty() if the player is not under the effect.
     */
    @NotNull CompletableFuture<Optional<Long>> getRemainingEffectTime(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass);

    /**
     * Puts a player under an effect from a tool.
     */
    @NotNull CompletableFuture<Void> putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool, long durationMillis);

    /**
     * Removes a player's effect from a tool.
     */
    @NotNull CompletableFuture<Void> removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool);


    /**
     * Puts a player under an effect from a tool.
     */
    @NotNull CompletableFuture<Void> putEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectTool, long durationMillis);

    /**
     * Removes a player's effect from a tool.
     */
    @NotNull CompletableFuture<Void> removeEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectTool);

    /**
     * Checks if a player is under a cooldown for a specific tool.
     */
    @NotNull CompletableFuture<Boolean> isPlayerUnderCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

    /**
     * Gets the remaining cooldown time for a player with a specific tool.
     * Returns Optional.empty() if the player is not under cooldown.
     */
    @NotNull CompletableFuture<Optional<Long>> getRemainingCooldownTime(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

    /**
     * Puts a player under a cooldown for a tool.
     */
    @NotNull CompletableFuture<Void> putCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool, long durationMillis);

    /**
     * Removes a player's cooldown for a tool.
     */
    @NotNull CompletableFuture<Void> removeCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool);

}
