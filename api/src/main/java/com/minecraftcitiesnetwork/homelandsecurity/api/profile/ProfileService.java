package com.minecraftcitiesnetwork.homelandsecurity.api.profile;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Names and skins for every kind of account on the server: Java through Namebook or Paper's
 * profile API, Bedrock through Floodgate and the Geyser Global API.
 * <p>
 * A Floodgate-format UUID (zero high bits, the Xbox XUID in the low bits) resolves only through
 * the Bedrock path, because no Java service can know it. Anything else resolves only as a Java
 * account: linked Bedrock accounts play under their Java UUID. Bedrock names come back as prefix +
 * gamertag, matching the in-game name.
 * <p>
 * Every result is remembered for the rest of the run. A future for something already resolved is
 * already complete, so a caller that waits for its lookups before building a screen can then read
 * them without blocking. Futures may complete on any thread, and a miss or a failure is empty,
 * never an exception.
 */
public interface ProfileService {

    /** The player's name, empty when nothing knows it. */
    @NotNull CompletableFuture<Optional<String>> getName(@NotNull UUID uniqueIdentifier);

    /** The UUID of whoever has this name now, Java or Bedrock, empty when nobody has. */
    @NotNull CompletableFuture<Optional<UUID>> getUUID(@NotNull String name);

    /**
     * The player's signed skin: the {@code textures} profile property, value and signature. For a
     * Bedrock player it is the one Geyser uploaded when they last joined. Empty when there is none.
     */
    @NotNull CompletableFuture<Optional<ProfileProperty>> getSkin(@NotNull UUID uniqueIdentifier);
}
