package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.jspecify.annotations.NonNull;

public class BrushableDisplayAnimator extends BukkitRunnable {
    private final ItemDisplay display;
    private boolean scaling = true;

    private static final float SCALE_RATE = 0.2f;

    private static final int ANIMATION_DURATION = 20;

    public BrushableDisplayAnimator(@NonNull ItemDisplay display) {
        this.display = display;

        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ANIMATION_DURATION); // 1 second duration
    }

    @Override
    public void run() {
        if (!display.isValid()) {
            this.cancel();
            return;
        }

        Quaternionf flatRotation = new Quaternionf(new AxisAngle4f((float) Math.toRadians(90), 1.0f, 0.0f, 0.0f));

        float scale = scaling ? SCALE_RATE : -SCALE_RATE;

        Transformation current = display.getTransformation();

        Transformation target = new Transformation(
                current.getTranslation(),
                flatRotation,    // flat
                current.getScale().add(scale,scale,scale),
                current.getRightRotation()
        );

        display.setTransformation(target);
        scaling = !scaling;
    }

    public BukkitTask startAnimation() {
        return this.runTaskTimer(HomelandSecurity.getInstance(), 0L, ANIMATION_DURATION); // every second
    }
}
