package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.tool.OfficerTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerToolAffectedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.AimIndependentTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.TaserTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ItemToolImp;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

public class TaserToolImp extends ItemToolImp<TaserToolConfig, PlayerInteractEvent>
        implements TaserTool, AimIndependentTool, OfficerTool {

    /** Spacing between the sparks drawn along the prong wire, in blocks. */
    private static final double WIRE_PARTICLE_SPACING = 0.5D;

    /** Half-width of the ray trace, so prongs land on a player the officer is roughly aimed at. */
    private static final double TARGET_RAY_SIZE = 0.5D;

    public TaserToolImp(@NotNull ToolHost plugin) {
        super(plugin.taserToolConfig(), plugin.taserToolConfig().itemStack(), PlayerInteractEvent.class, plugin);
    }


    @Override
    public long effectDurationMillis() {
        return (long) config.effectDurationMillis();
    }

    @Override
    public long cooldownDurationMillis() {
        return config.cooldownDurationMillis();
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull PlayerInteractEvent event) {
        if (!answersTo(event)) {
            return;
        }
        activateAimIndependent(actorPlayer);
    }

    /** A right click fires the taser, on an entity too; a left click or a pressure plate is no use of it. */
    @Override
    public boolean answersTo(@NotNull Event event) {
        return event instanceof PlayerInteractAtEntityEvent
                || (event instanceof PlayerInteractEvent interact
                        && (interact.getAction() == Action.RIGHT_CLICK_AIR || interact.getAction() == Action.RIGHT_CLICK_BLOCK));
    }

    /**
     * Fires the prongs from the officer's eyes along their view direction. The taser resolves its own
     * target, so this is also the entry point used when the right-click landed on an entity (which
     * suppresses the regular interact event).
     */
    @Override
    public void activateAimIndependent(@NotNull Player actorPlayer) {
        OptionalLong remainingCooldown = plugin.toolRegistry().getRemainingCooldownTime(actorPlayer.getUniqueId(), this);
        if (remainingCooldown.isPresent()) {
            plugin.toolNotificationService().notifyCooldown(actorPlayer, this, remainingCooldown.getAsLong());
            return;
        }
        fire(actorPlayer);
    }

    /**
     * Traces the shot, draws the wire and applies the effect to whoever it lands on.
     * <p>
     * Blocks stop the prongs before entities are considered, so the shot cannot be taken through a
     * wall. The cooldown is spent whether or not the shot connects, so a miss costs the officer the
     * same reload as a hit.
     */
    private void fire(@NotNull Player actorPlayer) {
        Location eyeLocation = actorPlayer.getEyeLocation();
        World world = eyeLocation.getWorld();
        Vector direction = eyeLocation.getDirection();

        double range = clampToFirstBlock(world, eyeLocation, direction, config.sprayDistance());
        // A wire that stopped at somebody the officer cannot see would give them away.
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        RayTraceResult hit = world.rayTraceEntities(
                eyeLocation,
                direction,
                range,
                TARGET_RAY_SIZE,
                entity -> entity instanceof Player other && !other.equals(actorPlayer) && visibility.canSee(actorPlayer, other)
        );

        Player targetPlayer = hit != null && hit.getHitEntity() instanceof Player hitPlayer ? hitPlayer : null;
        double wireLength = hit == null ? range : eyeLocation.toVector().distance(hit.getHitPosition());
        drawWire(world, eyeLocation, direction, wireLength);

        plugin.toolRegistry().putCooldown(actorPlayer.getUniqueId(), this, cooldownDurationMillis());

        if (targetPlayer == null) {
            return;
        }

        shock(actorPlayer, targetPlayer, world);
    }

    /**
     * Shortens the shot to the first solid block in the way, so the prongs stop at cover rather than
     * passing through it. Passable blocks (grass, torches) do not stop them.
     *
     * @return the distance the prongs can travel, never more than {@code range}
     */
    private double clampToFirstBlock(
            @NotNull World world,
            @NotNull Location eyeLocation,
            @NotNull Vector direction,
            double range
    ) {
        RayTraceResult blockHit = world.rayTraceBlocks(eyeLocation, direction, range, FluidCollisionMode.NEVER, true);
        return blockHit == null ? range : eyeLocation.toVector().distance(blockHit.getHitPosition());
    }

    /**
     * Draws the prong wire as evenly spaced sparks from the officer's eyes to where the shot ended,
     * so both players can see the line the shot took.
     */
    private void drawWire(
            @NotNull World world,
            @NotNull Location eyeLocation,
            @NotNull Vector direction,
            double length
    ) {
        Optional<Particle> spark = config.particle();
        if (spark.isEmpty()) {
            return;
        }
        Vector step = direction.clone().normalize().multiply(WIRE_PARTICLE_SPACING);
        Location sparkLocation = eyeLocation.clone();

        for (double travelled = WIRE_PARTICLE_SPACING; travelled <= length; travelled += WIRE_PARTICLE_SPACING) {
            sparkLocation.add(step);
            world.spawnParticle(spark.orElseThrow(), sparkLocation, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Applies the paralysis burst to a player the prongs landed on. */
    private void shock(@NotNull Player actorPlayer, @NotNull Player targetPlayer, @NotNull World world) {
        Location targetLocation = Positions.of(targetPlayer).add(0.0D, 1.0D, 0.0D);

        config.particle().ifPresent(particle -> world.spawnParticle(
                particle,
                targetLocation,
                config.particleCount(),
                0.35D,
                0.5D,
                0.35D,
                config.particleSpeed()
        ));

        int effectTicks = Math.max(1, (int) Math.round(effectDurationMillis() / 50.0D));
        List<PotionEffect> effects = new ArrayList<>();
        for (var effectType : config.potionEffectTypes()) {
            effects.add(new PotionEffect(effectType, effectTicks, config.effectMultiplier(), true, false, true));
        }
        targetPlayer.addPotionEffects(effects);

        plugin.toolRegistry().putEffect(targetPlayer.getUniqueId(), this, effectDurationMillis());
        new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, effectDurationMillis()).callEvent();
    }

    @Override
    public @NotNull String noPermissionKey() {
        return MessageKeys.TOOL_TASER_NO_PERMISSION;
    }
}
