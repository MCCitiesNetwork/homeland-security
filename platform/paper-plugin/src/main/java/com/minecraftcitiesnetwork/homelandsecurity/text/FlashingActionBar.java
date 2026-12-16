package com.minecraftcitiesnetwork.homelandsecurity.text;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * An {@link ActionBarAlert} that alternates its two lines for a couple of seconds. A line sent once
 * is easy to miss in a fight, and the client fades it after three seconds.
 */
public final class FlashingActionBar implements ActionBarAlert {

    private static final int FRAMES = 8;
    private static final long TICKS_PER_FRAME = 5L;

    private final @NotNull Plugin plugin;

    public FlashingActionBar(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void flash(@NotNull Player player, @NotNull Component line, @NotNull Component flash) {
        new BukkitRunnable() {
            private int frame;

            @Override
            public void run() {
                if (frame >= FRAMES || !player.isOnline()) {
                    cancel();
                    return;
                }
                player.sendActionBar(frame % 2 == 0 ? line : flash);
                frame++;
            }
        }.runTaskTimer(plugin, 0L, TICKS_PER_FRAME);
    }
}
