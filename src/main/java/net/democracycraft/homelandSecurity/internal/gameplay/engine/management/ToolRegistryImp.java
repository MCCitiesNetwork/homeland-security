package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ToolRegistryImp implements ToolRegistry {

    private final Map<NamespacedKey, Tool> byKey = new ConcurrentHashMap<>();
    private final Map<Class<? extends Tool>, Set<Tool>> byType = new ConcurrentHashMap<>();
    private final Map<Class<?>, Set<Tool>> byEventClass = new ConcurrentHashMap<>();
    private final Map<Class<? extends PlayerEffectTool>, Map<UUID, Long>> playerEffectCache = new ConcurrentHashMap<>();

    @Override
    public <ToolType extends Tool> @NonNull Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass) {
        Objects.requireNonNull(toolClass, "toolClass cannot be null");
        Set<Tool> tools = byType.get(toolClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();

        return tools.stream()
                .filter(toolClass::isInstance)
                .map(toolClass::cast)
                .toList();
    }

    @Override
    public @NonNull Collection<? extends Tool> getAllTools() {
        return List.copyOf(byKey.values());
    }

    @Override
    public @NonNull Collection<? extends Tool> getToolsByEventClass(@NotNull Class<?> eventClass) {
        Objects.requireNonNull(eventClass, "eventClass cannot be null");
        Set<Tool> tools = byEventClass.get(eventClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(tools));
    }

    @Override
    public void registerTool(@NotNull Tool tool) {
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.getKeyedDescribable().key();

        Tool previous = byKey.put(key, tool);
        if (previous != null) {
            removeFromIndexes(previous);
        }

        // Add to Type Index
        for (Class<? extends Tool> type : findAllToolTypes(tool.getClass())) {
            byType.computeIfAbsent(type, k -> ConcurrentHashMap.newKeySet()).add(tool);
        }

        // Add to event class Index
        byEventClass.computeIfAbsent(tool.getEventClass(), k -> ConcurrentHashMap.newKeySet()).add(tool);
    }

    @Override
    public void unregisterTool(@NotNull Tool tool) {
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.getKeyedDescribable().key();

        if (byKey.remove(key, tool)) {
            removeFromIndexes(tool);
        }
    }

    @Override
    public void unregisterAllTools() {
        byKey.clear();
        byType.clear();
        byEventClass.clear();
    }

    private void removeFromIndexes(@NotNull Tool tool) {
        // Remove from Type Index
        for (Class<? extends Tool> type : findAllToolTypes(tool.getClass())) {
            Set<Tool> set = byType.get(type);
            if (set != null) {
                set.remove(tool);
                if (set.isEmpty()) {
                    byType.remove(type);
                }
            }
        }

        // Remove from Event Class Index
        Class<?> eventClass = tool.getEventClass();
        Set<Tool> toolSet = byEventClass.get(eventClass);
        if (toolSet != null) {
            toolSet.remove(tool);
            if (toolSet.isEmpty()) {
                byEventClass.remove(eventClass);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends Tool>> findAllToolTypes(Class<?> clazz) {
        Set<Class<? extends Tool>> types = new HashSet<>();

        while (clazz != null && Tool.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends Tool>) clazz);

            for (Class<?> interfaces : clazz.getInterfaces()) {
                if (Tool.class.isAssignableFrom(interfaces)) {
                    types.add((Class<? extends Tool>) interfaces);
                    types.addAll(findAllToolTypes(interfaces));
                }
            }

            clazz = clazz.getSuperclass();
        }

        return types;
    }

    @Override
    public boolean isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
        return effectMap != null && effectMap.containsKey(playerUUID);
    }

    @Override
    public @NotNull Collection<UUID> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool> playerEffectToolClass) {
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
        if (effectMap == null || effectMap.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableSet(effectMap.keySet());
    }

    @Override
    public @Nullable Long getRemainingEffectTime(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
        if (effectMap == null) return null;
        return effectMap.get(playerUUID);
    }

    @Override
    public void putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool effectTool, long duration) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        long newExpiryTime = System.currentTimeMillis() + effectTool.getEffectDurationMillis();
        for (Class<? extends Tool> type : findAllToolTypes(effectTool.getClass())) {
            if (PlayerEffectTool.class.isAssignableFrom(type)) {
                @SuppressWarnings("unchecked")
                Class<? extends PlayerEffectTool> playerEffectType = (Class<? extends PlayerEffectTool>) type;
                playerEffectCache.computeIfAbsent(playerEffectType, playerEffectClass -> new ConcurrentHashMap<>())
                        .put(playerUUID, newExpiryTime);
            }
        }
    }

    @Override
    public void removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool effectTool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        for (Class<? extends Tool> type : findAllToolTypes(effectTool.getClass())) {
            if (PlayerEffectTool.class.isAssignableFrom(type)) {
                // Suppress unchecked cast warning
                @SuppressWarnings("unchecked")
                Class<? extends PlayerEffectTool> playerEffectType = (Class<? extends PlayerEffectTool>) type;
                Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectType);
                if (effectMap != null) {
                    effectMap.remove(playerUUID);
                    if (effectMap.isEmpty()) {
                        playerEffectCache.remove(playerEffectType);
                    }
                }
            }
        }
    }
}
