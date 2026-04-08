package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.PepperSprayTool;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.PepperSprayToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class PepperSprayToolImp extends ItemToolImp<PepperSprayToolConfig, PlayerInteractEvent> implements PepperSprayTool {


    public PepperSprayToolImp(
            @NotNull HomelandSecurity plugin
    ) {
        super(
                plugin.getPepperSprayToolConfig(),
                plugin.getPepperSprayToolConfig().getItemStack(),
                PlayerInteractEvent.class,
                plugin
        );
    }

    @Override
    @Contract(value = " -> new", pure = true)
    public @NotNull ItemTool<PlayerInteractEvent> getCopy() {
        return new PepperSprayToolImp(
                plugin
        );
    }

    @Override
    public long getEffectDurationMillis() {
        return config.getCooldownDurationMillis();
    }

    @Override
    public void activate(
            @NotNull Player parameter,
            @NotNull PlayerInteractEvent event
    ) {
        var toolRegistry = plugin.getToolRegistry();

        toolRegistry
                .isPlayerUnderCooldown(parameter.getUniqueId(), this)
                .thenAccept(isOnCooldown -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if(isOnCooldown){
                    parameter.sendMessage(Component.text("Pepper Spray is on cooldown!", NamedTextColor.RED));
                    return;
                }

                if(event.getAction() != Action.RIGHT_CLICK_AIR &&
                        event.getAction() != Action.RIGHT_CLICK_BLOCK){
                    return;
                }

            Location playerLocation = parameter.getLocation();
            Location playerEyeLocation = parameter.getEyeLocation();
            World world = playerLocation.getWorld();
            Vector lookDirection = playerLocation.getDirection();

            double distance = config.getSprayDistance();

            for (int i = 0; i < config.getParticleCount(); i++) {

                double randomX = lookDirection.getX() + (Math.random() - 0.5) * 0.2;
                double randomY = lookDirection.getY() + (Math.random() - 0.5) * 0.2;
                double randomZ = lookDirection.getZ() + (Math.random() - 0.5) * 0.2;

                world.spawnParticle(
                        config.getParticle(),
                        playerEyeLocation,
                        0,
                        randomX,
                        randomY,
                        randomZ,
                        config.getParticleSpeed()
                );
            }

            RayTraceResult result = world.rayTraceEntities(
                    playerEyeLocation,
                    lookDirection,
                    distance,
                    0.5,
                    entity -> entity != parameter
            );

            if (result != null && result.getHitEntity() != null) {
                Entity hitEntity = result.getHitEntity();

                if (hitEntity instanceof LivingEntity livingHit) {

                    for (PotionEffectType potionEffectType : config.getPotionEffectTypes()) {
                        List<PotionEffect> potionEffects = new ArrayList<>();

                        potionEffects.add(
                                new PotionEffect(
                                        potionEffectType,
                                        (int) config.getEffectDurationMillis(),
                                        config.getEffectMultiplier()
                                )
                        );

                        livingHit.addPotionEffects(potionEffects);
                    }
                }
                if(hitEntity instanceof Player player){
                    toolRegistry
                            .putEffect(
                                    player.getUniqueId(),
                                    this,
                                    (long)config.getEffectDurationMillis()
                            );
                }
            }

            toolRegistry.putCooldown(
                    parameter.getUniqueId(),
                    this,
                    config.getCooldownDurationMillis()
            );
            });
        });
    }

    @Override
    public long getCooldownDurationMillis() {
        return config.getCooldownDurationMillis();
    }
}
