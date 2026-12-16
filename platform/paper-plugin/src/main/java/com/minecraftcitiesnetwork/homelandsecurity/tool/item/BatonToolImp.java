package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.OfficerTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerToolAffectedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerToolEffectRemovedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.BatonTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ItemToolImp;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BatonToolImp extends ItemToolImp<BatonToolConfig, EntityDamageByEntityEvent> implements BatonTool, OfficerTool {

    /**
     * Stack state by hit player. Static: tool instances are disposable (rebuilt on every reload),
     * but the pending expiry task and stack count must stay visible to whichever instance handles
     * the next hit or removal.
     */
    private static final @NotNull Map<UUID, BatonStackState> stackStates = new ConcurrentHashMap<>();

    public BatonToolImp(@NotNull ToolHost plugin) {
        super(
                plugin.batonToolConfig(),
                plugin.batonToolConfig().itemStack(),
                EntityDamageByEntityEvent.class,
                plugin
        );
    }

    @Override
    public long effectDurationMillis() {
        return (long) config.effectDurationMillis();
    }

    /**
     * Clears the stacks and potion effects when the registry removes the effect, keeping the
     * physical side in step with the registry state. The registry calls it on the main thread, so
     * it clears them at once, as the handcuffs do; no registry calls happen here, so there is no
     * removal loop.
     */
    @Override
    public void onEffectRemoved(@NotNull UUID playerUniqueIdentifier) {
        BatonStackState state = stackStates.remove(playerUniqueIdentifier);
        if (state == null) {
            return;
        }
        if (state.expiryTask != null) {
            state.expiryTask.cancel();
        }

        Player target = Bukkit.getPlayer(playerUniqueIdentifier);
        if (target != null) {
            config.effectTypes().forEach(target::removePotionEffect);
        }
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull EntityDamageByEntityEvent event) {
        if (!answersTo(event) || event.isCancelled() || !(event.getEntity() instanceof Player targetPlayer)) {
            return;
        }

        applyBatonHit(actorPlayer, targetPlayer);
    }

    /** A hit on a player that does harm is a use of the baton; a swing at a mob is not. */
    @Override
    public boolean answersTo(@NotNull Event event) {
        return event instanceof EntityDamageByEntityEvent hit
                && hit.getEntity() instanceof Player
                && hit.getFinalDamage() > 0.0D;
    }

    private void applyBatonHit(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        UUID targetId = targetPlayer.getUniqueId();
        long durationMillis = effectDurationMillis();
        int effectTicks = Math.max(1, (int) Math.round(durationMillis / 50.0D));
        int stackLimit = config.maxStackLimit();

        BatonStackState state = stackStates.computeIfAbsent(targetId, _ -> new BatonStackState());

        if (state.expiryTask != null) {
            state.expiryTask.cancel();
        }

        state.stacks = Math.min(stackLimit, state.stacks + 1);
        state.revision++;
        long revision = state.revision;

        int amplifier = Math.max(0, state.stacks - 1);
        List<PotionEffectType> effectTypes = config.effectTypes();
        for (var effectType : effectTypes) {
            targetPlayer.removePotionEffect(effectType);
            targetPlayer.addPotionEffect(new PotionEffect(effectType, effectTicks, amplifier, true, false, true));
        }

        plugin.toolRegistry().putEffect(targetId, this, durationMillis);
        new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, durationMillis).callEvent();

        state.expiryTask = new BatonExpiryTask(targetPlayer, effectTypes, revision);
        state.expiryTask.runTaskLater(plugin.plugin(), effectTicks);
    }

    private final class BatonExpiryTask extends BukkitRunnable {

        private final @NotNull Player targetPlayer;
        private final @NotNull List<PotionEffectType> effectTypes;
        private final long revision;

        private BatonExpiryTask(@NotNull Player targetPlayer, @NotNull List<PotionEffectType> effectTypes, long revision) {
            this.targetPlayer = targetPlayer;
            this.effectTypes = effectTypes;
            this.revision = revision;
        }

        @Override
        public void run() {
            UUID targetId = targetPlayer.getUniqueId();
            BatonStackState state = stackStates.get(targetId);
            if (state == null || state.revision != revision) {
                return;
            }

            state.stacks = 0;
            state.expiryTask = null;
            stackStates.remove(targetId);

            if (targetPlayer.isOnline()) {
                for (var effectType : effectTypes) {
                    targetPlayer.removePotionEffect(effectType);
                }
            }

            plugin.toolRegistry().removeEffect(targetId, BatonToolImp.this);
            new PlayerToolEffectRemovedEvent(
                    targetPlayer,
                    BatonToolImp.this,
                    PlayerToolEffectRemovedEvent.RemovalReason.EXPIRED
            ).callEvent();
        }
    }

    private static final class BatonStackState {
        private int stacks = 0;
        private long revision = 0L;
        private @Nullable BukkitRunnable expiryTask = null;
    }

    @Override
    public @NotNull String noPermissionKey() {
        return MessageKeys.TOOL_BATON_NO_PERMISSION;
    }
}
