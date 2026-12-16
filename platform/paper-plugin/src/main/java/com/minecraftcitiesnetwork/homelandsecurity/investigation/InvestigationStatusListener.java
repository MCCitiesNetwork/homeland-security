package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import java.util.logging.Logger;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;


/**
 * Listener that synchronizes crime scene state when investigation status changes.
 * <p>
 * When an investigation transitions to SOLVED or COLD, the scene is deactivated.
 * When an investigation transitions to OPEN, REPORTED, or NOT_REPORTED, the scene is activated.
 */
public final class InvestigationStatusListener implements Listener {

    private final @NotNull Logger logger;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;

    public InvestigationStatusListener(@NotNull Logger logger, @NotNull Supplier<CrimeSceneManager> crimeSceneManager) {
        this.logger = logger;
        this.crimeSceneManager = crimeSceneManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        Investigation<?, ?> investigation = event.investigation();

        boolean oldRequiresScene = event.oldStatus().requiresActiveScene();
        boolean newRequiresScene = event.newStatus().requiresActiveScene();

        // Only act if scene requirement changed
        if (oldRequiresScene == newRequiresScene) {
            return;
        }

        CrimeSceneManager scenes = crimeSceneManager.get();
        if (newRequiresScene) {
            // Transitioning to a status that requires a scene (e.g., reopening a cold case)
            if (!scenes.isSceneActive(investigation)) {
                scenes.activateScene(investigation);
                StyledLog.info(logger, "Investigations",
                        "Activated scene for investigation " + investigation.uniqueIdentifier().toString() + " (status: " + event.oldStatus().name() + " → "
                                + event.newStatus().name() + ")");
            }
        } else {
            // Transitioning to a status that doesn't require a scene (SOLVED or COLD)
            if (scenes.isSceneActive(investigation)) {
                scenes.deactivateScene(investigation);
                StyledLog.info(logger, "Investigations",
                        "Deactivated scene for investigation " + investigation.uniqueIdentifier().toString() + " (status: " + event.oldStatus().name()
                                + " → " + event.newStatus().name() + ")");
            }
        }
    }
}