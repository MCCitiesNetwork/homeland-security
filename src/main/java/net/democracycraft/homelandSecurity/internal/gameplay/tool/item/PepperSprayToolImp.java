package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.api.gameplay.tool.AimIndependentTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.PepperSprayTool;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.PepperSprayToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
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
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class PepperSprayToolImp extends ItemToolImp<PepperSprayToolConfig, PlayerInteractEvent>
        implements PepperSprayTool, AimIndependentTool {

    /** Below one second a potion effect is over before the player registers it. */
    private static final int MINIMUM_PERCEPTIBLE_TICKS = 20;

    /** Keeps the too-short-effect complaint to once per reload; tools are rebuilt on reload. */
    private final AtomicBoolean warnedAboutShortEffect = new AtomicBoolean();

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
    public long getEffectDurationMillis() {
        return (long) config.getEffectDurationMillis();
    }

    @Override
    public void activate(
            @NotNull Player parameter,
            @NotNull PlayerInteractEvent event
    ) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR &&
                event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        activateAimIndependent(parameter);
    }

    /**
     * Sprays from the user's eyes along their view direction. The spray never depends on what is
     * being aimed at, so this is also the entry point used when the player right-clicks an entity
     * (which suppresses the regular interact event).
     */
    @Override
    public void activateAimIndependent(@NotNull Player parameter) {
        var toolRegistry = plugin.getToolRegistry();

        toolRegistry
                .getRemainingCooldownTime(parameter.getUniqueId(), this)
                .thenAccept(remainingCooldown -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if(remainingCooldown.isPresent()){
                    plugin.getToolNotificationService().notifyCooldown(parameter, this, remainingCooldown.get());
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

                    int effectTicks = (int) Math.round(config.getEffectDurationMillis() / 50.0);
                    List<PotionEffectType> effectTypes = config.getPotionEffectTypes();

                    if (effectTicks <= 0 || effectTypes.isEmpty()) {
                        StyledLog.warn(plugin.getComponentLogger(), "Tools",
                                "PepperSpray applied no effect: effect-duration-millis=" + config.getEffectDurationMillis()
                                        + " (" + effectTicks + " ticks), potionEffectTypes=" + effectTypes.size()
                                        + ". Check pepperspray-config.yml.");
                    } else {
                        warnIfImperceptible(effectTicks);
                        List<PotionEffect> potionEffects = new ArrayList<>(effectTypes.size());
                        for (PotionEffectType potionEffectType : effectTypes) {
                            potionEffects.add(new PotionEffect(potionEffectType, effectTicks, config.getEffectMultiplier()));
                        }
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

    /**
     * Warns once per reload when the configured effect is too short to be noticed.
     * <p>
     * Potion effects are quantised to 50 ms ticks, so a duration written in milliseconds is easy to
     * set an order of magnitude too low: the spray then fires, shows its particles and applies an
     * effect that is over before the screen finishes fading, which reads as a tool that does
     * nothing. Once per reload rather than per use, so a deliberate short effect does not spam.
     *
     * @param effectTicks the duration the effect will actually be applied for
     */
    private void warnIfImperceptible(int effectTicks) {
        if (effectTicks >= MINIMUM_PERCEPTIBLE_TICKS || !warnedAboutShortEffect.compareAndSet(false, true)) {
            return;
        }

        StyledLog.warn(plugin.getComponentLogger(), "Tools",
                "PepperSpray effect-duration-millis=" + config.getEffectDurationMillis() + " lasts only "
                        + effectTicks + " ticks, which players will not notice. Potion effects tick every 50 ms, "
                        + "so use something like 5000 for five seconds.");
    }
}
