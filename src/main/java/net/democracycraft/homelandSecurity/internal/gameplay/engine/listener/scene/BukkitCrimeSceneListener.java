package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.stream.Collectors;

public class BukkitCrimeSceneListener implements Listener {

    private final HomelandSecurity plugin;

    public BukkitCrimeSceneListener(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerTeleport(@NonNull PlayerTeleportEvent event) {
        Location locationFrom = event.getFrom();
        Location locationTo = event.getTo();

        Collection<CrimeScene<?>> crimeScenes = plugin.getInvestigationManager()
                .getInvestigations()
                .stream()
                .map(Investigation::getCrimeScene)
                .collect(Collectors.toSet());

        for (CrimeScene<?> crimeScene : crimeScenes) {
            boolean wasInScene = crimeScene
                    .getBoundingBox()
                    .contains(locationFrom.toVector());
            boolean isInScene = crimeScene
                    .getBoundingBox()
                    .contains(locationTo.toVector());

            if (wasInScene && !isInScene) {
                crimeScene.managePlayerExit(event.getPlayer());
            } else if (!wasInScene && isInScene) {
                crimeScene.managePlayerEntry(event.getPlayer());
            }
        }

    }
}
