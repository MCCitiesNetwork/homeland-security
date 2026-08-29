package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.progress;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.progress.DetectiveUnlockedSectionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Notifies a detective when their progress unlocks a new investigation section.
 * <p>
 * The message template is {@code section-unlocked-minimessage} in the detective notifications
 * config; leaving it blank disables the notification without unregistering this listener.
 */
public class DetectiveSectionUnlockListener implements Listener {

    private final HomelandSecurity plugin;

    public DetectiveSectionUnlockListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onSectionUnlocked(@NotNull DetectiveUnlockedSectionEvent event) {
        plugin.getDetectiveNotificationService().notifySectionUnlocked(
                event.getDetective().getUniqueId(),
                event.getInvestigation(),
                event.getSection(),
                event.getProgress()
        );
    }
}