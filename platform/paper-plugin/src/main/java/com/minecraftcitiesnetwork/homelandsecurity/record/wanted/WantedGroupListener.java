package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;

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
public final class WantedGroupListener implements Listener {

    private final @NotNull Supplier<PermissionsSettings> permissionsConfig;
    private final @NotNull Supplier<PermissionService> permissionService;

    public WantedGroupListener(@NotNull Supplier<PermissionsSettings> permissionsConfig, @NotNull Supplier<PermissionService> permissionService) {
        this.permissionsConfig = permissionsConfig;
        this.permissionService = permissionService;
    }

    @EventHandler
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        int previous = event.wantedLevelChange().previousWantedLevel();
        int current = event.wantedLevelChange().newWantedLevel();

        boolean becameWanted = previous <= 0 && current > 0;
        boolean stoppedBeingWanted = previous > 0 && current <= 0;
        if (!becameWanted && !stoppedBeingWanted) {
            return;
        }

        List<String> groups;
        try {
            groups = permissionsConfig.get().wantedGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (becameWanted) {
            permissionService.get().addToGroups(event.playerUniqueIdentifier(), groups);
        } else {
            permissionService.get().removeFromGroups(event.playerUniqueIdentifier(), groups);
        }
    }
}
