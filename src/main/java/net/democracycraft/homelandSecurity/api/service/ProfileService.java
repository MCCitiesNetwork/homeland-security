package net.democracycraft.homelandSecurity.api.service;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.jetbrains.annotations.Nullable;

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
 * them without blocking. Futures may complete on any thread, and a miss or a failure is null,
 * never an exception.
 */
public interface ProfileService {

    /** The player's name, or null when nothing knows it. */
    CompletableFuture<@Nullable String> getName(UUID uniqueIdentifier);

    /** The UUID of whoever has this name now, Java or Bedrock, or null. */
    CompletableFuture<@Nullable UUID> getUUID(String name);

    /**
     * The player's signed skin: the {@code textures} profile property, value and signature. For a
     * Bedrock player it is the one Geyser uploaded when they last joined. Null when there is none.
     */
    CompletableFuture<@Nullable ProfileProperty> getSkin(UUID uniqueIdentifier);
}
