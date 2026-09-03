package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation.InvestigationStatusChangeEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Listener that synchronizes crime scene state when investigation status changes.
 * <p>
 * When an investigation transitions to SOLVED or COLD, the scene is deactivated.
 * When an investigation transitions to OPEN, REPORTED, or NOT_REPORTED, the scene is activated.
 */
public class InvestigationStatusListener implements Listener {

    private final HomelandSecurity plugin;
    private final CrimeSceneManager crimeSceneManager;

    public InvestigationStatusListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.crimeSceneManager = plugin.getCrimeSceneManager();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        Investigation<?, ?> investigation = event.getInvestigation();

        boolean oldRequiresScene = event.getOldStatus().requiresActiveScene();
        boolean newRequiresScene = event.getNewStatus().requiresActiveScene();

        // Only act if scene requirement changed
        if (oldRequiresScene == newRequiresScene) {
            return;
        }

        if (newRequiresScene) {
            // Transitioning to a status that requires a scene (e.g., reopening a cold case)
            if (!crimeSceneManager.isSceneActive(investigation)) {
                crimeSceneManager.activateScene(investigation);
                StyledLog.info(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Activated scene for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(investigation.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .append(Component.text(" (status: ", NamedTextColor.GRAY))
                                .append(Component.text(event.getOldStatus().name(), NamedTextColor.DARK_GRAY))
                                .append(Component.text(" → ", NamedTextColor.GRAY))
                                .append(Component.text(event.getNewStatus().name(), NamedTextColor.GREEN))
                                .append(Component.text(")", NamedTextColor.GRAY))
                                .build()
                );
            }
        } else {
            // Transitioning to a status that doesn't require a scene (SOLVED or COLD)
            if (crimeSceneManager.isSceneActive(investigation)) {
                crimeSceneManager.deactivateScene(investigation);
                StyledLog.info(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Deactivated scene for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(investigation.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .append(Component.text(" (status: ", NamedTextColor.GRAY))
                                .append(Component.text(event.getOldStatus().name(), NamedTextColor.DARK_GRAY))
                                .append(Component.text(" → ", NamedTextColor.RED))
                                .append(Component.text(event.getNewStatus().name(), NamedTextColor.RED))
                                .append(Component.text(")", NamedTextColor.GRAY))
                                .build()
                );
            }
        }
    }
}