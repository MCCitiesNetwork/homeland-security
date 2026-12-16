package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import org.bukkit.plugin.Plugin;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

public class BrushableDisplayAnimator extends BukkitRunnable {

    private final @NotNull Plugin plugin;
    private final @NotNull ItemDisplay display;
    private boolean scaling = true;

    private static final float SCALE_RATE = 0.2f;

    private static final int ANIMATION_DURATION = 20;

    public BrushableDisplayAnimator(@NotNull Plugin plugin, @NotNull ItemDisplay display) {
        this.plugin = plugin;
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

    public @NotNull BukkitTask startAnimation() {
        return this.runTaskTimer(plugin, 0L, ANIMATION_DURATION); // every second
    }
}
