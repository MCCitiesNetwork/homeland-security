package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.bukkit.GameMode;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * What happens to the player sitting behind the replay camera: the game mode they are parked in,
 * and how the seat treats them.
 * <p>
 * Kept apart from {@link CameraPathSettings} because none of this changes the ride itself - the same
 * authored path plays whether its viewer rides in spectator or adventure.
 *
 * @param engageOnJoin Whether an eligible viewer is seated automatically on joining a replay. Named for the on
 *        switch, and a missing key loads as false - the camera stays dormant until a server opts in,
 *        which is the safe reading of a config that says nothing.
 */
@ConfigSerializable
public record ReplayCameraSettings(
        @Setting("camera-gamemode") @Required @NotNull String cameraGamemode,
        @Setting("engage-on-join") boolean engageOnJoin
) {

    private static final @NotNull String DEFAULT_GAMEMODE = "SPECTATOR";

    public ReplayCameraSettings {
        // Blank reads as the mode the ride is designed for.
        cameraGamemode = cameraGamemode.isBlank() ? DEFAULT_GAMEMODE : cameraGamemode.strip();
    }

    /**
     * Refuses a malformed mode by answering the one the ride is designed for, and says nothing
     * here: the warning belongs to whoever applies it, which has the player name to log.
     */
    public @NotNull GameMode cameraGameMode() {
        try {
            return GameMode.valueOf(cameraGamemode.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownMode) {
            return GameMode.SPECTATOR;
        }
    }
}
