package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

public interface ToolRegistry {

    <ToolType extends Tool> @NotNull  Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass);

    @NotNull Collection<? extends Tool> getAllTools();

    @NotNull Collection<? extends Tool> getToolsByEventClass(@NotNull Class<?> eventClass);

    void registerTool(@NotNull Tool tool);

    void unregisterTool(@NotNull Tool tool);

    void unregisterAllTools();

    boolean isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool> playerEffectToolClass);

    @NotNull Collection<UUID> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool> playerEffectToolClass);

    @Nullable Long getRemainingEffectTime(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool> playerEffectToolClass);

    void putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool effectTool, long durationMillis);

    void removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool effectTool);


}
