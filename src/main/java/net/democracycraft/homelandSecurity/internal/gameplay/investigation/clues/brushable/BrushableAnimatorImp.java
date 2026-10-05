package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Draws the clue item coming out of the block as it is brushed, the way vanilla draws it.
 * <p>
 * Players are shown the block a clue replaced, so their game never draws the item poking out of
 * the suspicious sand. This display stands in for it: the same place, size and angle
 * ({@link BrushPose}), out of the face being brushed, sliding out a stage at a time instead of
 * jumping. It used to rise straight up from the middle of the block whatever face was brushed.
 * <p>
 * The display is owned entirely by this class: {@link #itemDisplay} is the only reference to it, so
 * anything that spawns one without recording it here is an entity nobody can ever remove. That is
 * what {@link #shouldExist} guards - it is set the instant a caller asks for the display, rather
 * than when the entity actually appears, so two requests in the same tick cannot both spawn one.
 */
public class BrushableAnimatorImp implements BrushableAnimator {

    private ItemStack itemStack;

    private ItemDisplay itemDisplay;

    private final Location blockOrigin;

    /** The face the next display comes out of. See {@link #setBrushedFace}. */
    private volatile BlockFace brushedFace = BlockFace.UP;

    /** The face the current display came out of. */
    private BlockFace displayFace = BlockFace.UP;

    private int spawnedAtTick;

    private float stage = 0.0f;

    /**
     * Whether the display is meant to exist.
     * <p>
     * Deliberately separate from {@link #itemDisplay} being null: the two change at different
     * moments when the work has to be scheduled, and it is the flag - flipped synchronously by the
     * caller - that decides, so a second {@link #spawn()} before the first one has run is rejected
     * instead of orphaning a display.
     */
    private volatile boolean shouldExist = false;

    /**
     * How long the item takes to slide to its next stage: one brush stroke.
     */
    private static final int SLIDE_TICKS = 10;

    /**
     * How long a new display waits before its first slide. A move in the tick it spawns reaches the
     * client as part of the spawn, so the item would appear already out instead of sliding out.
     */
    private static final int SETTLE_TICKS = 2;

    public BrushableAnimatorImp(@NotNull ItemStack item, @NotNull Location blockLocation) {
        this.itemStack = item;
        this.blockOrigin = blockLocation.toBlockLocation();
        // Don't create ItemDisplay here - wait for spawn() to be called
    }

    @Override
    public void spawn() {
        if (shouldExist) {
            return;
        }
        shouldExist = true;

        onMainThread(() -> {
            // remove() may have run while this was queued, and an existing display means an earlier
            // request already produced one; spawning either way would leak an untracked entity.
            if (!shouldExist || itemDisplay != null) {
                return;
            }
            displayFace = brushedFace;
            itemDisplay = createItemDisplay();
            spawnedAtTick = Bukkit.getCurrentTick();
        });
    }

    @Override
    public void setBrushedFace(@NotNull BlockFace face) {
        this.brushedFace = face;
    }

    @Override
    public boolean isSpawned() {
        return shouldExist;
    }

    @Override
    public void remove() {
        if (!shouldExist && itemDisplay == null) {
            return;
        }
        shouldExist = false;

        onMainThread(() -> {
            if (shouldExist || itemDisplay == null) {
                return;
            }
            itemDisplay.remove();
            itemDisplay = null;
        });
    }

    /**
     * Spawned at stage 0, still inside the block, so the first stroke slides it out.
     */
    private @NotNull ItemDisplay createItemDisplay() {
        ItemDisplay display = blockOrigin.getWorld().spawn(poseLocation(0), ItemDisplay.class, spawned -> {
            spawned.setItemStack(itemStack);
            spawned.setPersistent(false);
            spawned.setNoPhysics(true);
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            spawned.setTeleportDuration(SLIDE_TICKS);
            spawned.setBrightness(brightnessOfBrushedFace());

            // An item display turns its item half a turn on top of its transformation, so the turn
            // given here is vanilla's less 180 degrees.
            float yaw = (float) Math.toRadians(BrushPose.yawDegrees(displayFace) - 180);
            spawned.setTransformation(new Transformation(
                    new Vector3f(),
                    new Quaternionf().rotateY(yaw),
                    new Vector3f(BrushPose.SCALE, BrushPose.SCALE, BrushPose.SCALE),
                    new Quaternionf()
            ));
        });
        return display;
    }

    public void setStage(int stage) {
        this.stage = stage;
        onMainThread(this::slideToStage);
    }

    private void slideToStage() {
        if (itemDisplay == null) {
            return;
        }

        int wait = spawnedAtTick + SETTLE_TICKS - Bukkit.getCurrentTick();
        if (wait > 0) {
            HomelandSecurity plugin = HomelandSecurity.getInstance();
            if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTaskLater(plugin, this::slideToStage, wait);
            }
            return;
        }

        itemDisplay.teleport(poseLocation((int) stage));
        itemDisplay.setBrightness(brightnessOfBrushedFace());
    }

    private @NotNull Location poseLocation(int stage) {
        Location location = blockOrigin.clone().add(BrushPose.offset(displayFace, stage));
        location.setYaw(0);
        location.setPitch(0);
        return location;
    }

    /**
     * The light of the block in front of the brushed face, as vanilla lights the item. The display
     * stands partly inside the clue's block, which is dark, and would otherwise be drawn black.
     */
    private @NotNull Display.Brightness brightnessOfBrushedFace() {
        Block inFront = blockOrigin.getBlock().getRelative(displayFace);
        return new Display.Brightness(inFront.getLightFromBlocks(), inFront.getLightFromSky());
    }

    public @NonNull Optional<ItemDisplay> getItemDisplay() {
        return Optional.ofNullable(itemDisplay);
    }

    @Override
    public void setItem(ItemStack itemStackP) {
        onMainThread(() -> {
            itemStack = itemStackP;
            if (itemDisplay != null) {
                itemDisplay.setItemStack(itemStack);
            }
        });
    }

    @Override
    public float getStage() {
        return stage;
    }

    /**
     * Runs entity work on the main thread, inline when already there.
     * <p>
     * Running inline matters as much as the thread does: every caller here is already on the main
     * thread, and deferring left a whole tick in which the state this class checks did not yet match
     * the entities in the world.
     */
    private void onMainThread(@NotNull Runnable work) {
        HomelandSecurity plugin = HomelandSecurity.getInstance();

        if (plugin.getServer().isPrimaryThread()) {
            work.run();
            return;
        }

        // The scheduler rejects tasks while the plugin is disabling; there is no world left to
        // animate at that point anyway.
        if (!plugin.isEnabled()) {
            return;
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                work.run();
            }
        }.runTask(plugin);
    }
}
