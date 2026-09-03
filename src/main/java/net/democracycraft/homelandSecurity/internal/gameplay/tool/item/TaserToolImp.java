package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolAffectedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.AimIndependentTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.TaserTool;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.TaserToolConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class TaserToolImp extends ItemToolImp<TaserToolConfig, PlayerInteractEvent>
        implements TaserTool, AimIndependentTool {

    /** Spacing between the sparks drawn along the prong wire, in blocks. */
    private static final double WIRE_PARTICLE_SPACING = 0.5D;

    /** Half-width of the ray trace, so prongs land on a player the officer is roughly aimed at. */
    private static final double TARGET_RAY_SIZE = 0.5D;

    public TaserToolImp(@NotNull HomelandSecurity plugin) {
        super(plugin.getTaserToolConfig(), plugin.getTaserToolConfig().getItemStack(), PlayerInteractEvent.class, plugin);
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
    public void activate(@NotNull Player actorPlayer, @NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        activateAimIndependent(actorPlayer);
    }

    /**
     * Fires the prongs from the officer's eyes along their view direction. The taser resolves its own
     * target, so this is also the entry point used when the right-click landed on an entity (which
     * suppresses the regular interact event).
     */
    @Override
    public void activateAimIndependent(@NotNull Player actorPlayer) {
        if (!HomelandSecurityPermission.OFFICER.has(actorPlayer)) {
            Messages.send(actorPlayer, MessageKeys.TOOL_TASER_NO_PERMISSION);
            return;
        }

        var toolRegistry = plugin.getToolRegistry();

        toolRegistry.getRemainingCooldownTime(actorPlayer.getUniqueId(), this).thenAccept(remainingCooldown ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (remainingCooldown.isPresent()) {
                        plugin.getToolNotificationService().notifyCooldown(actorPlayer, this, remainingCooldown.get());
                        return;
                    }
                    fire(actorPlayer);
                })
        );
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

        double range = clampToFirstBlock(world, eyeLocation, direction, config.getSprayDistance());
        RayTraceResult hit = world.rayTraceEntities(
                eyeLocation,
                direction,
                range,
                TARGET_RAY_SIZE,
                entity -> entity instanceof Player && !entity.equals(actorPlayer)
        );

        Player targetPlayer = hit != null && hit.getHitEntity() instanceof Player hitPlayer ? hitPlayer : null;
        double wireLength = hit == null ? range : eyeLocation.toVector().distance(hit.getHitPosition());
        drawWire(world, eyeLocation, direction, wireLength);

        plugin.getToolRegistry().putCooldown(actorPlayer.getUniqueId(), this, getCooldownDurationMillis());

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
        Vector step = direction.clone().normalize().multiply(WIRE_PARTICLE_SPACING);
        Location sparkLocation = eyeLocation.clone();

        for (double travelled = WIRE_PARTICLE_SPACING; travelled <= length; travelled += WIRE_PARTICLE_SPACING) {
            sparkLocation.add(step);
            world.spawnParticle(config.getParticle(), sparkLocation, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Applies the paralysis burst to a player the prongs landed on. */
    private void shock(@NotNull Player actorPlayer, @NotNull Player targetPlayer, @NotNull World world) {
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

        plugin.getToolRegistry().putEffect(targetPlayer.getUniqueId(), this, getEffectDurationMillis())
                .thenRun(() -> Bukkit.getScheduler().runTask(plugin, () ->
                        Bukkit.getPluginManager().callEvent(
                                new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, getEffectDurationMillis())
                        )
                ));
    }
}
