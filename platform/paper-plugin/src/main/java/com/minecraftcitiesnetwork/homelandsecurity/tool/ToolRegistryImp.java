package com.minecraftcitiesnetwork.homelandsecurity.tool;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerCooldownTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerEffectTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Every call runs on the thread that makes it, the main thread, and answers at once: the maps are in
 * memory, so nothing waits and nothing leaves the main thread. A failure is thrown to the caller. The
 * maps are plain, so a call from any other thread throws {@link IllegalStateException} before it reads
 * or changes anything, as {@link ToolRegistry} says.
 */
public class ToolRegistryImp implements ToolRegistry {

    private final @NotNull Logger logger;
    private final @NotNull BooleanSupplier onMainThread;

    private final @NotNull Map<NamespacedKey, Tool<?>> byKey = new HashMap<>();
    private final @NotNull Map<Class<? extends Tool<?>>, Set<Tool<?>>> byType = new HashMap<>();
    private final @NotNull Map<Class<?>, Set<Tool<?>>> byEventClass = new HashMap<>();

    /**
     * Active effects per player, keyed by the tool's {@link NamespacedKey} → expiry epoch millis.
     * <p>
     * Keyed by the tool's key rather than its class so that (a) different tools can never collide
     * on a shared supertype, and (b) effects survive {@code reloadTools()}, which replaces tool
     * instances but keeps their keys. Class- or interface-based queries resolve the key back to
     * the currently registered instance and match by {@code isInstance}.
     */
    private final @NotNull Map<UUID, Map<NamespacedKey, Long>> playerEffects = new HashMap<>();

    /**
     * Active cooldowns per player, keyed the same way as {@link #playerEffects}.
     */
    private final @NotNull Map<UUID, Map<NamespacedKey, Long>> playerCooldowns = new HashMap<>();

    /**
     * @param logger where a tool's failures are logged
     * @param onMainThread whether the calling thread is the server's main thread
     */
    public ToolRegistryImp(@NotNull Logger logger, @NotNull BooleanSupplier onMainThread) {
        this.logger = logger;
        this.onMainThread = onMainThread;
    }

    /** Refuses a call off the main thread, before it reads or changes a map. */
    private void requireMainThread() {
        if (!onMainThread.getAsBoolean()) {
            throw new IllegalStateException("The tool registry is used on the server's main thread only.");
        }
    }

