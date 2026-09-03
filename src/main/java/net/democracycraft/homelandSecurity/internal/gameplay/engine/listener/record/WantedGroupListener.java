package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedLevelChangedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Keeps the configured wanted permission groups in lockstep with the wanted level.
 * <p>
 * Listening to {@link WantedLevelChangedEvent} - the single firing point of the single wanted
 * mutation path - is what makes "however the level got there" true by construction: manual
 * entries, case-solved awards, admin commands, the jail-time reset and the escape charge all
 * converge on it. Only the zero boundary moves memberships: a rise within wanted (2 to 3) or a
 * drop that stays above zero changes nothing, entering wanted adds the groups, and reaching
 * zero removes them.
 */
public class WantedGroupListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public WantedGroupListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        int previous = event.getWantedLevelChange().previousWantedLevel();
        int current = event.getWantedLevelChange().newWantedLevel();

        boolean becameWanted = previous <= 0 && current > 0;
        boolean stoppedBeingWanted = previous > 0 && current <= 0;
        if (!becameWanted && !stoppedBeingWanted) {
            return;
        }

        List<String> groups;
        try {
            groups = plugin.getPermissionsConfig().getWantedGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (becameWanted) {
            plugin.getPermissionService().addToGroups(event.getPlayerUniqueIdentifier(), groups);
        } else {
            plugin.getPermissionService().removeFromGroups(event.getPlayerUniqueIdentifier(), groups);
        }
    }
}
