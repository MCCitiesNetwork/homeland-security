package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.OfficerTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.AimIndependentTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.PepperSprayTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ItemToolImp;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicBoolean;

public class PepperSprayToolImp extends ItemToolImp<PepperSprayToolConfig, PlayerInteractEvent>
        implements PepperSprayTool, AimIndependentTool, OfficerTool {

    /** Below one second a potion effect is over before the player registers it. */
    private static final int MINIMUM_PERCEPTIBLE_TICKS = 20;

    /** Keeps the too-short-effect complaint to once per reload; tools are rebuilt on reload. */
    private final @NotNull AtomicBoolean warnedAboutShortEffect = new AtomicBoolean();

    public PepperSprayToolImp(
            @NotNull ToolHost plugin
    ) {
        super(
                plugin.pepperSprayToolConfig(),
                plugin.pepperSprayToolConfig().itemStack(),
                PlayerInteractEvent.class,
                plugin
        );
    }


    @Override
    public long effectDurationMillis() {
        return (long) config.effectDurationMillis();
    }

    @Override
    public void activate(
            @NotNull Player parameter,
            @NotNull PlayerInteractEvent event
    ) {
        if (!answersTo(event)) {
            return;
        }
        activateAimIndependent(parameter);
    }

    /** A right click sprays, on an entity too; a left click or a pressure plate is no use of it. */
    @Override
    public boolean answersTo(@NotNull Event event) {
        return event instanceof PlayerInteractAtEntityEvent
                || (event instanceof PlayerInteractEvent interact
                        && (interact.getAction() == Action.RIGHT_CLICK_AIR || interact.getAction() == Action.RIGHT_CLICK_BLOCK));
    }

    /**
     * Sprays from the user's eyes along their view direction. The spray never depends on what is
     * being aimed at, so this is also the entry point used when the player right-clicks an entity
     * (which suppresses the regular interact event).
     */
    @Override
    public void activateAimIndependent(@NotNull Player parameter) {
        var toolRegistry = plugin.toolRegistry();

        OptionalLong remainingCooldown = toolRegistry.getRemainingCooldownTime(parameter.getUniqueId(), this);
        if (remainingCooldown.isPresent()) {
            plugin.toolNotificationService().notifyCooldown(parameter, this, remainingCooldown.getAsLong());
            return;
        }

        spray(parameter).ifPresent(hitEntity -> {
            if (hitEntity instanceof LivingEntity livingHit) {
                applyTo(livingHit);
            }
            if (hitEntity instanceof Player player) {
                toolRegistry.putEffect(player.getUniqueId(), this, (long) config.effectDurationMillis());
            }
        });

        toolRegistry.putCooldown(parameter.getUniqueId(), this, config.cooldownDurationMillis());
    }

    /**
     * Draws the spray from {@code player}'s eyes and traces it.
     *
     * @return the entity the spray reaches first, if any
     */
    private @NotNull Optional<Entity> spray(@NotNull Player player) {
        Location playerLocation = Positions.of(player);
        Location playerEyeLocation = player.getEyeLocation();
        World world = playerLocation.getWorld();
        Vector lookDirection = playerLocation.getDirection();

        Optional<Particle> particle = config.particle();
        for (int i = 0; particle.isPresent() && i < config.particleCount(); i++) {
            double randomX = lookDirection.getX() + (Math.random() - 0.5) * 0.2;
            double randomY = lookDirection.getY() + (Math.random() - 0.5) * 0.2;
            double randomZ = lookDirection.getZ() + (Math.random() - 0.5) * 0.2;
            world.spawnParticle(particle.orElseThrow(), playerEyeLocation, 0, randomX, randomY, randomZ, config.particleSpeed());
        }

        // The spray goes through somebody its user cannot see, rather than giving them away.
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        RayTraceResult result = world.rayTraceEntities(playerEyeLocation, lookDirection, config.sprayDistance(), 0.5,
                entity -> entity != player && !(entity instanceof Player other && !visibility.canSee(player, other)));
        return result == null ? Optional.empty() : Optional.ofNullable(result.getHitEntity());
    }

    /** Puts the spray's potion effects on {@code livingHit}, or warns when the file gives none that lasts. */
    private void applyTo(@NotNull LivingEntity livingHit) {
        int effectTicks = (int) Math.round(config.effectDurationMillis() / 50.0);
        List<PotionEffectType> effectTypes = config.potionEffectTypes();
        if (effectTicks <= 0 || effectTypes.isEmpty()) {
            StyledLog.warn(plugin.plugin().getLogger(), "Tools",
                    "PepperSpray applied no effect: effect-duration-millis=" + config.effectDurationMillis()
                            + " (" + effectTicks + " ticks), potionEffectTypes=" + effectTypes.size()
                            + ". Check pepperspray-config.yml.");
            return;
        }
        warnIfImperceptible(effectTicks);
        livingHit.addPotionEffects(effectTypes.stream()
                .map(type -> new PotionEffect(type, effectTicks, config.effectMultiplier()))
                .toList());
    }

    @Override
    public @NotNull String noPermissionKey() {
        return MessageKeys.TOOL_PEPPER_SPRAY_NO_PERMISSION_LINE;
    }

    @Override
    public long cooldownDurationMillis() {
        return config.cooldownDurationMillis();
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

        StyledLog.warn(plugin.plugin().getLogger(), "Tools",
                "PepperSpray effect-duration-millis=" + config.effectDurationMillis() + " lasts only "
                        + effectTicks + " ticks, which players will not notice. Potion effects tick every 50 ms, "
                        + "so use something like 5000 for five seconds.");
    }
}