    @Override
    public <ToolType extends Tool<?>> @NotNull Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass) {
        requireMainThread();
        Objects.requireNonNull(toolClass, "toolClass cannot be null");
        Set<Tool<?>> tools = byType.get(toolClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();

        return tools.stream()
                .filter(toolClass::isInstance)
                .map(toolClass::cast)
                .toList();
    }

    @Override
    public @NotNull Collection<? extends Tool<?>> allTools() {
        requireMainThread();
        return List.copyOf(byKey.values());
    }

    @Override
    public @NotNull Collection<? extends Tool<?>> getToolsByEventClass(@NotNull Class<?> eventClass) {
        requireMainThread();
        Objects.requireNonNull(eventClass, "eventClass cannot be null");
        Set<Tool<?>> tools = byEventClass.get(eventClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(tools));
    }

    @Override
    public @NotNull Optional<Tool<?>> getToolByNamespacedKey(@NotNull NamespacedKey namespacedKey) {
        requireMainThread();
        return Optional.ofNullable(byKey.get(namespacedKey));
    }

    @Override
    public void registerTool(@NotNull Tool<?> tool) {
        requireMainThread();
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.namespaceKey();

        Tool<?> previous = byKey.get(key);

        if (previous != null) {
            throw new IllegalStateException(
                    "Duplicate use of namespace and key: " + key + " in: "
                            + previous.getClass().getSimpleName() +
                            " & " + tool.getClass().getSimpleName() +
                            ". \n Edit their config files to fix the duplication");
        }else{
            byKey.put(key, tool);
        }

        // Add to Type Index
        for (Class<? extends Tool<?>> type : ClassHierarchy.<Tool<?>>within(Tool.class, tool.getClass())) {
            byType.computeIfAbsent(type, _ -> new HashSet<>()).add(tool);
        }

        // Add to event class Index
        byEventClass.computeIfAbsent(tool.eventClass(), _ -> new HashSet<>()).add(tool);
    }

    @Override
    public void unregisterTool(@NotNull Tool<?> tool) {
        requireMainThread();
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.namespaceKey();

        if (byKey.remove(key, tool)) {
            removeFromIndexes(tool);
        }
    }

    @Override
    public void unregisterAllTools() {
        requireMainThread();
        byKey.clear();
        byType.clear();
        byEventClass.clear();
    }

    @Override
    public void clearAllTools() {
        requireMainThread();
        byKey.clear();
        byType.clear();
        byEventClass.clear();
        playerEffects.clear();
        playerCooldowns.clear();
    }

    private void removeFromIndexes(@NotNull Tool<?> tool) {
        for (Class<? extends Tool<?>> type : ClassHierarchy.<Tool<?>>within(Tool.class, tool.getClass())) {
            Set<Tool<?>> set = byType.get(type);
            if (set != null) {
                set.remove(tool);
                if (set.isEmpty()) {
                    byType.remove(type);
                }
            }
        }

        Set<Tool<?>> toolSet = byEventClass.get(tool.eventClass());
        if (toolSet != null) {
            toolSet.remove(tool);
            if (toolSet.isEmpty()) {
                byEventClass.remove(tool.eventClass());
            }
        }
    }

    // Effect Cache

    @Override
    public boolean isPlayerUnderEffect(@NotNull UUID playerUUID,
            @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return !resolveActiveEffects(playerUUID, playerEffectToolClass).isEmpty();
    }

    @Override
    public @NotNull Collection<UUID> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        requireMainThread();
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return List.copyOf(playerEffects.keySet()).stream()
                .filter(playerUUID -> !resolveActiveEffects(playerUUID, playerEffectToolClass).isEmpty())
                .toList();
    }

    @Override
    public @NotNull OptionalLong getRemainingEffectTime(@NotNull UUID playerUUID,
            @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        long now = System.currentTimeMillis();
        return resolveActiveEffects(playerUUID, playerEffectToolClass).values().stream()
                .mapToLong(expiry -> expiry - now)
                .filter(remaining -> remaining > 0)
                .max();
    }

    @Override
    public void putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool, long duration) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        // The caller's duration is authoritative; tools that want their configured duration pass it.
        long newExpiryTime = System.currentTimeMillis() + duration;
        playerEffects.computeIfAbsent(playerUUID, _ -> new HashMap<>())
                .put(effectTool.namespaceKey(), newExpiryTime);
    }

    @Override
    public void removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        removeEffectByKey(playerUUID, effectTool.namespaceKey(), effectTool);
    }

    /**
     * Adds an effect to a player using the tool's class instead of an instance. The class is
     * resolved to the currently registered tool of that type; if none is registered the call is a
     * logged no-op.
     */
    @Override
    public void putEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectToolClass,
            long durationMillis) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectToolClass, "effectToolClass cannot be null");

        long newExpiryTime = System.currentTimeMillis() + durationMillis;

        Optional<Tool<?>> registered = findRegisteredTool(effectToolClass);
        if (registered.isEmpty()) {
            StyledLog.warn(logger, "ToolRegistry",
                    "putEffect: no registered tool of type " + effectToolClass.getSimpleName() + " - effect not applied.");
            return;
        }
        playerEffects.computeIfAbsent(playerUUID, _ -> new HashMap<>())
                .put(registered.orElseThrow().namespaceKey(), newExpiryTime);
    }

    /**
     * Removes every effect on the player whose tool matches the given class or interface.
     */
    @Override
    public void removeEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectToolClass) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectToolClass, "effectToolClass cannot be null");

        for (NamespacedKey key : resolveActiveEffects(playerUUID, effectToolClass).keySet()) {
            removeEffectByKey(playerUUID, key);
        }
    }

    /**
     * Removes one effect entry and notifies the tool so its physical side (follow tasks, potions)
     * stops with the registry state. The notification goes to the currently registered instance —
     * after a reload that is the live one — falling back to the caller-provided instance.
     */
    private void removeEffectByKey(@NotNull UUID playerUUID, @NotNull NamespacedKey key, @NotNull PlayerEffectTool<?> fallbackTool) {
        if (!dropEffect(playerUUID, key)) {
            return;
        }

        Tool<?> registered = byKey.get(key);
        PlayerEffectTool<?> target = registered instanceof PlayerEffectTool<?> effectTool ? effectTool : fallbackTool;
        target.onEffectRemoved(playerUUID);
    }

    /** Removes one effect entry and notifies the registered tool only, since no instance was handed in. */
    private void removeEffectByKey(@NotNull UUID playerUUID, @NotNull NamespacedKey key) {
        if (!dropEffect(playerUUID, key)) {
            return;
        }

        if (byKey.get(key) instanceof PlayerEffectTool<?> effectTool) {
            effectTool.onEffectRemoved(playerUUID);
        }
    }

    /** Takes the effect entry off the player; false when there was none. */
    private boolean dropEffect(@NotNull UUID playerUUID, @NotNull NamespacedKey key) {
        Map<NamespacedKey, Long> effects = playerEffects.get(playerUUID);
        if (effects == null || effects.remove(key) == null) {
            return false;
        }
        if (effects.isEmpty()) {
            playerEffects.remove(playerUUID, effects);
        }
        return true;
    }

    /**
     * Resolves the player's live effect entries matching a class or interface: expired entries and
     * entries whose tool is no longer registered are evicted on the way.
     *
     * @return matching entries as {@code key -> expiry}, empty when none
     */
    private @NotNull Map<NamespacedKey, Long> resolveActiveEffects(@NotNull UUID playerUUID, @NotNull Class<?> toolClass) {
        Map<NamespacedKey, Long> effects = playerEffects.get(playerUUID);
        if (effects == null || effects.isEmpty()) {
            return Collections.emptyMap();
        }

        long now = System.currentTimeMillis();
        Map<NamespacedKey, Long> matches = new HashMap<>();

        for (Iterator<Map.Entry<NamespacedKey, Long>> each = effects.entrySet().iterator(); each.hasNext();) {
            Map.Entry<NamespacedKey, Long> entry = each.next();
            Tool<?> tool = byKey.get(entry.getKey());
            boolean stale = tool == null || entry.getValue() == null || entry.getValue() <= now;
            if (stale) {
                each.remove();
                continue;
            }
            if (toolClass.isInstance(tool)) {
                matches.put(entry.getKey(), entry.getValue());
            }
        }

        if (effects.isEmpty()) {
            playerEffects.remove(playerUUID, effects);
        }
        return matches;
    }

    private @NotNull Optional<Tool<?>> findRegisteredTool(@NotNull Class<? extends Tool<?>> toolClass) {
        Set<Tool<?>> candidates = byType.get(toolClass);
        if (candidates == null) {
            return Optional.empty();
        }
        return candidates.stream().filter(toolClass::isInstance).findFirst();
    }

    // Cooldown Cache

    @Override
    public boolean isPlayerUnderCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return getRemainingCooldownTime(playerUUID, tool).isPresent();
    }

    @Override
    public @NotNull OptionalLong getRemainingCooldownTime(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        Map<NamespacedKey, Long> cooldowns = playerCooldowns.get(playerUUID);
        if (cooldowns == null) {
            return OptionalLong.empty();
        }

        Long expiryTime = cooldowns.get(tool.namespaceKey());
        if (expiryTime == null) {
            return OptionalLong.empty();
        }

        long remaining = expiryTime - System.currentTimeMillis();
        if (remaining <= 0) {
            // Lazy eviction: an expired cooldown is gone the first time anything asks about it.
            cooldowns.remove(tool.namespaceKey(), expiryTime);
            if (cooldowns.isEmpty()) {
                playerCooldowns.remove(playerUUID, cooldowns);
            }
            return OptionalLong.empty();
        }
        return OptionalLong.of(remaining);
    }

    @Override
    public void putCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool, long durationMillis) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        long newExpiryTime = System.currentTimeMillis() + durationMillis;
        playerCooldowns.computeIfAbsent(playerUUID, _ -> new HashMap<>())
                .put(tool.namespaceKey(), newExpiryTime);
    }

    @Override
    public void removeCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        requireMainThread();
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        Map<NamespacedKey, Long> cooldowns = playerCooldowns.get(playerUUID);
        if (cooldowns == null) {
            return;
        }
        cooldowns.remove(tool.namespaceKey());
        if (cooldowns.isEmpty()) {
            playerCooldowns.remove(playerUUID, cooldowns);
        }
    }
}
