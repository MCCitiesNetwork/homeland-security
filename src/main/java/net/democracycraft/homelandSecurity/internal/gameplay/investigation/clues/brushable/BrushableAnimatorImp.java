package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAnimator;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Raises the clue item out of the ground as it is brushed.
 * <p>
 * The display is owned entirely by this class: {@link #itemDisplay} is the only reference to it, so
 * anything that spawns one without recording it here is an entity nobody can ever remove. That is
 * what {@link #shouldExist} guards - it is set the instant a caller asks for the display, rather
 * than when the entity actually appears, so two requests in the same tick cannot both spawn one.
 */
public class BrushableAnimatorImp implements BrushableAnimator {

    private ItemStack itemStack;

    private ItemDisplay itemDisplay;

    private final Location displayOrigin;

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

    public BrushableAnimatorImp(@NotNull ItemStack item, @NotNull Location displayOrigin) {
        this.itemStack = item;
        this.displayOrigin = displayOrigin.toCenterLocation();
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
            itemDisplay = createItemDisplay();
        });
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

    private @NotNull ItemDisplay createItemDisplay() {

        ItemDisplay display = displayOrigin.getWorld().spawn(displayOrigin, ItemDisplay.class);

        display.setItemStack(itemStack);

        display.setPersistent(false);

        display.setNoPhysics(true);
        Display.Brightness brightness = new Display.Brightness(15, 15);
        display.setBrightness(brightness);

        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);

        return display;
    }

    public void setStage(int stage) {
        this.stage = stage;

        onMainThread(() -> {
            if (itemDisplay == null) {
                return;
            }

            if (this.stage == 0) {
                itemDisplay.teleport(displayOrigin);
                return;
            }

            double yOffset = (this.stage * 0.25) - 0.2;

            itemDisplay.teleport(displayOrigin.clone().add(0, yOffset, 0));
        });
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
