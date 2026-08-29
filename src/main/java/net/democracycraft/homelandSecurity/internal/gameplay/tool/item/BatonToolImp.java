package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolAffectedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolEffectRemovedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.BatonTool;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.BatonToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BatonToolImp extends ItemToolImp<BatonToolConfig, EntityDamageByEntityEvent> implements BatonTool {

    /**
     * Stack state by hit player. Static: tool instances are disposable (rebuilt on every reload),
     * but the pending expiry task and stack count must stay visible to whichever instance handles
     * the next hit or removal.
     */
    private static final Map<UUID, BatonStackState> stackStates = new ConcurrentHashMap<>();

    public BatonToolImp(@NotNull HomelandSecurity plugin) {
        super(
                HomelandSecurityApi.getInstance().getBatonToolConfig(),
                HomelandSecurityApi.getInstance().getBatonToolConfig().getItemStack(),
                EntityDamageByEntityEvent.class,
                plugin
        );
    }

    @Override
    public long getEffectDurationMillis() {
        return (long) config.getEffectDurationMillis();
    }

    /**
     * Clears the stacks and potion effects when the registry removes the effect, keeping the
     * physical side in step with the registry state. Bukkit work hops to the main thread; no
     * registry calls happen here, so there is no removal loop.
     */
    @Override
    public void onEffectRemoved(@NotNull UUID playerUniqueIdentifier) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            BatonStackState state = stackStates.remove(playerUniqueIdentifier);
            if (state == null) {
                return;
            }
            if (state.expiryTask != null) {
                state.expiryTask.cancel();
            }

            Player target = Bukkit.getPlayer(playerUniqueIdentifier);
            if (target != null) {
                for (PotionEffectType effectType : config.getEffectTypes()) {
                    target.removePotionEffect(effectType);
                }
            }
        });
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player targetPlayer)) {
            return;
        }

        if (event.isCancelled() || event.getFinalDamage() <= 0.0D) {
            return;
        }

        applyBatonHit(actorPlayer, targetPlayer);
    }

    private void applyBatonHit(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        UUID targetId = targetPlayer.getUniqueId();
        long durationMillis = getEffectDurationMillis();
        int effectTicks = Math.max(1, (int) Math.round(durationMillis / 50.0D));
        int stackLimit = config.getMaxStackLimit();

        BatonStackState state = stackStates.computeIfAbsent(targetId, ignored -> new BatonStackState());

        if (state.expiryTask != null) {
            state.expiryTask.cancel();
        }

        state.stacks = Math.min(stackLimit, state.stacks + 1);
        state.revision++;
        long revision = state.revision;

        int amplifier = Math.max(0, state.stacks - 1);
        List<PotionEffectType> effectTypes = config.getEffectTypes();
        for (var effectType : effectTypes) {
            targetPlayer.removePotionEffect(effectType);
            targetPlayer.addPotionEffect(new PotionEffect(effectType, effectTicks, amplifier, true, false, true));
        }

        plugin.getToolRegistry().putEffect(targetId, this, durationMillis).thenRun(() ->
                Bukkit.getScheduler().runTask(plugin, () ->
                        Bukkit.getPluginManager().callEvent(new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, durationMillis))
                )
        );

        state.expiryTask = new BatonExpiryTask(targetPlayer, effectTypes, revision);
        state.expiryTask.runTaskLater(plugin, effectTicks);
    }

    private final class BatonExpiryTask extends BukkitRunnable {

        private final Player targetPlayer;
        private final List<PotionEffectType> effectTypes;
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

            plugin.getToolRegistry().removeEffect(targetId, BatonToolImp.this).thenRun(() ->
                    Bukkit.getScheduler().runTask(plugin, () ->
                            Bukkit.getPluginManager().callEvent(new PlayerToolEffectRemovedEvent(
                                    targetPlayer,
                                    BatonToolImp.this,
                                    PlayerToolEffectRemovedEvent.RemovalReason.EXPIRED,
                                    null
                            ))
                    )
            );
        }
    }

    private static final class BatonStackState {
        private int stacks = 0;
        private long revision = 0L;
        private BukkitRunnable expiryTask = null;
    }
}

