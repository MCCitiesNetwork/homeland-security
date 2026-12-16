package com.minecraftcitiesnetwork.homelandsecurity.api.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;

public interface CrimeScene<InvestigationType extends Investigation<?,?>> {

    @NotNull BoundingBox boundingBox();

    @NotNull InvestigationType investigation();

    @NotNull Location centerLocation();

    /**
     * The world the scene is in, without asking the server: safe from any thread.
     *
     * @return the scene's world, or empty when it has none or its world has gone: unloaded, and
     *         let go by everything that held it, which is when the garbage collector clears it. An
     *         unloaded world something still holds is still returned. The centre's
     *         {@link Location#getWorld()} throws for a world that was unloaded.
     */
    @NotNull Optional<World> world();

    void showBorders(@NotNull Player player);

    void hideBorders(@NotNull Player player);

    void showCluesDisplay(@NotNull Player player);

    void showCluesHints(@NotNull Player player);

    void hideCluesDisplay(@NotNull Player player);

    void managePlayerEntry(@NotNull Player player);

    void managePlayerExit(@NotNull Player player);

    @NotNull Collection<Player> playersInScene();

    boolean isInScene(@NotNull Player player);

}
