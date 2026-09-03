package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class ToolRegistryImp implements ToolRegistry {

    private final HomelandSecurity plugin;

    private final Map<NamespacedKey, Tool<?>> byKey = new ConcurrentHashMap<>();
    private final Map<Class<? extends Tool<?>>, Set<Tool<?>>> byType = new ConcurrentHashMap<>();
    private final Map<Class<?>, Set<Tool<?>>> byEventClass = new ConcurrentHashMap<>();

    /**
     * Active effects per player, keyed by the tool's {@link NamespacedKey} → expiry epoch millis.
     * <p>
     * Keyed by the tool's key rather than its class so that (a) different tools can never collide
     * on a shared supertype, and (b) effects survive {@code reloadTools()}, which replaces tool
     * instances but keeps their keys. Class- or interface-based queries resolve the key back to
     * the currently registered instance and match by {@code isInstance}.
     */
    private final Map<UUID, Map<NamespacedKey, Long>> playerEffects = new ConcurrentHashMap<>();

    /**
     * Active cooldowns per player, keyed the same way as {@link #playerEffects}.
     */
    private final Map<UUID, Map<NamespacedKey, Long>> playerCooldowns = new ConcurrentHashMap<>();

    public ToolRegistryImp(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public <ToolType extends Tool<?>> @NonNull Collection<ToolType> getToolsOfType(@NotNull Class<ToolType> toolClass) {
        Objects.requireNonNull(toolClass, "toolClass cannot be null");
        Set<Tool<?>> tools = byType.get(toolClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();

        return tools.stream()
                .filter(toolClass::isInstance)
                .map(toolClass::cast)
                .toList();
    }

    @Override
    public @NotNull Collection<? extends Tool<?>> getAllTools() {
        return List.copyOf(byKey.values());
    }

    @Override
    public @NotNull Collection<? extends Tool<?>> getToolsByEventClass(@NotNull Class<?> eventClass) {
        Objects.requireNonNull(eventClass, "eventClass cannot be null");
        Set<Tool<?>> tools = byEventClass.get(eventClass);
        if (tools == null || tools.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableCollection(new ArrayList<>(tools));
    }

    @Override
    public @Nullable Tool<?> getToolByNamespacedKey(@NotNull NamespacedKey namespacedKey) {
        return byKey.get(namespacedKey);
    }

    @Override
    public void registerTool(@NotNull Tool<?> tool) {
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.getNamespaceKey();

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
        for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
            byType.computeIfAbsent(type, toolClass -> ConcurrentHashMap.newKeySet()).add(tool);
        }

        // Add to event class Index
        byEventClass.computeIfAbsent(tool.getEventClass(), clazz -> ConcurrentHashMap.newKeySet()).add(tool);
    }

    @Override
    public void unregisterTool(@NotNull Tool<?> tool) {
        Objects.requireNonNull(tool, "tool cannot be null");
        NamespacedKey key = tool.getNamespaceKey();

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

    @Override
    public void clearAllTools() {
        byKey.clear();
        byType.clear();
        byEventClass.clear();
        playerEffects.clear();
        playerCooldowns.clear();
    }

    private void removeFromIndexes(@NotNull Tool<?> tool) {
        // async to avoid class lookup overhead
        new BukkitRunnable(){
            @Override
            public void run() {
                // Remove from Type Index
                for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
                    Set<Tool<?>> set = byType.get(type);
                    if (set != null) {
                        set.remove(tool);
                        if (set.isEmpty()) {
                            byType.remove(type);
                        }
                    }
                }

                // Remove from Event Class Index
                Class<?> eventClass = tool.getEventClass();
                Set<Tool<?>> toolSet = byEventClass.get(eventClass);
                if (toolSet != null) {
                    toolSet.remove(tool);
                    if (toolSet.isEmpty()) {
                        byEventClass.remove(eventClass);
                    }
                }
            }
        }.runTaskAsynchronously(plugin);

    }

    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends Tool<?>>> findAllToolTypes(Class<?> clazz) {
        Set<Class<? extends Tool<?>>> types = new HashSet<>();

        while (clazz != null && Tool.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends Tool<?>>) clazz);

            for (Class<?> interfaces : clazz.getInterfaces()) {
                if (Tool.class.isAssignableFrom(interfaces)) {
                    types.add((Class<? extends Tool<?>>) interfaces);
                    types.addAll(findAllToolTypes(interfaces));
                }
            }

            clazz = clazz.getSuperclass();
        }

        return types;
    }

    // Effect Cache

    @Override
    public @NotNull CompletableFuture<Boolean> isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() ->
                !resolveActiveEffects(playerUUID, playerEffectToolClass).isEmpty());
    }

    @Override
    public @NotNull CompletableFuture<Collection<UUID>> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() -> playerEffects.keySet().stream()
                .filter(playerUUID -> !resolveActiveEffects(playerUUID, playerEffectToolClass).isEmpty())
                .toList());
    }

    @Override
    public @NotNull CompletableFuture<Optional<Long>> getRemainingEffectTime(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            return resolveActiveEffects(playerUUID, playerEffectToolClass).values().stream()
                    .map(expiry -> expiry - now)
                    .filter(remaining -> remaining > 0)
                    .max(Long::compareTo);
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool, long duration) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        // The caller's duration is authoritative; tools that want their configured duration pass it.
        long newExpiryTime = System.currentTimeMillis() + duration;
        return CompletableFuture.runAsync(() ->
                playerEffects.computeIfAbsent(playerUUID, ignored -> new ConcurrentHashMap<>())
                        .put(effectTool.getNamespaceKey(), newExpiryTime));
    }

    @Override
    public @NotNull CompletableFuture<Void> removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        return CompletableFuture.runAsync(() -> removeEffectByKey(playerUUID, effectTool.getNamespaceKey(), effectTool));
    }

    /**
     * Adds an effect to a player using the tool's class instead of an instance. The class is
     * resolved to the currently registered tool of that type; if none is registered the call is a
     * logged no-op.
     */
    @Override
    public @NotNull CompletableFuture<Void> putEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectToolClass, long durationMillis) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectToolClass, "effectToolClass cannot be null");

        long newExpiryTime = System.currentTimeMillis() + durationMillis;

        return CompletableFuture.runAsync(() -> {
            Tool<?> registered = findRegisteredTool(effectToolClass);
            if (registered == null) {
                StyledLog.warn(plugin.getComponentLogger(), Component.text()
                        .append(Component.text("[ToolRegistry] ", NamedTextColor.GOLD))
                        .append(Component.text("putEffect: no registered tool of type ", NamedTextColor.GRAY))
                        .append(Component.text(effectToolClass.getSimpleName(), NamedTextColor.YELLOW))
                        .append(Component.text(" - effect not applied.", NamedTextColor.GRAY))
                        .build());
                return;
            }
            playerEffects.computeIfAbsent(playerUUID, ignored -> new ConcurrentHashMap<>())
                    .put(registered.getNamespaceKey(), newExpiryTime);
        });
    }

    /**
     * Removes every effect on the player whose tool matches the given class or interface.
     */
    @Override
    public @NotNull CompletableFuture<Void> removeEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> effectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectToolClass, "effectToolClass cannot be null");

        return CompletableFuture.runAsync(() -> {
            for (NamespacedKey key : resolveActiveEffects(playerUUID, effectToolClass).keySet()) {
                removeEffectByKey(playerUUID, key, null);
            }
        });
    }

    /**
     * Removes one effect entry and notifies the tool so its physical side (follow tasks, potions)
     * stops with the registry state. The notification goes to the currently registered instance —
     * after a reload that is the live one — falling back to the caller-provided instance.
     */
    private void removeEffectByKey(@NotNull UUID playerUUID, @NotNull NamespacedKey key, @Nullable PlayerEffectTool<?> fallbackTool) {
        Map<NamespacedKey, Long> effects = playerEffects.get(playerUUID);
        if (effects == null || effects.remove(key) == null) {
            return;
        }
        if (effects.isEmpty()) {
            playerEffects.remove(playerUUID, effects);
        }

        Tool<?> registered = byKey.get(key);
        PlayerEffectTool<?> target = registered instanceof PlayerEffectTool<?> effectTool ? effectTool : fallbackTool;
        if (target != null) {
            target.onEffectRemoved(playerUUID);
        }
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

        for (Map.Entry<NamespacedKey, Long> entry : effects.entrySet()) {
            Tool<?> tool = byKey.get(entry.getKey());
            boolean stale = tool == null || entry.getValue() == null || entry.getValue() <= now;
            if (stale) {
                effects.remove(entry.getKey(), entry.getValue());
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

    private @Nullable Tool<?> findRegisteredTool(@NotNull Class<? extends Tool<?>> toolClass) {
        Set<Tool<?>> candidates = byType.get(toolClass);
        if (candidates == null) {
            return null;
        }
        return candidates.stream().filter(toolClass::isInstance).findFirst().orElse(null);
    }

    // Cooldown Cache

    @Override
    public @NotNull CompletableFuture<Boolean> isPlayerUnderCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return getRemainingCooldownTime(playerUUID, tool).thenApply(Optional::isPresent);
    }

    @Override
    public @NotNull CompletableFuture<Optional<Long>> getRemainingCooldownTime(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            Map<NamespacedKey, Long> cooldowns = playerCooldowns.get(playerUUID);
            if (cooldowns == null) {
                return Optional.empty();
            }

            Long expiryTime = cooldowns.get(tool.getNamespaceKey());
            if (expiryTime == null) {
                return Optional.empty();
            }

            long remaining = expiryTime - System.currentTimeMillis();
            if (remaining <= 0) {
                // Lazy eviction: an expired cooldown is gone the first time anything asks about it.
                cooldowns.remove(tool.getNamespaceKey(), expiryTime);
                if (cooldowns.isEmpty()) {
                    playerCooldowns.remove(playerUUID, cooldowns);
                }
                return Optional.empty();
            }
            return Optional.of(remaining);
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> putCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool, long durationMillis) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        long newExpiryTime = System.currentTimeMillis() + durationMillis;
        return CompletableFuture.runAsync(() ->
                playerCooldowns.computeIfAbsent(playerUUID, ignored -> new ConcurrentHashMap<>())
                        .put(tool.getNamespaceKey(), newExpiryTime));
    }

    @Override
    public @NotNull CompletableFuture<Void> removeCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return CompletableFuture.runAsync(() -> {
            Map<NamespacedKey, Long> cooldowns = playerCooldowns.get(playerUUID);
            if (cooldowns == null) {
                return;
            }
            cooldowns.remove(tool.getNamespaceKey());
            if (cooldowns.isEmpty()) {
                playerCooldowns.remove(playerUUID, cooldowns);
            }
        });
    }
}
