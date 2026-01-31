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

public class BrushableAnimatorImp implements BrushableAnimator {

    private ItemStack itemStack;

    private final ItemDisplay itemDisplay;

    private final Location displayOrigin;

    private float stage = 0.0f;

    public BrushableAnimatorImp(@NotNull ItemStack item , @NotNull Location displayOrigin) {
        this.itemStack = item;
        this.displayOrigin = displayOrigin.toCenterLocation();
        this.itemDisplay = createItemDisplay();
    }

    private @NotNull ItemDisplay createItemDisplay() {

        ItemDisplay display = displayOrigin.getWorld().spawn(displayOrigin, ItemDisplay.class);

        display.setItemStack(itemStack);

        display.setNoPhysics(true);
        Display.Brightness brightness = new Display.Brightness(15, 15);
        display.setBrightness(brightness);

        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);

        return display;
    }

    public void remove() {
        new BukkitRunnable() {
            @Override
            public void run() {
                itemDisplay.remove();
            }
        }.runTask(HomelandSecurity.getInstance());

    }

    public void setStage(int stage) {
        this.stage = stage;

        if(stage == 0) {
            itemDisplay.teleport(displayOrigin);
            return;
        }

        double yOffset = (stage * 0.25) - 0.2;

        itemDisplay.teleport(displayOrigin.clone().add(0, yOffset, 0));
    }

    public @NonNull ItemDisplay getItemDisplay() {
        return itemDisplay;
    }

    @Override
    public void setItem(ItemStack itemStackP) {
        new BukkitRunnable() {
            @Override
            public void run() {
                itemStack = itemStackP;
                refreshItem();
            }
        }.runTask(HomelandSecurity.getInstance());
    }

    private void refreshItem() {
        itemDisplay.setItemStack(itemStack);
    }

    @Override
    public float getStage() {
        return stage;
    }
}
