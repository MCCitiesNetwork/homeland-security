package net.democracycraft.homelandSecurity.internal.data.config.game.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.bukkit.GameMode;
import org.jetbrains.annotations.NotNull;

/**
 * What happens to the player sitting behind the replay camera: the game mode they are parked in,
 * and how the seat treats them.
 * <p>
 * Kept apart from {@link CameraPathConfig} because none of this changes the ride itself - the same
 * authored path plays whether its viewer rides in spectator or adventure.
 *
 * @param engageOnJoin Whether an eligible viewer is seated automatically on joining a replay. Named for the on
 *        switch, and a missing key loads as false - the camera stays dormant until a server opts in,
 *        which is the safe reading of a config that says nothing.
 */
@ConfigSerializable
public record ReplayCameraConfig(
        @Setting("camera-gamemode") String cameraGamemode,
        @Setting("engage-on-join") boolean engageOnJoin
) {

    /**
     * Refuses a malformed mode by answering the one the ride is designed for, and says nothing
     * here: the warning belongs to whoever applies it, which has the player name to log.
     */
    public @NotNull GameMode getCameraGamemode() {
        if (cameraGamemode == null || cameraGamemode.isBlank()) {
            return GameMode.SPECTATOR;
        }
        try {
            return GameMode.valueOf(cameraGamemode.trim().toUpperCase());
        } catch (IllegalArgumentException unknownMode) {
            return GameMode.SPECTATOR;
        }
    }
}
