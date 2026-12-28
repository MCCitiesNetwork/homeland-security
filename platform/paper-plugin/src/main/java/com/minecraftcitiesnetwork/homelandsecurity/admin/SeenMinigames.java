package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** The minigames an admin is shown. A minigame ends when its player leaves, so listing one says they are online. */
final class SeenMinigames {

    private SeenMinigames() {
    }

    /** Every minigame but those of players hidden from the viewer. */
    static @NotNull List<Minigame> by(@NotNull CommandSender viewer, @NotNull AdminHost plugin) {
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        return plugin.minigameManager().allMinigames().stream()
                .filter(minigame -> visibility.canSee(viewer, minigame.player()))
                .toList();
    }
}
