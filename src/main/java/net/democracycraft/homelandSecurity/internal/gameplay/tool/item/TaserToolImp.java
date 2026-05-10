package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolAffectedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.TaserTool;
import net.democracycraft.homelandSecurity.api.util.permission.CrimePermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.TaserToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class TaserToolImp extends ItemToolImp<TaserToolConfig, PlayerInteractAtEntityEvent> implements TaserTool {

    public TaserToolImp(@NotNull HomelandSecurity plugin) {
        super(plugin.getTaserToolConfig(), plugin.getTaserToolConfig().getItemStack(), PlayerInteractAtEntityEvent.class, plugin);
    }

    @Override
    @Contract(value = " -> new", pure = true)
    public @NotNull ItemTool<PlayerInteractAtEntityEvent> getCopy() {
        return new TaserToolImp(plugin);
    }

    @Override
    public long getEffectDurationMillis() {
        return (long) config.getEffectDurationMillis();
    }

    @Override
    public long getCooldownDurationMillis() {
        return config.getCooldownDurationMillis();
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player targetPlayer)) {
            return;
        }

        if (!CrimePermission.OFFICER.has(actorPlayer)) {
            actorPlayer.sendMessage(Component.text("You need officer permissions to use the taser.", NamedTextColor.RED));
            return;
        }

        var toolRegistry = plugin.getToolRegistry();

        toolRegistry.isPlayerUnderCooldown(actorPlayer.getUniqueId(), this).thenAccept(isOnCooldown ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (isOnCooldown) {
                        actorPlayer.sendMessage(Component.text("Taser is on cooldown!", NamedTextColor.RED));
                        return;
                    }

                    World world = targetPlayer.getWorld();
                    Location targetLocation = targetPlayer.getLocation().add(0.0D, 1.0D, 0.0D);

                    world.spawnParticle(
                            config.getParticle(),
                            targetLocation,
                            config.getParticleCount(),
                            0.35D,
                            0.5D,
                            0.35D,
                            config.getParticleSpeed()
                    );

                    int effectTicks = Math.max(1, (int) Math.round(getEffectDurationMillis() / 50.0D));
                    List<PotionEffect> effects = new ArrayList<>();
                    for (var effectType : config.getPotionEffectTypes()) {
                        effects.add(new PotionEffect(effectType, effectTicks, config.getEffectMultiplier(), true, false, true));
                    }
                    targetPlayer.addPotionEffects(effects);

                    toolRegistry.putEffect(targetPlayer.getUniqueId(), this, getEffectDurationMillis())
                            .thenRun(() -> Bukkit.getScheduler().runTask(plugin, () ->
                                    Bukkit.getPluginManager().callEvent(
                                            new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, getEffectDurationMillis())
                                    )
                            ));

                    toolRegistry.putCooldown(actorPlayer.getUniqueId(), this, getCooldownDurationMillis());
                })
        );
    }
}

