package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerCooldownTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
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
    private final Map<Class<? extends PlayerEffectTool<?>>, Map<UUID, Long>> playerEffectCache = new ConcurrentHashMap<>();
    private final Map<Class<? extends PlayerCooldownTool<?>>, Map<UUID, Long>> playerCooldownCache = new ConcurrentHashMap<>();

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
        playerEffectCache.clear();
        playerCooldownCache.clear();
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

    // ==================== Effect Cache ====================

    @Override
    public @NotNull CompletableFuture<Boolean> isPlayerUnderEffect(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
            if (effectMap == null || !effectMap.containsKey(playerUUID)) {
                return false;
            }
            Long expiryTime = effectMap.get(playerUUID);
            return expiryTime != null && System.currentTimeMillis() < expiryTime;
        });
    }

    @Override
    public @NotNull CompletableFuture<Collection<UUID>> getPlayersUnderEffect(@NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
            if (effectMap == null || effectMap.isEmpty()) {
                return Collections.emptyList();
            }
            long now = System.currentTimeMillis();
            return effectMap.entrySet().stream()
                    .filter(entry -> entry.getValue() != null && now < entry.getValue())
                    .map(Map.Entry::getKey)
                    .toList();
        });
    }

    @Override
    public @NotNull CompletableFuture<Optional<Long>> getRemainingEffectTime(@NotNull UUID playerUUID, @NotNull Class<? extends PlayerEffectTool<?>> playerEffectToolClass) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(playerEffectToolClass, "playerEffectToolClass cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectToolClass);
            if (effectMap == null) {
                return Optional.empty();
            }
            Long expiryTime = effectMap.get(playerUUID);
            if (expiryTime == null) {
                return Optional.empty();
            }
            long remaining = expiryTime - System.currentTimeMillis();
            return remaining > 0 ? Optional.of(remaining) : Optional.empty();
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> putEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool, long duration) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        long newExpiryTime = System.currentTimeMillis() + effectTool.getEffectDurationMillis();
        return CompletableFuture.runAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(effectTool.getClass())) {
                if (PlayerEffectTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerEffectTool<?>> playerEffectType = (Class<? extends PlayerEffectTool<?>>) type;
                    playerEffectCache.computeIfAbsent(playerEffectType, k -> new ConcurrentHashMap<>())
                            .put(playerUUID, newExpiryTime);
                }
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> removeEffect(@NotNull UUID playerUUID, @NotNull PlayerEffectTool<?> effectTool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(effectTool, "effectTool cannot be null");

        return CompletableFuture.runAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(effectTool.getClass())) {
                if (PlayerEffectTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerEffectTool<?>> playerEffectType = (Class<? extends PlayerEffectTool<?>>) type;
                    Map<UUID, Long> effectMap = playerEffectCache.get(playerEffectType);
                    if (effectMap != null) {
                        effectMap.remove(playerUUID);
                        if (effectMap.isEmpty()) {
                            playerEffectCache.remove(playerEffectType);
                        }
                    }
                }
            }
        });
    }

    // ==================== Cooldown Cache ====================

    @Override
    public @NotNull CompletableFuture<Boolean> isPlayerUnderCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
                if (PlayerCooldownTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerCooldownTool<?>> cooldownType = (Class<? extends PlayerCooldownTool<?>>) type;
                    Map<UUID, Long> cooldownMap = playerCooldownCache.get(cooldownType);
                    if (cooldownMap != null && cooldownMap.containsKey(playerUUID)) {
                        Long expiryTime = cooldownMap.get(playerUUID);
                        if (expiryTime != null && System.currentTimeMillis() < expiryTime) {
                            return true;
                        }
                    }
                }
            }
            return false;
        });
    }

    @Override
    public @NotNull CompletableFuture<Optional<Long>> getRemainingCooldownTime(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return CompletableFuture.supplyAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
                if (PlayerCooldownTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerCooldownTool<?>> cooldownType = (Class<? extends PlayerCooldownTool<?>>) type;
                    Map<UUID, Long> cooldownMap = playerCooldownCache.get(cooldownType);
                    if (cooldownMap != null) {
                        Long expiryTime = cooldownMap.get(playerUUID);
                        if (expiryTime != null) {
                            long remaining = expiryTime - System.currentTimeMillis();
                            if (remaining > 0) {
                                return Optional.of(remaining);
                            }
                        }
                    }
                }
            }
            return Optional.empty();
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> putCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool, long durationMillis) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        long newExpiryTime = System.currentTimeMillis() + durationMillis;
        return CompletableFuture.runAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
                if (PlayerCooldownTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerCooldownTool<?>> cooldownType = (Class<? extends PlayerCooldownTool<?>>) type;
                    playerCooldownCache.computeIfAbsent(cooldownType, k -> new ConcurrentHashMap<>())
                            .put(playerUUID, newExpiryTime);
                }
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> removeCooldown(@NotNull UUID playerUUID, @NotNull PlayerCooldownTool<?> tool) {
        Objects.requireNonNull(playerUUID, "playerUUID cannot be null");
        Objects.requireNonNull(tool, "tool cannot be null");

        return CompletableFuture.runAsync(() -> {
            for (Class<? extends Tool<?>> type : findAllToolTypes(tool.getClass())) {
                if (PlayerCooldownTool.class.isAssignableFrom(type)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends PlayerCooldownTool<?>> cooldownType = (Class<? extends PlayerCooldownTool<?>>) type;
                    Map<UUID, Long> cooldownMap = playerCooldownCache.get(cooldownType);
                    if (cooldownMap != null) {
                        cooldownMap.remove(playerUUID);
                        if (cooldownMap.isEmpty()) {
                            playerCooldownCache.remove(cooldownType);
                        }
                    }
                }
            }
        });
    }
}
